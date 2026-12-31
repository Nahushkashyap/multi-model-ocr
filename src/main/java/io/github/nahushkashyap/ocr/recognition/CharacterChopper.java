package io.github.nahushkashyap.ocr.recognition;

import java.util.ArrayList;
import java.util.List;

public class CharacterChopper {

    private static final double HORIZONTAL_PENALTY = 3.0;

    private static final int MINIMUM_PIECE_INK = 3;
    private static final int MINIMUM_PIECE_WIDTH = 2;

    public List<Blob> chop(Blob blob) {
        List<Cut> cuts = candidateCuts(blob);
        for (Cut cut : cuts) {
            List<Blob> pieces = apply(blob, cut);
            if (pieces.size() == 2) {
                return pieces;
            }
        }
        return new ArrayList<>();
    }

    public List<Blob> maximalChop(Blob blob, int limit) {
        List<Blob> pieces = new ArrayList<>();
        pieces.add(blob);

        while (pieces.size() < limit) {
            int widest = -1;
            for (int i = 0; i < pieces.size(); i++) {
                if (widest < 0 || pieces.get(i).getWidth() > pieces.get(widest).getWidth()) {
                    widest = i;
                }
            }
            if (widest < 0) {
                break;
            }
            List<Blob> split = chop(pieces.get(widest));
            if (split.size() != 2) {
                break;
            }
            pieces.remove(widest);
            pieces.addAll(split);
            sortByX(pieces);
        }
        sortByX(pieces);
        return pieces;
    }

    public List<Blob> chopAtColumn(Blob blob, int column) {
        if (column <= 0 || column >= blob.getWidth() - 1) {
            return new ArrayList<>();
        }
        return apply(blob, new Cut(
                new Outline.Vertex(column, 0),
                new Outline.Vertex(column, blob.getHeight() - 1),
                0));
    }

    private List<Cut> candidateCuts(Blob blob) {
        List<Cut> cuts = new ArrayList<>();
        if (blob.getOutlines().isEmpty()) {
            return cuts;
        }

        Outline outer = blob.getOutlines().get(0);
        List<Outline.Vertex> vertices = outer.approximate(blob.getHeight());
        if (vertices.size() < 4) {
            return cuts;
        }

        List<Outline.Vertex> concave = concaveVertices(vertices);
        for (int i = 0; i < concave.size(); i++) {
            for (int j = i + 1; j < concave.size(); j++) {
                Outline.Vertex from = concave.get(i);
                Outline.Vertex to = concave.get(j);
                if (!isInsideInk(blob, from, to)) {
                    continue;
                }
                cuts.add(new Cut(from, to, score(from, to, blob)));
            }
        }
        for (Outline.Vertex vertex : concave) {
            int column = vertex.x();
            if (column <= MINIMUM_PIECE_WIDTH || column >= blob.getWidth() - MINIMUM_PIECE_WIDTH) {
                continue;
            }
            cuts.add(new Cut(
                    new Outline.Vertex(column, 0),
                    new Outline.Vertex(column, blob.getHeight() - 1),
                    columnScore(blob, column)));
        }

        sortByScore(cuts);
        return cuts;
    }

    private List<Outline.Vertex> concaveVertices(
            List<Outline.Vertex> vertices) {
        double area = 0;
        int count = vertices.size();
        for (int i = 0; i < count; i++) {
            Outline.Vertex current = vertices.get(i);
            Outline.Vertex next = vertices.get((i + 1) % count);
            area += (double) current.x() * next.y() - (double) next.x() * current.y();
        }
        double orientation = Math.signum(area);

        List<Outline.Vertex> concave = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Outline.Vertex previous = vertices.get((i - 1 + count) % count);
            Outline.Vertex current = vertices.get(i);
            Outline.Vertex next = vertices.get((i + 1) % count);
            double cross = (double) (current.x() - previous.x()) * (next.y() - current.y())
                    - (double) (current.y() - previous.y()) * (next.x() - current.x());
            if (cross != 0 && Math.signum(cross) != orientation) {
                concave.add(current);
            }
        }
        return concave;
    }

    private double score(
            Outline.Vertex from, Outline.Vertex to, Blob blob) {
        double dx = Math.abs(from.x() - to.x());
        double dy = Math.abs(from.y() - to.y());
        double length = Math.hypot(dx, dy);
        double middle = Math.abs((from.x() + to.x()) / 2.0 - blob.getWidth() / 2.0);
        return length + HORIZONTAL_PENALTY * dx + middle * 0.5;
    }

    private double columnScore(Blob blob, int column) {
        int ink = 0;
        for (int row = 0; row < blob.getHeight(); row++) {
            if (blob.getMask()[row * blob.getWidth() + column]) {
                ink++;
            }
        }
        double middle = Math.abs(column - blob.getWidth() / 2.0);
        return blob.getHeight() + 2.0 * ink + 0.5 * middle;
    }

    private boolean isInsideInk(
            Blob blob, Outline.Vertex from, Outline.Vertex to) {
        int midX = (from.x() + to.x()) / 2;
        int midY = (from.y() + to.y()) / 2;
        if (midX < 0 || midY < 0 || midX >= blob.getWidth() || midY >= blob.getHeight()) {
            return false;
        }
        return blob.getMask()[midY * blob.getWidth() + midX];
    }

    private List<Blob> apply(Blob blob, Cut cut) {
        boolean[] cutMask = blob.getMask().clone();
        eraseLine(cutMask, blob.getWidth(), blob.getHeight(), cut);

        List<Blob> pieces = Blob.findInMask(
                cutMask, blob.getWidth(), blob.getHeight(), blob.getX(), blob.getY());
        List<Blob> usable = new ArrayList<>();
        for (Blob piece : pieces) {
            if (piece.getInkCount() >= MINIMUM_PIECE_INK && piece.getWidth() >= MINIMUM_PIECE_WIDTH) {
                usable.add(piece);
            }
        }
        if (usable.size() != 2) {
            return new ArrayList<>();
        }
        sortByX(usable);
        return usable;
    }

    private void eraseLine(boolean[] mask, int width, int height, Cut cut) {
        int x1 = cut.from().x();
        int y1 = cut.from().y();
        int x2 = cut.to().x();
        int y2 = cut.to().y();
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));

        for (int step = 0; step <= steps; step++) {
            double fraction = steps == 0 ? 0 : (double) step / steps;
            int x = (int) Math.round(x1 + fraction * (x2 - x1));
            int y = (int) Math.round(y1 + fraction * (y2 - y1));
            // Two pixels wide, or the flood fill walks diagonally back through the cut.
            for (int dx = 0; dx <= 1; dx++) {
                for (int dy = 0; dy <= 1; dy++) {
                    int px = x + dx;
                    int py = y + dy;
                    if (px >= 0 && py >= 0 && px < width && py < height) {
                        mask[py * width + px] = false;
                    }
                }
            }
        }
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

    private static void sortByScore(List<Cut> cuts) {
        for (int i = 1; i < cuts.size(); i++) {
            Cut current = cuts.get(i);
            int j = i - 1;
            while (j >= 0 && cuts.get(j).score() > current.score()) {
                cuts.set(j + 1, cuts.get(j));
                j--;
            }
            cuts.set(j + 1, current);
        }
    }

    private record Cut(
            Outline.Vertex from, Outline.Vertex to, double score) {
    }
}
