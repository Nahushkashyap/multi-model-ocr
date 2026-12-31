package io.github.nahushkashyap.ocr.recognition;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class PrototypeLibrary {

    // Narrow punctuation is left out: at these sizes its outline matches anything.
    private static final String ALPHABET =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789.,-";

    // Bundled fonts, not the operating system’s, so the .op files are reproducible.
    private static final String[] FONT_FILES =
            {"DejaVuSans.ttf", "DejaVuSerif.ttf", "DejaVuSansMono.ttf"};

    private static final int POINT_SIZE = 64;

    private List<Prototype> prototypes = new ArrayList<>();
    private List<Character> characters = new ArrayList<>();
    private FeatureExtractor extractor = new FeatureExtractor();

    public PrototypeLibrary() {
        for (char character : ALPHABET.toCharArray()) {
            characters.add(character);
        }
        for (String fontFile : FONT_FILES) {
            train(fontFile);
        }
    }

    public List<Prototype> getPrototypes() {
        return prototypes;
    }

    public List<Character> getCharacters() {
        return characters;
    }

    public List<Prototype> forCharacter(char character) {
        List<Prototype> matching = new ArrayList<>();
        for (Prototype prototype : prototypes) {
            if (prototype.character() == character) {
                matching.add(prototype);
            }
        }
        return matching;
    }

    private void train(String fontFile) {
        Font font = loadFont(fontFile);
        int canvas = POINT_SIZE * 3;
        int baseline = POINT_SIZE * 2;

        double xHeight = measureXHeight(font, canvas, baseline);
        for (char character : ALPHABET.toCharArray()) {
            Blob blob = renderBlob(character, font, canvas, baseline);
            if (blob == null) {
                continue;
            }
            CharacterNormaliser normaliser = new BaselineNormaliser(
                    blob.getX() + blob.getWidth() / 2.0, baseline, xHeight);
            List<OutlineEdge> edges = extractor.edgesOf(blob, normaliser);
            if (!edges.isEmpty()) {
                prototypes.add(new Prototype(character, fontFile, edges));
            }
        }
    }

    private double measureXHeight(Font font, int canvas, int baseline) {
        Blob sample = renderBlob('x', font, canvas, baseline);
        return sample == null ? POINT_SIZE / 2.0 : sample.getHeight();
    }

    private Font loadFont(String fontFile) {
        try (InputStream stream = getClass().getResourceAsStream("/fonts/" + fontFile)) {
            return Font.createFont(Font.TRUETYPE_FONT, stream).deriveFont((float) POINT_SIZE);
        } catch (FontFormatException | IOException ex) {
            throw new IllegalStateException("Could not load /fonts/" + fontFile, ex);
        }
    }

    private Blob renderBlob(char character, Font font, int canvas, int baseline) {
        BufferedImage image = new BufferedImage(canvas, canvas, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, canvas, canvas);
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        graphics.setColor(Color.BLACK);
        graphics.setFont(font);
        FontMetrics metrics = graphics.getFontMetrics();
        graphics.drawString(String.valueOf(character), POINT_SIZE, baseline);
        graphics.dispose();
        if (metrics == null) {
            return null;
        }

        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = -1;
        int maxY = -1;
        for (int y = 0; y < canvas; y++) {
            for (int x = 0; x < canvas; x++) {
                if ((image.getRGB(x, y) & 0xFF) < 128) {
                    minX = Math.min(minX, x);
                    maxX = Math.max(maxX, x);
                    minY = Math.min(minY, y);
                    maxY = Math.max(maxY, y);
                }
            }
        }
        if (maxX < 0) {
            return null;
        }

        int width = maxX - minX + 1;
        int height = maxY - minY + 1;
        boolean[] mask = new boolean[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                mask[y * width + x] = (image.getRGB(minX + x, minY + y) & 0xFF) < 128;
            }
        }
        return new Blob(minX, minY, width, height, mask);
    }
}

record Prototype(char character, String source, List<OutlineEdge> edges) {

    public double totalLength() {
        double total = 0;
        for (OutlineEdge edge : edges) {
            total += edge.length();
        }
        return total;
    }
}

class PrototypeMatcher {

    private static final double POSITION_TOLERANCE = 0.18;
    private static final double ANGLE_TOLERANCE = 0.60;

    public double rating(List<OutlineFeature> features, Prototype prototype) {
        if (features.isEmpty() || prototype.edges().isEmpty()) {
            return 1.0;
        }
        double fromUnknown = evidenceForFeatures(features, prototype);
        double fromPrototype = evidenceForPrototype(features, prototype);
        return Math.max(0, Math.min(1, 1 - (fromUnknown + fromPrototype) / 2));
    }

    private double evidenceForFeatures(List<OutlineFeature> features, Prototype prototype) {
        double total = 0;
        for (OutlineFeature feature : features) {
            double best = 0;
            for (OutlineEdge edge : prototype.edges()) {
                best = Math.max(best, evidence(edge, feature.x(), feature.y(), feature.angle()));
            }
            total += best;
        }
        return total / features.size();
    }

    private double evidenceForPrototype(List<OutlineFeature> features, Prototype prototype) {
        double weighted = 0;
        double totalLength = 0;

        for (OutlineEdge edge : prototype.edges()) {
            int samples = Math.max(2, (int) Math.ceil(edge.length() / FeatureExtractor.FEATURE_LENGTH));
            double covered = 0;
            for (int sample = 0; sample < samples; sample++) {
                double fraction = (sample + 0.5) / samples;
                double sampleX = edge.pointAtX(fraction);
                double sampleY = edge.pointAtY(fraction);
                double best = 0;
                for (OutlineFeature feature : features) {
                    double distance = Math.hypot(feature.x() - sampleX, feature.y() - sampleY);
                    best = Math.max(best, evidence(distance, edge.angle(), feature.angle()));
                }
                covered += best;
            }
            double length = edge.length();
            weighted += length * (covered / samples);
            totalLength += length;
        }
        return totalLength <= 0 ? 0 : weighted / totalLength;
    }

    private double evidence(OutlineEdge edge, double x, double y, double angle) {
        return evidence(edge.distanceTo(x, y), edge.angle(), angle);
    }

    private double evidence(double distance, double edgeAngle, double featureAngle) {
        double positionCost = distance / POSITION_TOLERANCE;
        double angleCost = OutlineFeature.angleDifference(edgeAngle, featureAngle) / ANGLE_TOLERANCE;
        return 1 / (1 + positionCost * positionCost + angleCost * angleCost);
    }
}
