package io.github.nahushkashyap.ocr.strategy;

import io.github.nahushkashyap.ocr.model.OcrImage;
import io.github.nahushkashyap.ocr.model.OcrJob;

// Strategy: one way of recognising a page.
public interface OcrStrategy {

    PageRecognition recognizeText(OcrImage page, OcrJob job) throws OcrServiceException;

    String getStrategyName();

    String getEngineName();

    default boolean requiresExternalService() {
        return true;
    }
}
