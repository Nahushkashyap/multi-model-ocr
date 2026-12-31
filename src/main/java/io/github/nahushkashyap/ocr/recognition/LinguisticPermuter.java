package io.github.nahushkashyap.ocr.recognition;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.List;

public class LinguisticPermuter {

    private static final double FREQUENT_WORD_TRUST = 0.80;
    private static final double DICTIONARY_WORD_TRUST = 0.88;
    private static final double UPPER_CASE_TRUST = 0.97;
    private static final double LOWER_CASE_TRUST = 0.97;
    private static final double NUMERIC_TRUST = 0.92;
    private static final double TOP_CHOICE_TRUST = 1.0;

    private static final double SPACE_PENALTY = 0.02;

    private static final int BEAM_WIDTH = 16;

    private WordList frequent = new WordList("/words/frequent.txt");
    private WordList dictionary = new WordList("/words/english.txt");

    public Reading choose(List<RecognisedBlob> blobs) {
        if (blobs.isEmpty()) {
            return new Reading("", 1.0, "empty");
        }

        List<Reading> candidates = new ArrayList<>();
        candidates.add(topChoice(blobs));
        Reading frequentWord = bestWord(blobs, frequent, FREQUENT_WORD_TRUST, "frequent word");
        if (frequentWord != null) {
            candidates.add(frequentWord);
        }
        Reading dictionaryWord = bestWord(blobs, dictionary, DICTIONARY_WORD_TRUST, "dictionary word");
        if (dictionaryWord != null) {
            candidates.add(dictionaryWord);
        }
        candidates.add(restricted(blobs, Kind.UPPER, UPPER_CASE_TRUST, "upper case"));
        candidates.add(restricted(blobs, Kind.LOWER, LOWER_CASE_TRUST, "lower case"));
        candidates.add(restricted(blobs, Kind.NUMERIC, NUMERIC_TRUST, "numeric"));

        Reading best = null;
        for (Reading candidate : candidates) {
            if (candidate == null || candidate.text().isEmpty()) {
                continue;
            }
            if (best == null || candidate.rating() < best.rating()) {
                best = candidate;
            }
        }
        return best == null ? topChoice(blobs) : best;
    }

    public Reading chooseWithBreaks(List<RecognisedBlob> blobs, List<Integer> breaks) {
        if (blobs.isEmpty()) {
            return new Reading("", 1.0, "empty");
        }
        List<Integer> usable = new ArrayList<>();
        for (int position : breaks) {
            if (position > 0 && position < blobs.size()) {
                usable.add(position);
            }
        }
        if (usable.isEmpty()) {
            return choose(blobs);
        }

        Reading best = null;
        int variants = 1 << usable.size();
        for (int variant = 0; variant < variants; variant++) {
            List<Integer> splits = new ArrayList<>();
            for (int bit = 0; bit < usable.size(); bit++) {
                if ((variant & (1 << bit)) != 0) {
                    splits.add(usable.get(bit));
                }
            }
            Reading reading = readSegments(blobs, splits);
            if (reading != null && (best == null || reading.rating() < best.rating())) {
                best = reading;
            }
        }
        return best == null ? choose(blobs) : best;
    }

    private Reading readSegments(List<RecognisedBlob> blobs, List<Integer> splits) {
        StringBuilder text = new StringBuilder();
        double weighted = 0;
        int from = 0;
        List<Integer> boundaries = new ArrayList<>(splits);
        boundaries.add(blobs.size());

        for (int to : boundaries) {
            if (to <= from) {
                continue;
            }
            Reading segment = choose(new ArrayList<>(blobs.subList(from, to)));
            if (text.length() > 0) {
                text.append(' ');
            }
            text.append(segment.text());
            weighted += segment.rating() * (to - from);
            from = to;
        }
        // Splitting makes every reading easier, so a space has to pay for itself.
        double penalty = splits.size() * SPACE_PENALTY;
        return new Reading(text.toString(), weighted / blobs.size() + penalty, "spaced");
    }

    private Reading topChoice(List<RecognisedBlob> blobs) {
        StringBuilder text = new StringBuilder();
        double total = 0;
        for (RecognisedBlob blob : blobs) {
            CharacterChoice choice = blob.top();
            text.append(choice.character());
            total += choice.rating();
        }
        return new Reading(text.toString(), total / blobs.size() * TOP_CHOICE_TRUST, "top choice");
    }

    private Reading bestWord(List<RecognisedBlob> blobs, WordList list, double trust, String kind) {
        List<Partial> beam = new ArrayList<>();
        beam.add(new Partial("", 0));

        for (RecognisedBlob blob : blobs) {
            List<Partial> next = new ArrayList<>();
            for (Partial partial : beam) {
                for (CharacterChoice choice : blob.choices()) {
                    String text = partial.text() + choice.character();
                    if (!list.isPrefix(text)) {
                        continue;
                    }
                    next.add(new Partial(text, partial.rating() + choice.rating()));
                }
            }
            if (next.isEmpty()) {
                return null;
            }
            beam = trim(next);
        }

        Partial best = null;
        for (Partial partial : beam) {
            if (list.contains(partial.text()) && (best == null || partial.rating() < best.rating())) {
                best = partial;
            }
        }
        if (best == null) {
            return null;
        }
        return new Reading(best.text(), best.rating() / blobs.size() * trust, kind);
    }

    private Reading restricted(List<RecognisedBlob> blobs, Kind kind, double trust, String name) {
        StringBuilder text = new StringBuilder();
        double total = 0;
        for (RecognisedBlob blob : blobs) {
            CharacterChoice chosen = null;
            for (CharacterChoice choice : blob.choices()) {
                if (kind.accepts(choice.character())) {
                    chosen = choice;
                    break;
                }
            }
            if (chosen == null) {
                return null;
            }
            text.append(chosen.character());
            total += chosen.rating();
        }
        return new Reading(text.toString(), total / blobs.size() * trust, name);
    }

    private List<Partial> trim(List<Partial> partials) {
        for (int i = 1; i < partials.size(); i++) {
            Partial current = partials.get(i);
            int j = i - 1;
            while (j >= 0 && partials.get(j).rating() > current.rating()) {
                partials.set(j + 1, partials.get(j));
                j--;
            }
            partials.set(j + 1, current);
        }
        return partials.size() <= BEAM_WIDTH
                ? partials
                : new ArrayList<>(partials.subList(0, BEAM_WIDTH));
    }

    private enum Kind {
        UPPER,
        LOWER,
        NUMERIC;

        boolean accepts(char character) {
            if (Character.isLetter(character)) {
                if (this == NUMERIC) {
                    return false;
                }
                return this == UPPER
                        ? Character.isUpperCase(character)
                        : Character.isLowerCase(character);
            }
            return true;
        }
    }

    private record Partial(String text, double rating) {
    }

    public record Reading(String text, double rating, String kind) {
    }
    private static class WordList {
    
            private Set<String> words = new HashSet<>();
            private Set<String> prefixes = new HashSet<>();
    
            public WordList(String resource) {
            load(resource);
        }
    
            public boolean contains(String candidate) {
            return words.contains(candidate.toLowerCase());
        }
    
            public boolean isPrefix(String candidate) {
            return prefixes.contains(candidate.toLowerCase());
        }
    
            public int size() {
            return words.size();
        }
    
            private void load(String resource) {
            try (InputStream stream = getClass().getResourceAsStream(resource)) {
                if (stream == null) {
                    return;
                }
                BufferedReader reader =
                        new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.startsWith("#")) {
                        continue;
                    }
                    for (String word : line.trim().split("\\s+")) {
                        if (!word.isEmpty()) {
                            add(word.toLowerCase());
                        }
                    }
                }
            } catch (IOException ex) {
                throw new IllegalStateException("Could not read the word list " + resource, ex);
            }
        }
    
            private void add(String word) {
            words.add(word);
            for (int length = 1; length <= word.length(); length++) {
                prefixes.add(word.substring(0, length));
            }
        }
    }
}
