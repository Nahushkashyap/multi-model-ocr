package io.github.nahushkashyap.ocr.recognition;

import java.util.ArrayList;
import java.util.List;

public class ClassPruner {

    private static final int POSITION_BUCKETS = 16;
    private static final int ANGLE_BUCKETS = 8;

    private static final double X_MINIMUM = -1.6;
    private static final double X_MAXIMUM = 1.6;
    private static final double Y_MINIMUM = -1.0;
    private static final double Y_MAXIMUM = 2.0;

    private static final int SHORTLIST_SIZE = 20;

    private List<Character> classes = new ArrayList<>();
    private List<List<Integer>> cellsPerClass = new ArrayList<>();

    public ClassPruner(List<Character> characters) {
        this.classes.addAll(characters);
        for (int i = 0; i < classes.size(); i++) {
            cellsPerClass.add(new ArrayList<>());
        }
    }

    public List<Character> getClasses() {
        return classes;
    }

    public void add(Prototype prototype) {
        int classIndex = classes.indexOf(prototype.character());
        if (classIndex < 0) {
            return;
        }
        List<Integer> cells = cellsPerClass.get(classIndex);
        for (OutlineEdge edge : prototype.edges()) {
            int samples =
                    Math.max(2, (int) Math.ceil(edge.length() / FeatureExtractor.FEATURE_LENGTH));
            for (int sample = 0; sample <= samples; sample++) {
                double fraction = (double) sample / samples;
                int index = cellIndex(
                        bucketX(edge.pointAtX(fraction)),
                        bucketY(edge.pointAtY(fraction)),
                        bucketAngle(edge.angle()));
                if (!cells.contains(index)) {
                    cells.add(index);
                }
            }
        }
    }

    public List<Character> shortlist(List<OutlineFeature> features) {
        boolean[] reached = new boolean[POSITION_BUCKETS * POSITION_BUCKETS * ANGLE_BUCKETS];
        for (OutlineFeature feature : features) {
            markWithNeighbours(reached, feature.x(), feature.y(), feature.angle());
        }

        // Coverage of the class, not hits on it: on raw hits a capital W beats everything.
        double[] score = new double[classes.size()];
        for (int classIndex = 0; classIndex < classes.size(); classIndex++) {
            List<Integer> cells = cellsPerClass.get(classIndex);
            if (cells.isEmpty()) {
                continue;
            }
            int covered = 0;
            for (int cell : cells) {
                if (reached[cell]) {
                    covered++;
                }
            }
            score[classIndex] = (double) covered / cells.size();
        }

        List<Character> shortlist = new ArrayList<>();
        boolean[] taken = new boolean[classes.size()];
        for (int place = 0; place < Math.min(SHORTLIST_SIZE, classes.size()); place++) {
            int best = -1;
            for (int classIndex = 0; classIndex < classes.size(); classIndex++) {
                if (!taken[classIndex] && score[classIndex] > 0
                        && (best < 0 || score[classIndex] > score[best])) {
                    best = classIndex;
                }
            }
            if (best < 0) {
                break;
            }
            taken[best] = true;
            shortlist.add(classes.get(best));
        }

        if (shortlist.isEmpty()) {
            shortlist.addAll(classes);
        }
        return shortlist;
    }

    private void markWithNeighbours(boolean[] reached, double x, double y, double angle) {
        int baseX = bucketX(x);
        int baseY = bucketY(y);
        int baseAngle = bucketAngle(angle);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int da = -1; da <= 1; da++) {
                    int bx = baseX + dx;
                    int by = baseY + dy;
                    if (bx < 0 || by < 0 || bx >= POSITION_BUCKETS || by >= POSITION_BUCKETS) {
                        continue;
                    }
                    int ba = (baseAngle + da + ANGLE_BUCKETS) % ANGLE_BUCKETS;
                    reached[cellIndex(bx, by, ba)] = true;
                }
            }
        }
    }

    private int cellIndex(int x, int y, int angle) {
        return (x * POSITION_BUCKETS + y) * ANGLE_BUCKETS + angle;
    }

    private int bucketX(double x) {
        return bucket(x, X_MINIMUM, X_MAXIMUM);
    }

    private int bucketY(double y) {
        return bucket(y, Y_MINIMUM, Y_MAXIMUM);
    }

    private int bucket(double value, double minimum, double maximum) {
        double scaled = (value - minimum) / (maximum - minimum) * POSITION_BUCKETS;
        return Math.max(0, Math.min(POSITION_BUCKETS - 1, (int) scaled));
    }

    private int bucketAngle(double angle) {
        double turns = (angle + 2 * Math.PI) % (2 * Math.PI) / (2 * Math.PI);
        return Math.max(0, Math.min(ANGLE_BUCKETS - 1, (int) (turns * ANGLE_BUCKETS)));
    }
}
