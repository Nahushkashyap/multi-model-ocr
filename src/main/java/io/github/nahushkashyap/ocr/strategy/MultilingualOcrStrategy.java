package io.github.nahushkashyap.ocr.strategy;

import io.github.nahushkashyap.ocr.adapter.PythonOcrServiceAdapter;
import io.github.nahushkashyap.ocr.adapter.PythonServiceClient;
import io.github.nahushkashyap.ocr.model.OcrJob;

import java.util.LinkedHashMap;
import java.util.Map;

// EasyOCR. Reads Hindi and English together.
public class MultilingualOcrStrategy extends PythonOcrServiceAdapter {

    public MultilingualOcrStrategy(PythonServiceClient client) {
        super(client);
    }

    @Override
    protected String engineId() {
        return "easyocr";
    }

    @Override
    protected Map<String, Object> engineOptions(OcrJob job) {
        Map<String, Object> options = new LinkedHashMap<>();
        options.put("languages", job.getLanguage().getEasyOcrCodes());
        return options;
    }

    @Override
    protected int timeoutSeconds() {
        return 90;
    }

    @Override
    public String getStrategyName() {
        return "MultilingualOcrStrategy";
    }
}
