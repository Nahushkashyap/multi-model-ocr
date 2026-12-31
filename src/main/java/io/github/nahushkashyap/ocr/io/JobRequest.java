package io.github.nahushkashyap.ocr.io;

import io.github.nahushkashyap.ocr.model.OcrJob;

import java.nio.file.Path;
import java.util.List;

// One job as read from an .ip file.
public record JobRequest(OcrJob job, Path file, List<String> gridLines) {

    public boolean isInlineGrid() {
        return gridLines != null;
    }

    public String describeSource() {
        return isInlineGrid() ? "inline grid" : String.valueOf(file);
    }
}
