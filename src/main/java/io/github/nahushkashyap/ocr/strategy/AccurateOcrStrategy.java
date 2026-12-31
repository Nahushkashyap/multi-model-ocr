package io.github.nahushkashyap.ocr.strategy;

import io.github.nahushkashyap.ocr.adapter.PythonOcrServiceAdapter;
import io.github.nahushkashyap.ocr.adapter.PythonServiceClient;
import io.github.nahushkashyap.ocr.model.OcrJob;

import java.util.LinkedHashMap;
import java.util.Map;

// docTR. Slower, but copes with degraded scans.
public class AccurateOcrStrategy extends PythonOcrServiceAdapter {

    public AccurateOcrStrategy(PythonServiceClient client) {
        super(client);
    }

    @Override
    protected String engineId() {
        return "doctr";
    }

    @Override
    protected Map<String, Object> engineOptions(OcrJob job) {
        Map<String, Object> options = new LinkedHashMap<>();
        options.put("language", job.getLanguage().name());
        return options;
    }

    @Override
    protected int timeoutSeconds() {
        return 180;
    }

    @Override
    public String getStrategyName() {
        return "AccurateOcrStrategy";
    }
}
