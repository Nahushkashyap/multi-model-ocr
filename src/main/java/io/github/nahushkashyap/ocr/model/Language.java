package io.github.nahushkashyap.ocr.model;

import java.util.List;

// Supported languages and the code each engine expects.
public enum Language {

    EN("eng", List.of("en")),

    HI("hin", List.of("hi")),

    HI_EN("hin+eng", List.of("hi", "en"));

    private final String tesseractCode;
    private final List<String> easyOcrCodes;

    Language(String tesseractCode, List<String> easyOcrCodes) {
        this.tesseractCode = tesseractCode;
        this.easyOcrCodes = easyOcrCodes;
    }

    public String getTesseractCode() {
        return tesseractCode;
    }

    public List<String> getEasyOcrCodes() {
        return easyOcrCodes;
    }

    public static Language parse(String token) {
        if (token == null) {
            return EN;
        }
        String normalised = token.trim().toUpperCase().replace('+', '_').replace('-', '_');
        try {
            return valueOf(normalised);
        } catch (IllegalArgumentException ex) {
            return EN;
        }
    }
}
