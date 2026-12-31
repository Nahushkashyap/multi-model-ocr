package io.github.nahushkashyap.ocr.preprocess;

import io.github.nahushkashyap.ocr.model.OcrJob;

import java.util.List;

// Builds the filter chain for a job: grayscale, then threshold, unless the job says otherwise.
public class PreprocessingChainBuilder {

    public static ImageFilter buildFor(OcrJob job) {
        List<String> requested = job.getRequestedFilters();
        if (requested.contains("NONE")) {
            return null;
        }

        boolean grayscale = requested.isEmpty() || requested.contains(GrayscaleFilter.NAME)
                || requested.contains(ThresholdFilter.NAME);
        boolean threshold = requested.isEmpty() || requested.contains(ThresholdFilter.NAME);

        if (grayscale && threshold) {
            ImageFilter head = new GrayscaleFilter();
            head.linkWith(new ThresholdFilter());
            return head;
        }
        if (grayscale) {
            return new GrayscaleFilter();
        }
        return threshold ? new ThresholdFilter() : null;
    }
}
