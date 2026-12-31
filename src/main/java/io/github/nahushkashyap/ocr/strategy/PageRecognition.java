package io.github.nahushkashyap.ocr.strategy;

// The text and confidence for one page.
public record PageRecognition(String text, double confidence) {

    public static PageRecognition empty() {
        return new PageRecognition("", 0.0);
    }
}
