package io.github.nahushkashyap.ocr.preprocess;

import java.awt.image.BufferedImage;

// Turns the page black and white using Otsu's method.
public class ThresholdFilter extends ImageFilter {

    public static final String NAME = "OTSU_THRESHOLD";

    private static final int LEVELS = 256;

    @Override
    protected BufferedImage transform(BufferedImage source) {
        int threshold = computeOtsuThreshold(source);
        BufferedImage output = new BufferedImage(
                source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                boolean ink = luminance(source.getRGB(x, y)) <= threshold;
                output.setRGB(x, y, ink ? 0x000000 : 0xFFFFFF);
            }
        }
        return output;
    }

    // Picks the grey level that maximises the variance between the two halves.
    public static int computeOtsuThreshold(BufferedImage source) {
        long[] histogram = new long[LEVELS];
        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                histogram[luminance(source.getRGB(x, y))]++;
            }
        }

        long total = (long) source.getWidth() * source.getHeight();
        double weightedTotal = 0;
        for (int level = 0; level < LEVELS; level++) {
            weightedTotal += (double) level * histogram[level];
        }

        double backgroundWeighted = 0;
        long backgroundCount = 0;
        double bestVariance = -1;
        int bestThreshold = 0;

        for (int level = 0; level < LEVELS; level++) {
            backgroundCount += histogram[level];
            if (backgroundCount == 0) {
                continue;
            }
            long foregroundCount = total - backgroundCount;
            if (foregroundCount == 0) {
                break;
            }

            backgroundWeighted += (double) level * histogram[level];
            double backgroundMean = backgroundWeighted / backgroundCount;
            double foregroundMean = (weightedTotal - backgroundWeighted) / foregroundCount;
            double spread = backgroundMean - foregroundMean;
            double variance = (double) backgroundCount * foregroundCount * spread * spread;

            if (variance > bestVariance) {
                bestVariance = variance;
                bestThreshold = level;
            }
        }
        return bestThreshold;
    }

    @Override
    public String getName() {
        return NAME;
    }
}
