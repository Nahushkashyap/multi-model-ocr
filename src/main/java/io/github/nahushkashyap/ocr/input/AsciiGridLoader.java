package io.github.nahushkashyap.ocr.input;

import io.github.nahushkashyap.ocr.model.OcrImage;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

// Loads the inline '#' grids used by the .ip1 sample file, so the samples need no
// image files alongside them.
public class AsciiGridLoader implements DocumentLoader {

    private static final String INK_CHARACTERS = "#*@XO1";

    private static final Set<String> EXTENSIONS = Set.of("grid", "txt");

    @Override
    public boolean supports(String fileName) {
        return EXTENSIONS.contains(DocumentLoader.extensionOf(fileName));
    }

    @Override
    public LoadedDocument load(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        return new InMemoryDocument(getFormatName(), new OcrImage(toImage(lines)));
    }

    public static BufferedImage toImage(List<String> lines) throws IOException {
        List<String> rows = new ArrayList<>();
        int width = 0;
        for (String line : lines) {
            if (!line.isBlank()) {
                rows.add(line);
                width = Math.max(width, line.length());
            }
        }
        if (rows.isEmpty()) {
            throw new IOException("The character grid is empty.");
        }

        BufferedImage image = new BufferedImage(width, rows.size(), BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < rows.size(); y++) {
            String row = rows.get(y);
            for (int x = 0; x < width; x++) {
                boolean ink = x < row.length() && INK_CHARACTERS.indexOf(row.charAt(x)) >= 0;
                image.setRGB(x, y, ink ? 0x000000 : 0xFFFFFF);
            }
        }
        return image;
    }

    @Override
    public String getFormatName() {
        return "GRID";
    }

    @Override
    public Set<String> getSupportedExtensions() {
        return EXTENSIONS;
    }
}
