package io.github.nahushkashyap.ocr.recognition;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

public class BrokenCharacterAssociator {

    private static final int MAXIMUM_PIECES_PER_CHARACTER = 3;

    private static final int MAXIMUM_STATES = 4000;

    // Without this the search merges whatever reads well merged: 'tt' scores as 'n'.
    private static final double TOUCHING_GAP = 0.12;
    private static final double OVERLAP_FRACTION = 0.25;

    public List<RecognisedBlob> associate(
            List<Blob> pieces, BaselineModel baseline, CharacterClassifier classifier) {
        if (pieces.isEmpty()) {
            return new ArrayList<>();
        }

        Map<String, Candidate> classified = new HashMap<>();
        PriorityQueue<State> open = new PriorityQueue<>();
        double[] bestCost = new double[pieces.size() + 1];
        for (int i = 0; i <= pieces.size(); i++) {
            bestCost[i] = Double.MAX_VALUE;
        }

        open.add(new State(0, 0, null, null));
        bestCost[0] = 0;
        State finished = null;
        int expanded = 0;

        while (!open.isEmpty() && expanded < MAXIMUM_STATES) {
            State state = open.poll();
            expanded++;
            if (state.index() == pieces.size()) {
                finished = state;
                break;
            }
            if (state.cost() > bestCost[state.index()]) {
                continue;
            }

            for (int span = 1; span <= MAXIMUM_PIECES_PER_CHARACTER; span++) {
                int end = state.index() + span;
                if (end > pieces.size()) {
                    break;
                }
                if (span > 1 && !areFragments(pieces, state.index(), end, baseline)) {
                    break;
                }
                Candidate candidate = classified.computeIfAbsent(
                        state.index() + ":" + end,
                        key -> classify(pieces, state.index(), end, baseline, classifier));
                if (candidate == null) {
                    continue;
                }
                double cost = state.cost() + candidate.rating() + (span - 1) * 0.08;
                if (cost < bestCost[end]) {
                    bestCost[end] = cost;
                }
                open.add(new State(end, cost, state, candidate));
            }
        }

        if (finished == null) {
            return classifyEachSeparately(pieces, baseline, classifier);
        }

        List<RecognisedBlob> recognised = new ArrayList<>();
        for (State state = finished; state.candidate() != null; state = state.parent()) {
            recognised.add(0, new RecognisedBlob(state.candidate().blob(), state.candidate().choices()));
        }
        return recognised;
    }

    private boolean areFragments(List<Blob> pieces, int from, int to, BaselineModel baseline) {
        for (int i = from + 1; i < to; i++) {
            Blob previous = pieces.get(i - 1);
            Blob current = pieces.get(i);
            int overlap = Math.min(previous.getRight(), current.getRight())
                    - Math.max(previous.getX(), current.getX());
            int narrower = Math.min(previous.getWidth(), current.getWidth());
            boolean overlapping = narrower > 0 && overlap >= narrower * OVERLAP_FRACTION;
            boolean touching =
                    current.getX() - previous.getRight() <= baseline.xHeight() * TOUCHING_GAP;
            if (!overlapping && !touching) {
                return false;
            }
        }
        return true;
    }

    private Candidate classify(
            List<Blob> pieces,
            int from,
            int to,
            BaselineModel baseline,
            CharacterClassifier classifier) {
        List<Blob> group = new ArrayList<>(pieces.subList(from, to));
        Blob merged = group.size() == 1 ? group.get(0) : Blob.merge(group);
        List<CharacterChoice> choices = classifier.classify(merged, baseline);
        if (choices.isEmpty()) {
            return null;
        }
        return new Candidate(merged, choices, CharacterChoice.top(choices).rating());
    }

    private List<RecognisedBlob> classifyEachSeparately(
            List<Blob> pieces, BaselineModel baseline, CharacterClassifier classifier) {
        List<RecognisedBlob> recognised = new ArrayList<>();
        for (Blob piece : pieces) {
            recognised.add(new RecognisedBlob(piece, classifier.classify(piece, baseline)));
        }
        return recognised;
    }

    private record Candidate(Blob blob, List<CharacterChoice> choices, double rating) {
    }

    private record State(int index, double cost, State parent, Candidate candidate)
            implements Comparable<State> {

        @Override
        public int compareTo(State other) {
            return Double.compare(cost, other.cost);
        }
    }
}
