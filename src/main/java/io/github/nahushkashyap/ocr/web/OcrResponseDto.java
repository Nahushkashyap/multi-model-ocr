package io.github.nahushkashyap.ocr.web;

import io.github.nahushkashyap.ocr.model.OcrResult;

import java.util.List;

// The JSON sent back to the browser.
public record OcrResponseDto(
        String jobId,
        String text,
        String strategySelected,
        String reason,
        String engineUsed,
        boolean fallbackUsed,
        String fallbackReason,
        List<String> filters,
        double confidence,
        long elapsedMillis,
        int pageCount,
        String sourceFormat,
        String processedImage,
        String error) {

    public static OcrResponseDto from(
            OcrResult result, String reason, int pageCount, String sourceFormat, String processedImage) {
        return new OcrResponseDto(
                result.getJobId(),
                result.getRecognizedText(),
                result.getStrategyName(),
                reason,
                result.getEngineUsed(),
                result.isFallbackUsed(),
                result.getFallbackReason(),
                result.getAppliedFilters(),
                result.getConfidence(),
                result.getElapsedMillis(),
                pageCount,
                sourceFormat,
                processedImage,
                null);
    }

    public static OcrResponseDto failed(String message) {
        return new OcrResponseDto(
                null, "", null, null, null, false, null, List.of(), 0, 0, 0, null, null, message);
    }
}
