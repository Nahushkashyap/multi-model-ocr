package io.github.nahushkashyap.ocr.recognition;

import java.util.ArrayList;
import java.util.List;

public class WordRecogniser {

    private static final double CHOP_THRESHOLD = 0.32;

    private static final double ASSOCIATE_THRESHOLD = 0.28;

    private static final int MAXIMUM_CHOPS = 6;

    private static final int MAXIMUM_PIECES_PER_BLOB = 4;

    // Per word, not per blob: one blob otherwise takes the whole allowance.
    private static final int MAXIMUM_PIECES_PER_WORD = 28;

    private static final double MINIMUM_PIECE_FRACTION = 0.18;

    private CharacterChopper chopper = new CharacterChopper();
    private BrokenCharacterAssociator associator = new BrokenCharacterAssociator();
    private LinguisticPermuter permuter = new LinguisticPermuter();

    public Result recognise(TextWord word, BaselineModel baseline, CharacterClassifier classifier) {
        if (word.getBlobs().isEmpty()) {
            return new Result(new ArrayList<>(), new LinguisticPermuter.Reading("", 1.0, "empty"));
        }

        List<RecognisedBlob> recognised = word.isFixedPitch()
                ? classifyAll(word.getBlobs(), baseline, classifier)
                : chopAndAssociate(word, baseline, classifier);

        LinguisticPermuter.Reading reading =
                permuter.chooseWithBreaks(recognised, word.getFuzzyBreaks());
        return new Result(recognised, reading);
    }

    private List<RecognisedBlob> chopAndAssociate(
            TextWord word, BaselineModel baseline, CharacterClassifier classifier) {
        List<RecognisedBlob> best = classifyAll(word.getBlobs(), baseline, classifier);
        double bestRating = permuter.chooseWithBreaks(best, word.getFuzzyBreaks()).rating();

        boolean[] exhausted = new boolean[best.size()];
        for (int attempt = 0; attempt < MAXIMUM_CHOPS; attempt++) {
            int worst = worstUnchopped(best, exhausted);
            if (worst < 0) {
                break;
            }
            List<RecognisedBlob> candidate = withChop(best, worst, baseline, classifier);
            if (candidate == null) {
                exhausted[worst] = true;
                continue;
            }
            // Judged on the word: two halves of a digit each read better than the digit.
            double rating = permuter.chooseWithBreaks(candidate, word.getFuzzyBreaks()).rating();
            if (rating >= bestRating) {
                exhausted[worst] = true;
                continue;
            }
            best = candidate;
            bestRating = rating;
            exhausted = new boolean[best.size()];
        }

        if (bestRating > ASSOCIATE_THRESHOLD) {
            List<Blob> pieces = new ArrayList<>();
            for (Blob blob : word.getBlobs()) {
                pieces.addAll(chopper.maximalChop(blob, MAXIMUM_PIECES_PER_BLOB));
            }
            if (pieces.size() <= MAXIMUM_PIECES_PER_WORD) {
                List<RecognisedBlob> associated = associator.associate(pieces, baseline, classifier);
                if (!associated.isEmpty()
                        && permuter.chooseWithBreaks(associated, word.getFuzzyBreaks()).rating()
                                < bestRating) {
                    return associated;
                }
            }
        }
        return best;
    }

    private List<RecognisedBlob> withChop(
            List<RecognisedBlob> recognised,
            int index,
            BaselineModel baseline,
            CharacterClassifier classifier) {
        List<Blob> pieces = chopper.chop(recognised.get(index).blob());
        if (pieces.size() != 2) {
            return null;
        }
        double narrowest = Math.min(pieces.get(0).getWidth(), pieces.get(1).getWidth());
        if (narrowest < baseline.xHeight() * MINIMUM_PIECE_FRACTION) {
            return null;
        }

        List<RecognisedBlob> replacement = classifyAll(pieces, baseline, classifier);
        if (replacement.size() != 2) {
            return null;
        }
        List<RecognisedBlob> merged = new ArrayList<>(recognised);
        merged.remove(index);
        merged.addAll(index, replacement);
        return merged;
    }

    private int worstUnchopped(List<RecognisedBlob> recognised, boolean[] exhausted) {
        int worst = -1;
        for (int i = 0; i < recognised.size(); i++) {
            if (i < exhausted.length && exhausted[i]) {
                continue;
            }
            double rating = recognised.get(i).top().rating();
            if (rating <= CHOP_THRESHOLD) {
                continue;
            }
            if (worst < 0 || rating > recognised.get(worst).top().rating()) {
                worst = i;
            }
        }
        return worst;
    }

    private List<RecognisedBlob> classifyAll(
            List<Blob> blobs, BaselineModel baseline, CharacterClassifier classifier) {
        List<RecognisedBlob> recognised = new ArrayList<>();
        for (Blob blob : blobs) {
            recognised.add(new RecognisedBlob(blob, classifier.classify(blob, baseline)));
        }
        return recognised;
    }

    public record Result(List<RecognisedBlob> blobs, LinguisticPermuter.Reading reading) {
    }
}

record RecognisedBlob(Blob blob, List<CharacterChoice> choices) {

    public CharacterChoice top() {
        return CharacterChoice.top(choices);
    }
}
