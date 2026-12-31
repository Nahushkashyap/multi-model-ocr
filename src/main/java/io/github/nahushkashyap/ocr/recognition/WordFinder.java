package io.github.nahushkashyap.ocr.recognition;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class WordFinder {

    private static final double FUZZY_FRACTION = 0.70;

    private static final int MAXIMUM_FUZZY_BREAKS = 3;

    public List<TextWord> split(TextLine line) {
        List<Blob> blobs = line.getBlobs();
        List<TextWord> words = new ArrayList<>();
        if (blobs.isEmpty()) {
            return words;
        }
        if (blobs.size() == 1) {
            words.add(TextWord.of(blobs));
            return words;
        }

        BaselineModel baseline = line.getBaseline();
        int[] gaps = new int[blobs.size() - 1];
        for (int i = 1; i < blobs.size(); i++) {
            Blob previous = blobs.get(i - 1);
            Blob current = blobs.get(i);
            int previousRight = bandExtent(previous, baseline)[1];
            int currentLeft = bandExtent(current, baseline)[0];
            gaps[i - 1] = Math.max(0, currentLeft - previousRight);
        }

        double spaceThreshold = spaceThreshold(gaps, baseline.xHeight());
        double fuzzyThreshold = spaceThreshold * FUZZY_FRACTION;

        List<Blob> current = new ArrayList<>();
        List<Integer> fuzzy = new ArrayList<>();
        current.add(blobs.get(0));

        for (int i = 1; i < blobs.size(); i++) {
            int gap = gaps[i - 1];
            if (gap >= spaceThreshold) {
                words.add(new TextWord(new ArrayList<>(current), trimFuzzy(fuzzy, gaps, current)));
                current = new ArrayList<>();
                fuzzy = new ArrayList<>();
            } else if (gap >= fuzzyThreshold) {
                fuzzy.add(current.size());
            }
            current.add(blobs.get(i));
        }
        if (!current.isEmpty()) {
            words.add(new TextWord(new ArrayList<>(current), trimFuzzy(fuzzy, gaps, current)));
        }
        return words;
    }

    private int[] bandExtent(Blob blob, BaselineModel baseline) {
        double centre = blob.getCentreX();
        double bottom = baseline.baselineAt(centre);
        double top = bottom - baseline.xHeight();

        int left = Integer.MAX_VALUE;
        int right = Integer.MIN_VALUE;
        for (int row = 0; row < blob.getHeight(); row++) {
            int pageY = blob.getY() + row;
            if (pageY < top || pageY > bottom) {
                continue;
            }
            for (int column = 0; column < blob.getWidth(); column++) {
                if (blob.getMask()[row * blob.getWidth() + column]) {
                    left = Math.min(left, blob.getX() + column);
                    right = Math.max(right, blob.getX() + column);
                }
            }
        }
        if (right < left) {
            return new int[] {blob.getX(), blob.getRight()};
        }
        return new int[] {left, right + 1};
    }

    private double spaceThreshold(int[] gaps, double xHeight) {
        double floor = Math.max(2, xHeight * 0.45);
        if (gaps.length < 2) {
            return Math.max(floor, xHeight * 0.6);
        }

        int[] sorted = gaps.clone();
        Arrays.sort(sorted);

        int split = -1;
        double bestVariance = -1;
        for (int k = 1; k < sorted.length; k++) {
            if (sorted[k] == sorted[k - 1]) {
                continue;
            }
            double spread = mean(sorted, 0, k) - mean(sorted, k, sorted.length);
            double variance = (double) k * (sorted.length - k) * spread * spread;
            if (variance > bestVariance) {
                bestVariance = variance;
                split = k;
            }
        }
        if (split < 0) {
            return Math.max(floor, xHeight * 0.6);
        }

        double narrow = mean(sorted, 0, split);
        double wide = mean(sorted, split, sorted.length);
        // Touching letters give a narrow mean of zero; without this every letter is a word.
        if (wide < narrow * 1.8 + 1.0) {
            return Math.max(floor, xHeight * 0.6);
        }
        return Math.max(floor, (sorted[split - 1] + sorted[split]) / 2.0);
    }

    private List<Integer> trimFuzzy(List<Integer> fuzzy, int[] gaps, List<Blob> word) {
        if (fuzzy.size() <= MAXIMUM_FUZZY_BREAKS) {
            return new ArrayList<>(fuzzy);
        }
        return new ArrayList<>(fuzzy.subList(0, MAXIMUM_FUZZY_BREAKS));
    }

    private static double mean(int[] values, int from, int to) {
        if (to <= from) {
            return 0;
        }
        long total = 0;
        for (int i = from; i < to; i++) {
            total += values[i];
        }
        return (double) total / (to - from);
    }

    private static final int MINIMUM_BLOBS = 4;

    private static final double PITCH_TOLERANCE = 0.14;

    public boolean isFixedPitch(TextLine line) {
        return pitchOf(line) > 0;
    }

    public double pitchOf(TextLine line) {
        List<Blob> blobs = line.getBlobs();
        if (blobs.size() < MINIMUM_BLOBS) {
            return 0;
        }

        List<Double> advances = new ArrayList<>();
        for (int i = 1; i < blobs.size(); i++) {
            double advance = blobs.get(i).getCentreX() - blobs.get(i - 1).getCentreX();
            if (advance > 0) {
                advances.add(advance);
            }
        }
        if (advances.size() < MINIMUM_BLOBS - 1) {
            return 0;
        }

        double[] sorted = new double[advances.size()];
        for (int i = 0; i < advances.size(); i++) {
            sorted[i] = advances.get(i);
        }
        Arrays.sort(sorted);
        double pitch = sorted[sorted.length / 2];
        if (pitch <= 0) {
            return 0;
        }

        double error = 0;
        for (double advance : advances) {
            double cells = Math.max(1, Math.round(advance / pitch));
            error += Math.abs(advance - cells * pitch) / pitch;
        }
        return error / advances.size() <= PITCH_TOLERANCE ? pitch : 0;
    }
}
