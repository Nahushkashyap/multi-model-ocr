package io.github.nahushkashyap.ocr.recognition;

import io.github.nahushkashyap.ocr.model.OcrImage;

import java.util.ArrayList;
import java.util.List;

public class PageRecogniser {

    // Set loosely this is worse than not adapting: a first-pass mistake gets learnt.
    private static final double TRAINING_THRESHOLD = 0.20;

    private static final double SECOND_PASS_THRESHOLD = 0.20;

    private static final int BASELINE_SAMPLE_BLOBS = 12;

    private TextLineFinder lineFinder = new TextLineFinder();
    private WordFinder wordFinder = new WordFinder();
    private WordRecogniser wordRecogniser = new WordRecogniser();
    private StaticCharacterClassifier staticClassifier;

    public PageRecogniser(PrototypeLibrary library) {
        this.staticClassifier = new StaticCharacterClassifier(library);
    }

    public Reading read(OcrImage page) {
        List<Blob> blobs = Blob.find(page);
        if (blobs.isEmpty()) {
            return new Reading("", 0.0, 0, 0);
        }

        List<TextLine> lines = lineFinder.find(blobs);
        for (TextLine line : lines) {
            resolveBaseline(line);
            List<TextWord> words = wordFinder.split(line);
            boolean fixedPitch = wordFinder.isFixedPitch(line);
            for (TextWord word : words) {
                word.setFixedPitch(fixedPitch);
            }
            line.setWords(words);
        }

        List<List<WordRecogniser.Result>> firstPass = new ArrayList<>();
        for (TextLine line : lines) {
            List<WordRecogniser.Result> results = new ArrayList<>();
            for (TextWord word : line.getWords()) {
                results.add(wordRecogniser.recognise(word, line.getBaseline(), staticClassifier));
            }
            firstPass.add(results);
        }

        AdaptiveClassifier adaptive = train(firstPass);
        CharacterClassifier both = new CombinedClassifier(staticClassifier, adaptive);
        int secondPassWords = 0;

        for (int lineIndex = 0; lineIndex < lines.size(); lineIndex++) {
            TextLine line = lines.get(lineIndex);
            List<WordRecogniser.Result> results = firstPass.get(lineIndex);
            for (int wordIndex = 0; wordIndex < results.size(); wordIndex++) {
                WordRecogniser.Result first = results.get(wordIndex);
                if (!adaptive.isTrained() || first.reading().rating() <= SECOND_PASS_THRESHOLD) {
                    continue;
                }
                WordRecogniser.Result second = wordRecogniser.recognise(
                        line.getWords().get(wordIndex), line.getBaseline(), both);
                secondPassWords++;
                if (second.reading().rating() < first.reading().rating()) {
                    results.set(wordIndex, second);
                }
            }
        }

        return assemble(firstPass, secondPassWords);
    }

    private void resolveBaseline(TextLine line) {
        BaselineModel alternative = line.getAlternativeBaseline();
        if (alternative == null) {
            return;
        }
        if (sampleCost(line, alternative) < sampleCost(line, line.getBaseline())) {
            line.setBaseline(alternative);
        }
    }

    private double sampleCost(TextLine line, BaselineModel baseline) {
        int sampled = Math.min(BASELINE_SAMPLE_BLOBS, line.getBlobs().size());
        if (sampled == 0) {
            return Double.MAX_VALUE;
        }
        double total = 0;
        for (int i = 0; i < sampled; i++) {
            List<CharacterChoice> choices =
                    staticClassifier.classify(line.getBlobs().get(i), baseline);
            total += CharacterChoice.top(choices).rating();
        }
        return total / sampled;
    }

    private AdaptiveClassifier train(List<List<WordRecogniser.Result>> firstPass) {
        AdaptiveClassifier adaptive = new AdaptiveClassifier();
        for (List<WordRecogniser.Result> line : firstPass) {
            for (WordRecogniser.Result result : line) {
                if (result.reading().rating() > TRAINING_THRESHOLD) {
                    continue;
                }
                String text = result.reading().text().replace(" ", "");
                if (text.length() != result.blobs().size()) {
                    continue;
                }
                for (int i = 0; i < text.length(); i++) {
                    adaptive.learn(result.blobs().get(i).blob(), text.charAt(i));
                }
            }
        }
        return adaptive;
    }

    private Reading assemble(List<List<WordRecogniser.Result>> pages, int secondPassWords) {
        StringBuilder text = new StringBuilder();
        double weighted = 0;
        int characters = 0;

        for (int lineIndex = 0; lineIndex < pages.size(); lineIndex++) {
            List<WordRecogniser.Result> line = pages.get(lineIndex);
            if (lineIndex > 0) {
                text.append('\n');
            }
            for (int wordIndex = 0; wordIndex < line.size(); wordIndex++) {
                WordRecogniser.Result result = line.get(wordIndex);
                if (wordIndex > 0) {
                    text.append(' ');
                }
                text.append(result.reading().text());
                int count = result.blobs().size();
                weighted += result.reading().rating() * count;
                characters += count;
            }
        }

        double confidence = characters == 0 ? 0.0 : Math.max(0, 1 - weighted / characters);
        return new Reading(text.toString(), confidence, characters, secondPassWords);
    }

    public record Reading(String text, double confidence, int characterCount, int secondPassWords) {
    }
    private static class CombinedClassifier implements CharacterClassifier {
    
        private static final int CHOICES_KEPT = 6;
    
        private CharacterClassifier first;
        private CharacterClassifier second;
    
        public CombinedClassifier(CharacterClassifier first, CharacterClassifier second) {
            this.first = first;
            this.second = second;
        }
    
        @Override
        public List<CharacterChoice> classify(Blob blob, BaselineModel baseline) {
            return CharacterChoice.merge(
                    first.classify(blob, baseline), second.classify(blob, baseline), CHOICES_KEPT);
        }
    
        @Override
        public String getName() {
            return first.getName() + "+" + second.getName();
        }
    }
}
