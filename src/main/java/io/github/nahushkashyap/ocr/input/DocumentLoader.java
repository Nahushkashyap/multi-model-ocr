package io.github.nahushkashyap.ocr.input;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;

// Loads an input file into pages. One implementation per format.
public interface DocumentLoader {

    boolean supports(String fileName);

    LoadedDocument load(Path path) throws IOException;

    String getFormatName();

    Set<String> getSupportedExtensions();

    static String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase();
    }
}
