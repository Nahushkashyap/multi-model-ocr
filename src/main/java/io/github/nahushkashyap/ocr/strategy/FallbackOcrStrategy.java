package io.github.nahushkashyap.ocr.strategy;

import io.github.nahushkashyap.ocr.model.OcrImage;
import io.github.nahushkashyap.ocr.model.OcrJob;

// Proxy: tries the real engine, uses the Java recogniser if it is unreachable.
public class FallbackOcrStrategy implements OcrStrategy {

    private OcrStrategy primary;
    private OcrStrategy backup;

    private boolean fallbackUsed;
    private String fallbackReason;

    public FallbackOcrStrategy(OcrStrategy primary, OcrStrategy backup) {
        this.primary = primary;
        this.backup = backup;
    }

    @Override
    public PageRecognition recognizeText(OcrImage page, OcrJob job) throws OcrServiceException {
        try {
            return primary.recognizeText(page, job);
        } catch (OcrServiceException ex) {
            fallbackUsed = true;
            fallbackReason = ex.getMessage();
            return backup.recognizeText(page, job);
        }
    }

    public boolean wasFallbackUsed() {
        return fallbackUsed;
    }

    public String getFallbackReason() {
        return fallbackReason;
    }

    @Override
    public String getStrategyName() {
        return fallbackUsed
                ? backup.getStrategyName() + " (via FallbackOcrStrategy)"
                : primary.getStrategyName();
    }

    @Override
    public String getEngineName() {
        return fallbackUsed ? backup.getEngineName() : primary.getEngineName();
    }

    @Override
    public boolean requiresExternalService() {
        return false;
    }
}
