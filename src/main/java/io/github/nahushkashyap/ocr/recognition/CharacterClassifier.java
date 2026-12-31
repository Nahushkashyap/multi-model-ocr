package io.github.nahushkashyap.ocr.recognition;

import java.util.ArrayList;
import java.util.List;

public interface CharacterClassifier {

    List<CharacterChoice> classify(Blob blob, BaselineModel baseline);

    String getName();
}

record CharacterChoice(char character, double rating, String source) {

    public double certainty() {
        return Math.max(0, 1 - rating);
    }

    public static List<CharacterChoice> bestFirst(List<CharacterChoice> choices, int keep) {
        List<CharacterChoice> sorted = new ArrayList<>(choices);
        for (int i = 1; i < sorted.size(); i++) {
            CharacterChoice current = sorted.get(i);
            int j = i - 1;
            while (j >= 0 && sorted.get(j).rating() > current.rating()) {
                sorted.set(j + 1, sorted.get(j));
                j--;
            }
            sorted.set(j + 1, current);
        }
        return sorted.size() <= keep ? sorted : new ArrayList<>(sorted.subList(0, keep));
    }

    public static List<CharacterChoice> merge(
            List<CharacterChoice> first, List<CharacterChoice> second, int keep) {
        List<CharacterChoice> merged = new ArrayList<>(first);
        for (CharacterChoice candidate : second) {
            int existing = -1;
            for (int i = 0; i < merged.size(); i++) {
                if (merged.get(i).character() == candidate.character()) {
                    existing = i;
                    break;
                }
            }
            if (existing < 0) {
                merged.add(candidate);
            } else if (candidate.rating() < merged.get(existing).rating()) {
                merged.set(existing, candidate);
            }
        }
        return bestFirst(merged, keep);
    }

    public static CharacterChoice top(List<CharacterChoice> choices) {
        return choices.isEmpty() ? new CharacterChoice('?', 1.0, "none") : choices.get(0);
    }
}

class StaticCharacterClassifier implements CharacterClassifier {

    private static final int CHOICES_KEPT = 6;

    private PrototypeLibrary library;
    private ClassPruner pruner;
    private FeatureExtractor extractor = new FeatureExtractor();
    private PrototypeMatcher matcher = new PrototypeMatcher();

    public StaticCharacterClassifier(PrototypeLibrary library) {
        this.library = library;
        this.pruner = new ClassPruner(library.getCharacters());
        for (Prototype prototype : library.getPrototypes()) {
            pruner.add(prototype);
        }
    }

    @Override
    public List<CharacterChoice> classify(Blob blob, BaselineModel baseline) {
        double centreX = blob.getCentreX();
        CharacterNormaliser normaliser = new BaselineNormaliser(
                centreX, baseline.baselineAt(centreX), baseline.xHeight());

        List<OutlineEdge> edges = extractor.edgesOf(blob, normaliser);
        List<OutlineFeature> features = extractor.featuresOf(edges);
        if (features.isEmpty()) {
            return new ArrayList<>();
        }

        List<CharacterChoice> choices = new ArrayList<>();
        for (char candidate : pruner.shortlist(features)) {
            double best = 1.0;
            for (Prototype prototype : library.forCharacter(candidate)) {
                best = Math.min(best, matcher.rating(features, prototype));
            }
            choices.add(new CharacterChoice(candidate, best, getName()));
        }
        return CharacterChoice.bestFirst(choices, CHOICES_KEPT);
    }

    @Override
    public String getName() {
        return "static";
    }
}

class AdaptiveClassifier implements CharacterClassifier {

    private static final int CHOICES_KEPT = 6;

    private static final int MINIMUM_SAMPLES = 4;

    private List<Prototype> learned = new ArrayList<>();
    private FeatureExtractor extractor = new FeatureExtractor();
    private PrototypeMatcher matcher = new PrototypeMatcher();

    public int getSampleCount() {
        return learned.size();
    }

    public boolean isTrained() {
        return learned.size() >= MINIMUM_SAMPLES;
    }

    public void learn(Blob blob, char character) {
        CharacterNormaliser normaliser = MomentNormaliser.of(extractor.verticesOf(blob));
        List<OutlineEdge> edges = extractor.edgesOf(blob, normaliser);
        if (!edges.isEmpty()) {
            learned.add(new Prototype(character, "adaptive", edges));
        }
    }

    @Override
    public List<CharacterChoice> classify(Blob blob, BaselineModel baseline) {
        if (!isTrained()) {
            return new ArrayList<>();
        }
        CharacterNormaliser normaliser = MomentNormaliser.of(extractor.verticesOf(blob));
        List<OutlineEdge> edges = extractor.edgesOf(blob, normaliser);
        List<OutlineFeature> features = extractor.featuresOf(edges);
        if (features.isEmpty()) {
            return new ArrayList<>();
        }

        List<CharacterChoice> choices = new ArrayList<>();
        for (Prototype prototype : learned) {
            double rating = matcher.rating(features, prototype);
            int existing = -1;
            for (int i = 0; i < choices.size(); i++) {
                if (choices.get(i).character() == prototype.character()) {
                    existing = i;
                    break;
                }
            }
            if (existing < 0) {
                choices.add(new CharacterChoice(prototype.character(), rating, getName()));
            } else if (rating < choices.get(existing).rating()) {
                choices.set(existing, new CharacterChoice(prototype.character(), rating, getName()));
            }
        }
        return CharacterChoice.bestFirst(choices, CHOICES_KEPT);
    }

    @Override
    public String getName() {
        return "adaptive";
    }
}
