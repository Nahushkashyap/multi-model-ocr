package io.github.nahushkashyap.ocr.strategy;

// Thrown when an OCR engine fails or cannot be reached.
public class OcrServiceException extends Exception {

    public OcrServiceException(String message) {
        super(message);
    }

    public OcrServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
