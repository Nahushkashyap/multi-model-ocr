package io.github.nahushkashyap.ocr.input;

import io.github.nahushkashyap.ocr.model.OcrImage;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

// A document whose pages are already in memory.
public class InMemoryDocument implements LoadedDocument {

    private String formatName;
    private List<OcrImage> pages = new ArrayList<>();

    public InMemoryDocument(String formatName, OcrImage page) {
        this.formatName = formatName;
        this.pages.add(page);
    }

    @Override
    public String getFormatName() {
        return formatName;
    }

    @Override
    public int getPageCount() {
        return pages.size();
    }

    @Override
    public Iterator<OcrImage> iterator() {
        return pages.iterator();
    }

    @Override
    public void close() {
    }
}
