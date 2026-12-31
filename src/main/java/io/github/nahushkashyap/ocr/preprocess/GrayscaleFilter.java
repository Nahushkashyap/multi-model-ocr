package io.github.nahushkashyap.ocr.preprocess;

import java.awt.image.BufferedImage;

public class GrayscaleFilter extends ImageFilter {

    public static final String NAME = "GRAYSCALE";

    @Override
    protected BufferedImage transform(BufferedImage source) {
        BufferedImage output = new BufferedImage(
                source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                int grey = luminance(source.getRGB(x, y));
                output.setRGB(x, y, (grey << 16) | (grey << 8) | grey);
            }
        }
        return output;
    }

    @Override
    public String getName() {
        return NAME;
    }
}
