package io.github.nahushkashyap.ocr.recognition;

import java.util.ArrayList;
import java.util.List;

public class FeatureExtractor {

    public static final double FEATURE_LENGTH = 0.10;

    public List<OutlineEdge> edgesOf(Blob blob, CharacterNormaliser normaliser) {
        List<OutlineEdge> edges = new ArrayList<>();
        for (Outline outline : blob.getOutlines()) {
            List<Outline.Vertex> vertices = outline.approximate(blob.getHeight());
            for (int i = 0; i < vertices.size(); i++) {
                Outline.Vertex from = vertices.get(i);
                Outline.Vertex to = vertices.get((i + 1) % vertices.size());
                if (from.x() == to.x() && from.y() == to.y()) {
                    continue;
                }
                edges.add(new OutlineEdge(
                        normaliser.normaliseX(blob.getX() + from.x()),
                        normaliser.normaliseY(blob.getY() + from.y()),
                        normaliser.normaliseX(blob.getX() + to.x()),
                        normaliser.normaliseY(blob.getY() + to.y())));
            }
        }
        return edges;
    }

    public List<Outline.Vertex> verticesOf(Blob blob) {
        List<Outline.Vertex> all = new ArrayList<>();
        for (Outline outline : blob.getOutlines()) {
            all.addAll(outline.approximate(blob.getHeight()));
        }
        return all;
    }

    public List<OutlineFeature> featuresOf(List<OutlineEdge> edges) {
        List<OutlineFeature> features = new ArrayList<>();
        for (OutlineEdge edge : edges) {
            double length = edge.length();
            int pieces = Math.max(1, (int) Math.round(length / FEATURE_LENGTH));
            double angle = edge.angle();
            for (int piece = 0; piece < pieces; piece++) {
                double centre = (piece + 0.5) / pieces;
                features.add(new OutlineFeature(
                        edge.pointAtX(centre), edge.pointAtY(centre), angle, FEATURE_LENGTH));
            }
        }
        return features;
    }

    public List<OutlineFeature> prototypeFeaturesOf(List<OutlineEdge> edges) {
        List<OutlineFeature> features = new ArrayList<>();
        for (OutlineEdge edge : edges) {
            features.add(new OutlineFeature(edge.midX(), edge.midY(), edge.angle(), edge.length()));
        }
        return features;
    }
}

record OutlineEdge(double x1, double y1, double x2, double y2) {

    public double length() {
        return Math.hypot(x2 - x1, y2 - y1);
    }

    public double angle() {
        return Math.atan2(y2 - y1, x2 - x1);
    }

    public double midX() {
        return (x1 + x2) / 2;
    }

    public double midY() {
        return (y1 + y2) / 2;
    }

    // To the segment, not the infinite line: a feature past a stroke is not on it.
    public double distanceTo(double px, double py) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double lengthSquared = dx * dx + dy * dy;
        if (lengthSquared <= 0) {
            return Math.hypot(px - x1, py - y1);
        }
        double along = ((px - x1) * dx + (py - y1) * dy) / lengthSquared;
        double clamped = Math.max(0, Math.min(1, along));
        double nearestX = x1 + clamped * dx;
        double nearestY = y1 + clamped * dy;
        return Math.hypot(px - nearestX, py - nearestY);
    }

    public double pointAtX(double fraction) {
        return x1 + fraction * (x2 - x1);
    }

    public double pointAtY(double fraction) {
        return y1 + fraction * (y2 - y1);
    }
}

record OutlineFeature(double x, double y, double angle, double length) {

    public static double angleDifference(double first, double second) {
        double difference = Math.abs(first - second) % (2 * Math.PI);
        return difference > Math.PI ? 2 * Math.PI - difference : difference;
    }
}
