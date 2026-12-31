package io.github.nahushkashyap.ocr.pipeline;

import io.github.nahushkashyap.ocr.input.LoadedDocument;
import io.github.nahushkashyap.ocr.model.OcrImage;
import io.github.nahushkashyap.ocr.model.OcrJob;
import io.github.nahushkashyap.ocr.model.OcrResult;
import io.github.nahushkashyap.ocr.preprocess.ImageFilter;
import io.github.nahushkashyap.ocr.strategy.FallbackOcrStrategy;
import io.github.nahushkashyap.ocr.strategy.OcrServiceException;
import io.github.nahushkashyap.ocr.strategy.OcrStrategy;
import io.github.nahushkashyap.ocr.strategy.PageRecognition;

import java.util.ArrayList;
import java.util.List;

// Template Method: process() fixes the order of the steps, and the subclass only
// supplies the filter chain and the strategy.
public abstract class AbstractOcrPipeline {

    public final OcrResult process(OcrJob job, LoadedDocument document) {
        long startedAt = System.currentTimeMillis();

        ImageFilter chain = buildFilterChain(job);
        OcrStrategy strategy = selectStrategy(job);

        StringBuilder text = new StringBuilder();
        List<String> appliedFilters = new ArrayList<>();
        double confidenceTotal = 0;
        int pagesRead = 0;
        String failure = null;

        for (OcrImage rawPage : document) {
            OcrImage page = chain == null ? rawPage : chain.apply(rawPage);
            if (appliedFilters.isEmpty()) {
                appliedFilters = page.getAppliedFilters();
            }
            try {
                PageRecognition recognition = strategy.recognizeText(page, job);
                if (pagesRead > 0) {
                    text.append(System.lineSeparator());
                }
                text.append(recognition.text());
                confidenceTotal += recognition.confidence();
                pagesRead++;
            } catch (OcrServiceException ex) {
                failure = ex.getMessage();
                break;
            }
        }

        OcrResult result = OcrResult.builder()
                .jobId(job.getJobId())
                .recognizedText(text.toString())
                .strategyName(strategy.getStrategyName())
                .engineUsed(strategy.getEngineName())
                .appliedFilters(appliedFilters)
                .confidence(pagesRead == 0 ? 0.0 : confidenceTotal / pagesRead)
                .elapsedMillis(System.currentTimeMillis() - startedAt)
                .build();

        if (strategy instanceof FallbackOcrStrategy proxy && proxy.wasFallbackUsed()) {
            result.setFallback(proxy.getFallbackReason());
        }
        if (failure != null) {
            result.setFallback("Recognition failed: " + failure);
        }
        return result;
    }

    protected abstract ImageFilter buildFilterChain(OcrJob job);

    protected abstract OcrStrategy selectStrategy(OcrJob job);
}
