package io.github.nahushkashyap.ocr.model;

// The recognition modes a job can ask for.
public enum OcrMode {

    FAST,

    MULTILINGUAL,

    ACCURATE,

    OFFLINE;

    public static OcrMode parse(String token) {
        if (token == null) {
            return FAST;
        }
        try {
            return valueOf(token.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return FAST;
        }
    }
}
