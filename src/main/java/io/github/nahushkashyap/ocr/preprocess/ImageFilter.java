package io.github.nahushkashyap.ocr.preprocess;

import io.github.nahushkashyap.ocr.model.OcrImage;

import java.awt.image.BufferedImage;

// Chain of Responsibility: each filter transforms the image, then passes it on.
public abstract class ImageFilter {

    private ImageFilter nextFilter;

    public ImageFilter linkWith(ImageFilter next) {
        this.nextFilter = next;
        return next;
    }

    public final OcrImage apply(OcrImage input) {
        OcrImage transformed = input.withFilterApplied(transform(input.getImage()), getName());
        return nextFilter == null ? transformed : nextFilter.apply(transformed);
    }

    protected abstract BufferedImage transform(BufferedImage source);

    public abstract String getName();

    protected static int luminance(int rgb) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        return (r * 299 + g * 587 + b * 114) / 1000;
    }
}
