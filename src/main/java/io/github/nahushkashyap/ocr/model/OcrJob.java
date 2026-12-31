package io.github.nahushkashyap.ocr.model;

import java.util.ArrayList;
import java.util.List;

// One recognition request.
public class OcrJob {

    private String jobId;
    private OcrMode mode;
    private Language language;
    private String expectedText;
    private List<String> requestedFilters = new ArrayList<>();

    public OcrJob(String jobId, OcrMode mode, Language language, String expectedText) {
        this.jobId = jobId;
        this.mode = mode;
        this.language = language;
        this.expectedText = expectedText;
    }

    public String getJobId() {
        return jobId;
    }

    public OcrMode getMode() {
        return mode;
    }

    public Language getLanguage() {
        return language;
    }

    public String getExpectedText() {
        return expectedText;
    }

    public boolean hasExpectedText() {
        return expectedText != null && !expectedText.isBlank();
    }

    public List<String> getRequestedFilters() {
        return requestedFilters;
    }

    public void addFilter(String name) {
        if (name != null && !name.isBlank()) {
            requestedFilters.add(name.trim().toUpperCase());
        }
    }
}
