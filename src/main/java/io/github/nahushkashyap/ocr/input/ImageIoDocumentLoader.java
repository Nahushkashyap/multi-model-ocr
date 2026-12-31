package io.github.nahushkashyap.ocr.input;

import io.github.nahushkashyap.ocr.model.OcrImage;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;

// Loads PNG, JPEG, TIFF, BMP and GIF. The list comes from ImageIO itself, so it
// matches whatever the local JVM can actually decode.
public class ImageIoDocumentLoader implements DocumentLoader {

    private Set<String> extensions = new LinkedHashSet<>();

    public ImageIoDocumentLoader() {
        for (String suffix : ImageIO.getReaderFileSuffixes()) {
            if (suffix != null && !suffix.isBlank()) {
                extensions.add(suffix.toLowerCase());
            }
        }
    }

    @Override
    public boolean supports(String fileName) {
        return extensions.contains(DocumentLoader.extensionOf(fileName));
    }

    @Override
    public LoadedDocument load(Path path) throws IOException {
        BufferedImage decoded = ImageIO.read(path.toFile());
        if (decoded == null) {
            throw new IOException("No image decoder accepted the file: " + path.getFileName());
        }
        String format = DocumentLoader.extensionOf(path.getFileName().toString()).toUpperCase();
        return new InMemoryDocument(format, new OcrImage(decoded));
    }

    @Override
    public String getFormatName() {
        return "IMAGE";
    }

    @Override
    public Set<String> getSupportedExtensions() {
        return extensions;
    }
}
