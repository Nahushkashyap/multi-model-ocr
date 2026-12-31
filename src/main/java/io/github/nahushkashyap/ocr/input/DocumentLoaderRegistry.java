package io.github.nahushkashyap.ocr.input;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

// Factory: picks the loader for a given file extension.
public class DocumentLoaderRegistry {

    private List<DocumentLoader> loaders = new ArrayList<>();

    public DocumentLoaderRegistry() {
        loaders.add(new AsciiGridLoader());
        loaders.add(new PdfDocumentLoader());
        loaders.add(new ImageIoDocumentLoader());
    }

    public LoadedDocument load(Path path) throws IOException {
        String fileName = path.getFileName().toString();
        for (DocumentLoader loader : loaders) {
            if (loader.supports(fileName)) {
                return loader.load(path);
            }
        }
        throw new IOException("Unsupported input format: " + fileName
                + ". Supported formats are " + describeSupportedFormats() + ".");
    }

    public String describeSupportedFormats() {
        TreeSet<String> extensions = new TreeSet<>();
        for (DocumentLoader loader : loaders) {
            extensions.addAll(loader.getSupportedExtensions());
        }
        List<String> names = new ArrayList<>();
        for (String extension : extensions) {
            names.add("." + extension);
        }
        return String.join(", ", names);
    }
}
