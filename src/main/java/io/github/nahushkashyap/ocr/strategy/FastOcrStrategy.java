package io.github.nahushkashyap.ocr.strategy;

import io.github.nahushkashyap.ocr.adapter.PythonOcrServiceAdapter;
import io.github.nahushkashyap.ocr.adapter.PythonServiceClient;
import io.github.nahushkashyap.ocr.model.OcrJob;

import java.util.LinkedHashMap;
import java.util.Map;

// Tesseract. Fast, English only.
public class FastOcrStrategy extends PythonOcrServiceAdapter {

    public FastOcrStrategy(PythonServiceClient client) {
        super(client);
    }

    @Override
    protected String engineId() {
        return "tesseract";
    }

    @Override
    protected Map<String, Object> engineOptions(OcrJob job) {
        Map<String, Object> options = new LinkedHashMap<>();
        options.put("language", job.getLanguage().getTesseractCode());
        options.put("mode", "fast");
        return options;
    }

    @Override
    protected int timeoutSeconds() {
        return 20;
    }

    @Override
    public String getStrategyName() {
        return "FastOcrStrategy";
    }
}
