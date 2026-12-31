package io.github.nahushkashyap.ocr.recognition;

import java.util.ArrayList;
import java.util.List;

public class TextLine {

    private List<Blob> blobs = new ArrayList<>();
    private List<TextWord> words = new ArrayList<>();
    private BaselineModel baseline;
    private BaselineModel alternativeBaseline;

    public List<Blob> getBlobs() {
        return blobs;
    }

    public List<TextWord> getWords() {
        return words;
    }

    public void setWords(List<TextWord> words) {
        this.words = words;
    }

    public BaselineModel getBaseline() {
        return baseline;
    }

    public void setBaseline(BaselineModel baseline) {
        this.baseline = baseline;
    }

    public BaselineModel getAlternativeBaseline() {
        return alternativeBaseline;
    }

    public void setAlternativeBaseline(BaselineModel alternativeBaseline) {
        this.alternativeBaseline = alternativeBaseline;
    }

    public int getTop() {
        int top = Integer.MAX_VALUE;
        for (Blob blob : blobs) {
            top = Math.min(top, blob.getY());
        }
        return top == Integer.MAX_VALUE ? 0 : top;
    }

    public int getBottom() {
        int bottom = Integer.MIN_VALUE;
        for (Blob blob : blobs) {
            bottom = Math.max(bottom, blob.getBottom());
        }
        return bottom == Integer.MIN_VALUE ? 0 : bottom;
    }
}

record BaselineModel(
        double slope, double intercept, double xHeight, double ascender, double descender) {

    public double baselineAt(double x) {
        return slope * x + intercept;
    }

    public double meanlineAt(double x) {
        return baselineAt(x) - xHeight;
    }

    public double ascenderAt(double x) {
        return baselineAt(x) - ascender;
    }

    public double descenderAt(double x) {
        return baselineAt(x) + descender;
    }
}

class TextWord {

    private List<Blob> blobs;
    private List<Integer> fuzzyBreaks;
    private boolean fixedPitch;

    public TextWord(List<Blob> blobs, List<Integer> fuzzyBreaks) {
        this.blobs = blobs;
        this.fuzzyBreaks = fuzzyBreaks;
    }

    public List<Blob> getBlobs() {
        return blobs;
    }

    public List<Integer> getFuzzyBreaks() {
        return fuzzyBreaks;
    }

    public boolean isFixedPitch() {
        return fixedPitch;
    }

    public void setFixedPitch(boolean fixedPitch) {
        this.fixedPitch = fixedPitch;
    }

    public void setBlobs(List<Blob> blobs) {
        this.blobs = blobs;
    }

    public int getLeft() {
        int left = Integer.MAX_VALUE;
        for (Blob blob : blobs) {
            left = Math.min(left, blob.getX());
        }
        return left == Integer.MAX_VALUE ? 0 : left;
    }

    public static TextWord of(List<Blob> blobs) {
        return new TextWord(new ArrayList<>(blobs), new ArrayList<>());
    }
}
