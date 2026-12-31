package io.github.nahushkashyap.ocr.model;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

// A page image plus the names of the filters applied to it.
public class OcrImage {

    private BufferedImage image;
    private List<String> appliedFilters;

    public OcrImage(BufferedImage image) {
        this(image, new ArrayList<>());
    }

    private OcrImage(BufferedImage image, List<String> appliedFilters) {
        this.image = image;
        this.appliedFilters = appliedFilters;
    }

    public BufferedImage getImage() {
        return image;
    }

    public int getWidth() {
        return image.getWidth();
    }

    public int getHeight() {
        return image.getHeight();
    }

    public List<String> getAppliedFilters() {
        return appliedFilters;
    }

    public OcrImage withFilterApplied(BufferedImage transformed, String filterName) {
        List<String> trail = new ArrayList<>(appliedFilters);
        trail.add(filterName);
        return new OcrImage(transformed, trail);
    }

    public boolean isForeground(int x, int y) {
        int rgb = image.getRGB(x, y);
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        return (r * 299 + g * 587 + b * 114) / 1000 < 128;
    }
}
