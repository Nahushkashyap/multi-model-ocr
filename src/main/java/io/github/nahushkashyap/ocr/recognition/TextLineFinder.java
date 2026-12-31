package io.github.nahushkashyap.ocr.recognition;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class TextLineFinder {

    private static final double SMALL_BLOB_FRACTION = 0.35;

    private static final double LINE_TOLERANCE = 0.55;

    private static final double CAP_TO_X_HEIGHT = 1.34;

    public List<TextLine> find(List<Blob> blobs) {
        List<TextLine> lines = new ArrayList<>();
        if (blobs.isEmpty()) {
            return lines;
        }

        double medianHeight = medianHeight(blobs);
        List<Blob> large = new ArrayList<>();
        List<Blob> small = new ArrayList<>();
        for (Blob blob : blobs) {
            if (blob.getHeight() >= medianHeight * SMALL_BLOB_FRACTION) {
                large.add(blob);
            } else {
                small.add(blob);
            }
        }
        sortByX(large);

        for (Blob blob : large) {
            TextLine target = null;
            double bestDistance = Double.MAX_VALUE;
            for (TextLine line : lines) {
                double predicted = line.getBaseline().baselineAt(blob.getCentreX());
                double distance = Math.abs(blob.getBottom() - predicted);
                if (distance < bestDistance && distance <= medianHeight * LINE_TOLERANCE) {
                    bestDistance = distance;
                    target = line;
                }
            }
            if (target == null) {
                target = new TextLine();
                lines.add(target);
            }
            target.getBlobs().add(blob);
            target.setBaseline(fitBaseline(target.getBlobs(), medianHeight));
        }

        for (Blob blob : small) {
            TextLine nearest = null;
            double bestDistance = Double.MAX_VALUE;
            for (TextLine line : lines) {
                double distance =
                        Math.abs(blob.getBottom() - line.getBaseline().baselineAt(blob.getCentreX()));
                if (distance < bestDistance) {
                    bestDistance = distance;
                    nearest = line;
                }
            }
            if (nearest != null && bestDistance <= medianHeight * 1.5) {
                nearest.getBlobs().add(blob);
            } else {
                TextLine own = new TextLine();
                own.getBlobs().add(blob);
                own.setBaseline(fitBaseline(own.getBlobs(), medianHeight));
                lines.add(own);
            }
        }

        for (TextLine line : lines) {
            sortByX(line.getBlobs());
            joinStackedMarks(line, medianHeight);
            line.setBaseline(fitBaseline(line.getBlobs(), medianHeight));
            applyXHeight(line, medianHeight);
        }
        sortLinesByBaseline(lines);
        return lines;
    }

    private void joinStackedMarks(TextLine line, double medianHeight) {
        List<Blob> blobs = line.getBlobs();
        boolean joined = true;
        while (joined) {
            joined = false;
            for (int i = 0; i < blobs.size() && !joined; i++) {
                for (int j = i + 1; j < blobs.size() && !joined; j++) {
                    Blob first = blobs.get(i);
                    Blob second = blobs.get(j);
                    if (!isMarkOver(first, second, medianHeight)
                            && !isMarkOver(second, first, medianHeight)) {
                        continue;
                    }
                    List<Blob> pair = new ArrayList<>();
                    pair.add(first);
                    pair.add(second);
                    blobs.set(i, Blob.merge(pair));
                    blobs.remove(j);
                    joined = true;
                }
            }
        }
        sortByX(blobs);
    }

    private boolean isMarkOver(Blob mark, Blob body, double medianHeight) {
        if (mark.getHeight() > medianHeight * 0.45 || mark.getBottom() > body.getY()) {
            return false;
        }
        int overlap = Math.min(mark.getRight(), body.getRight()) - Math.max(mark.getX(), body.getX());
        int narrower = Math.min(mark.getWidth(), body.getWidth());
        boolean centred = narrower > 0 && overlap >= narrower * 0.5;
        boolean close = body.getY() - mark.getBottom() <= medianHeight * 0.5;
        return centred && close;
    }

    // Most populous group only: descenders sit lower and tip the whole line.
    private BaselineModel fitBaseline(List<Blob> lineBlobs, double medianHeight) {
        int[] bottoms = new int[lineBlobs.size()];
        for (int i = 0; i < lineBlobs.size(); i++) {
            bottoms[i] = lineBlobs.get(i).getBottom();
        }
        int[] sorted = bottoms.clone();
        Arrays.sort(sorted);
        double medianBottom = sorted[sorted.length / 2];

        List<Blob> onBaseline = new ArrayList<>();
        for (Blob blob : lineBlobs) {
            if (Math.abs(blob.getBottom() - medianBottom) <= medianHeight * 0.25) {
                onBaseline.add(blob);
            }
        }
        if (onBaseline.size() < 2) {
            return new BaselineModel(0, medianBottom, medianHeight, medianHeight, medianHeight * 0.3);
        }

        double sumX = 0;
        double sumY = 0;
        double sumXy = 0;
        double sumXx = 0;
        for (Blob blob : onBaseline) {
            double x = blob.getCentreX();
            double y = blob.getBottom();
            sumX += x;
            sumY += y;
            sumXy += x * y;
            sumXx += x * x;
        }
        int count = onBaseline.size();
        double denominator = count * sumXx - sumX * sumX;
        double slope = Math.abs(denominator) < 1e-9 ? 0 : (count * sumXy - sumX * sumY) / denominator;
        // A page is askew, not sheared; a steep fit means the partition went wrong.
        slope = Math.max(-0.15, Math.min(0.15, slope));
        double intercept = (sumY - slope * sumX) / count;
        return new BaselineModel(
                slope, intercept, medianHeight, medianHeight, medianHeight * 0.3);
    }

    private void applyXHeight(TextLine line, double medianHeight) {
        BaselineModel fitted = line.getBaseline();
        List<Integer> heights = new ArrayList<>();
        for (Blob blob : line.getBlobs()) {
            double baseline = fitted.baselineAt(blob.getCentreX());
            boolean sitsOnBaseline = Math.abs(blob.getBottom() - baseline) <= medianHeight * 0.25;
            if (sitsOnBaseline && blob.getHeight() >= medianHeight * SMALL_BLOB_FRACTION) {
                heights.add(blob.getHeight());
            }
        }
        if (heights.isEmpty()) {
            return;
        }

        int[] sorted = new int[heights.size()];
        for (int i = 0; i < heights.size(); i++) {
            sorted[i] = heights.get(i);
        }
        Arrays.sort(sorted);

        int splitAt = -1;
        double widestRatio = 1.18;
        for (int i = 1; i < sorted.length; i++) {
            double ratio = (double) sorted[i] / sorted[i - 1];
            if (ratio > widestRatio) {
                widestRatio = ratio;
                splitAt = i;
            }
        }

        if (splitAt > 0) {
            double xHeight = sorted[splitAt / 2];
            double ascender = sorted[sorted.length - 1];
            line.setBaseline(new BaselineModel(
                    fitted.slope(), fitted.intercept(), xHeight, ascender, xHeight * 0.3));
            return;
        }

        double uniform = sorted[sorted.length / 2];
        line.setBaseline(new BaselineModel(
                fitted.slope(), fitted.intercept(), uniform, uniform, uniform * 0.3));
        line.setAlternativeBaseline(new BaselineModel(
                fitted.slope(),
                fitted.intercept(),
                uniform / CAP_TO_X_HEIGHT,
                uniform,
                uniform * 0.3 / CAP_TO_X_HEIGHT));
    }

    private double medianHeight(List<Blob> blobs) {
        int[] heights = new int[blobs.size()];
        for (int i = 0; i < blobs.size(); i++) {
            heights[i] = blobs.get(i).getHeight();
        }
        Arrays.sort(heights);
        return Math.max(1, heights[heights.length / 2]);
    }

    private static void sortByX(List<Blob> blobs) {
        for (int i = 1; i < blobs.size(); i++) {
            Blob current = blobs.get(i);
            int j = i - 1;
            while (j >= 0 && blobs.get(j).getX() > current.getX()) {
                blobs.set(j + 1, blobs.get(j));
                j--;
            }
            blobs.set(j + 1, current);
        }
    }

    private static void sortLinesByBaseline(List<TextLine> lines) {
        for (int i = 1; i < lines.size(); i++) {
            TextLine current = lines.get(i);
            int j = i - 1;
            while (j >= 0 && lines.get(j).getBaseline().intercept()
                    > current.getBaseline().intercept()) {
                lines.set(j + 1, lines.get(j));
                j--;
            }
            lines.set(j + 1, current);
        }
    }
}
