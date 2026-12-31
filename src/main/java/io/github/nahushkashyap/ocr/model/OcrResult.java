package io.github.nahushkashyap.ocr.model;

import java.util.ArrayList;
import java.util.List;

// The result of one job. Built with the Builder pattern, since it has ten fields.
public class OcrResult {

    private String jobId;
    private String recognizedText;
    private String strategyName;
    private String engineUsed;
    private boolean fallbackUsed;
    private String fallbackReason;
    private List<String> appliedFilters;
    private double confidence;
    private long elapsedMillis;
    private Double characterErrorRate;

    private OcrResult(Builder builder) {
        this.jobId = builder.jobId;
        this.recognizedText = builder.recognizedText;
        this.strategyName = builder.strategyName;
        this.engineUsed = builder.engineUsed;
        this.appliedFilters = builder.appliedFilters;
        this.confidence = builder.confidence;
        this.elapsedMillis = builder.elapsedMillis;
    }

    public static Builder builder() {
        return new Builder();
    }

    public String getJobId() {
        return jobId;
    }

    public String getRecognizedText() {
        return recognizedText;
    }

    public String getStrategyName() {
        return strategyName;
    }

    public String getEngineUsed() {
        return engineUsed;
    }

    public boolean isFallbackUsed() {
        return fallbackUsed;
    }

    public String getFallbackReason() {
        return fallbackReason;
    }

    public List<String> getAppliedFilters() {
        return appliedFilters;
    }

    public double getConfidence() {
        return confidence;
    }

    public long getElapsedMillis() {
        return elapsedMillis;
    }

    public Double getCharacterErrorRate() {
        return characterErrorRate;
    }

    public void setFallback(String reason) {
        this.fallbackUsed = true;
        this.fallbackReason = reason;
    }

    public void setCharacterErrorRate(Double value) {
        this.characterErrorRate = value;
    }

    public static class Builder {

        private String jobId = "JOB-1";
        private String recognizedText = "";
        private String strategyName = "unknown";
        private String engineUsed = "unknown";
        private List<String> appliedFilters = new ArrayList<>();
        private double confidence;
        private long elapsedMillis;

        public Builder jobId(String value) {
            this.jobId = value;
            return this;
        }

        public Builder recognizedText(String value) {
            this.recognizedText = value == null ? "" : value;
            return this;
        }

        public Builder strategyName(String value) {
            this.strategyName = value;
            return this;
        }

        public Builder engineUsed(String value) {
            this.engineUsed = value;
            return this;
        }

        public Builder appliedFilters(List<String> value) {
            this.appliedFilters = value;
            return this;
        }

        public Builder confidence(double value) {
            this.confidence = value;
            return this;
        }

        public Builder elapsedMillis(long value) {
            this.elapsedMillis = value;
            return this;
        }

        public OcrResult build() {
            return new OcrResult(this);
        }
    }
}
