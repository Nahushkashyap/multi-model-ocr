package io.github.nahushkashyap.ocr.recognition;

import java.util.ArrayList;
import java.util.List;

public class Outline {

    private static final int[] NEIGHBOUR_DX = {-1, -1, 0, 1, 1, 1, 0, -1};
    private static final int[] NEIGHBOUR_DY = {0, -1, -1, -1, 0, 1, 1, 1};

    private int[] xs;
    private int[] ys;
    private boolean hole;

    private Outline(int[] xs, int[] ys, boolean hole) {
        this.xs = xs;
        this.ys = ys;
        this.hole = hole;
    }

    public int size() {
        return xs.length;
    }

    public int getX(int index) {
        return xs[index];
    }

    public int getY(int index) {
        return ys[index];
    }

    public boolean isHole() {
        return hole;
    }

    public static List<Outline> trace(boolean[] mask, int width, int height) {
        List<Outline> outlines = new ArrayList<>();

        Outline outer = traceRegion(mask, width, height, true, firstIndexOf(mask, true), false);
        if (outer != null) {
            outlines.add(outer);
        }

        boolean[] background = new boolean[mask.length];
        for (int i = 0; i < mask.length; i++) {
            background[i] = !mask[i];
        }
        boolean[] reachable = floodFromBorder(background, width, height);

        boolean[] seen = new boolean[mask.length];
        for (int index = 0; index < mask.length; index++) {
            if (!background[index] || reachable[index] || seen[index]) {
                continue;
            }
            List<Integer> region = collect(background, width, height, index, seen);
            Outline hole = traceRegion(background, width, height, true, region.get(0), true);
            if (hole != null) {
                outlines.add(hole);
            }
        }
        return outlines;
    }

    private static int firstIndexOf(boolean[] mask, boolean value) {
        for (int i = 0; i < mask.length; i++) {
            if (mask[i] == value) {
                return i;
            }
        }
        return -1;
    }

    private static Outline traceRegion(
            boolean[] bitmap, int width, int height, boolean target, int startIndex, boolean hole) {
        if (startIndex < 0) {
            return null;
        }

        int startX = startIndex % width;
        int startY = startIndex / width;
        List<Integer> pathX = new ArrayList<>();
        List<Integer> pathY = new ArrayList<>();

        int currentX = startX;
        int currentY = startY;
        int entry = 0;

        for (int step = 0; step < 8 * bitmap.length; step++) {
            pathX.add(currentX);
            pathY.add(currentY);

            int found = -1;
            for (int offset = 0; offset < 8; offset++) {
                int direction = (entry + offset) % 8;
                int nx = currentX + NEIGHBOUR_DX[direction];
                int ny = currentY + NEIGHBOUR_DY[direction];
                if (nx < 0 || ny < 0 || nx >= width || ny >= height) {
                    continue;
                }
                if (bitmap[ny * width + nx] == target) {
                    found = direction;
                    currentX = nx;
                    currentY = ny;
                    break;
                }
            }
            if (found < 0) {
                break;
            }
            // Re-enter behind the last step, so the walk hugs the same side of the region.
            entry = (found + 5) % 8;
            if (currentX == startX && currentY == startY) {
                break;
            }
        }

        if (pathX.size() < 3) {
            return null;
        }

        int[] xs = new int[pathX.size()];
        int[] ys = new int[pathY.size()];
        for (int i = 0; i < xs.length; i++) {
            xs[i] = pathX.get(i);
            ys[i] = pathY.get(i);
        }
        return new Outline(xs, ys, hole);
    }

    private static boolean[] floodFromBorder(boolean[] bitmap, int width, int height) {
        boolean[] reached = new boolean[bitmap.length];
        int[] stack = new int[bitmap.length];
        int size = 0;

        for (int x = 0; x < width; x++) {
            size = push(bitmap, reached, stack, size, x, 0, width);
            size = push(bitmap, reached, stack, size, x, height - 1, width);
        }
        for (int y = 0; y < height; y++) {
            size = push(bitmap, reached, stack, size, 0, y, width);
            size = push(bitmap, reached, stack, size, width - 1, y, width);
        }

        while (size > 0) {
            int index = stack[--size];
            int px = index % width;
            int py = index / width;
            size = push(bitmap, reached, stack, size, px - 1, py, width);
            size = push(bitmap, reached, stack, size, px + 1, py, width);
            size = push(bitmap, reached, stack, size, px, py - 1, width);
            size = push(bitmap, reached, stack, size, px, py + 1, width);
        }
        return reached;
    }

    private static int push(
            boolean[] bitmap, boolean[] reached, int[] stack, int size, int x, int y, int width) {
        if (x < 0 || y < 0 || x >= width || y >= bitmap.length / width) {
            return size;
        }
        int index = y * width + x;
        if (reached[index] || !bitmap[index]) {
            return size;
        }
        reached[index] = true;
        stack[size++] = index;
        return size;
    }

    private static List<Integer> collect(
            boolean[] bitmap, int width, int height, int startIndex, boolean[] seen) {
        List<Integer> region = new ArrayList<>();
        int[] stack = new int[bitmap.length];
        int size = 0;
        stack[size++] = startIndex;
        seen[startIndex] = true;

        while (size > 0) {
            int index = stack[--size];
            region.add(index);
            int px = index % width;
            int py = index / width;
            int[] dx = {-1, 1, 0, 0};
            int[] dy = {0, 0, -1, 1};
            for (int n = 0; n < 4; n++) {
                int nx = px + dx[n];
                int ny = py + dy[n];
                if (nx < 0 || ny < 0 || nx >= width || ny >= height) {
                    continue;
                }
                int neighbour = ny * width + nx;
                if (!seen[neighbour] && bitmap[neighbour]) {
                    seen[neighbour] = true;
                    stack[size++] = neighbour;
                }
            }
        }
        return region;
    }

    private static final double TOLERANCE_FRACTION = 0.045;
    private static final double MINIMUM_TOLERANCE = 0.75;

    public List<Vertex> approximate(int blobHeight) {
        double tolerance = Math.max(MINIMUM_TOLERANCE, TOLERANCE_FRACTION * blobHeight);
        int count = size();
        if (count < 4) {
            return allPoints();
        }

        int anchor = 0;
        int opposite = furthestFrom(anchor);
        boolean[] keep = new boolean[count];
        keep[anchor] = true;
        keep[opposite] = true;

        splitFarthest(anchor, opposite, tolerance, keep);
        splitFarthest(opposite, anchor, tolerance, keep);

        List<Vertex> vertices = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            if (keep[i]) {
                vertices.add(new Vertex(getX(i), getY(i)));
            }
        }
        return vertices;
    }

    private List<Vertex> allPoints() {
        List<Vertex> vertices = new ArrayList<>();
        for (int i = 0; i < size(); i++) {
            vertices.add(new Vertex(getX(i), getY(i)));
        }
        return vertices;
    }

    private int furthestFrom(int from) {
        double best = -1;
        int bestIndex = from;
        for (int i = 0; i < size(); i++) {
            double distance = Math.hypot(
                    getX(i) - getX(from), getY(i) - getY(from));
            if (distance > best) {
                best = distance;
                bestIndex = i;
            }
        }
        return bestIndex;
    }

    private void splitFarthest(int from, int to, double tolerance, boolean[] keep) {
        int count = size();
        int steps = (to - from + count) % count;
        if (steps < 2) {
            return;
        }

        double x1 = getX(from);
        double y1 = getY(from);
        double x2 = getX(to);
        double y2 = getY(to);

        double worst = -1;
        int worstIndex = -1;
        for (int step = 1; step < steps; step++) {
            int index = (from + step) % count;
            double distance = perpendicularDistance(
                    getX(index), getY(index), x1, y1, x2, y2);
            if (distance > worst) {
                worst = distance;
                worstIndex = index;
            }
        }

        if (worstIndex < 0 || worst <= tolerance) {
            return;
        }
        keep[worstIndex] = true;
        splitFarthest(from, worstIndex, tolerance, keep);
        splitFarthest(worstIndex, to, tolerance, keep);
    }

    private double perpendicularDistance(
            double px, double py, double x1, double y1, double x2, double y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double lengthSquared = dx * dx + dy * dy;
        if (lengthSquared <= 0) {
            return Math.hypot(px - x1, py - y1);
        }
        return Math.abs(dy * (px - x1) - dx * (py - y1)) / Math.sqrt(lengthSquared);
    }

    public record Vertex(int x, int y) {
    }
}
