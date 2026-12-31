package io.github.nahushkashyap.ocr.input;

import io.github.nahushkashyap.ocr.model.OcrImage;

// Iterator: a document hands out its pages one at a time, so a PDF never has to be
// rendered all at once.
public interface LoadedDocument extends Iterable<OcrImage>, AutoCloseable {

    String getFormatName();

    int getPageCount();

    @Override
    void close();
}
