package io.github.nahushkashyap.ocr.io;

import io.github.nahushkashyap.ocr.model.Language;
import io.github.nahushkashyap.ocr.model.OcrJob;
import io.github.nahushkashyap.ocr.model.OcrMode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// Reads an .ip job file.
public class JobFileParser {

    public List<JobRequest> parse(Path inputFile) throws IOException {
        List<String> lines = Files.readAllLines(inputFile, StandardCharsets.UTF_8);
        Path base = inputFile.toAbsolutePath().getParent();

        List<JobRequest> requests = new ArrayList<>();
        Builder current = null;

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            String trimmed = line.trim();

            if (current != null && current.collectingGrid) {
                if (trimmed.equalsIgnoreCase("END")) {
                    current.collectingGrid = false;
                } else {
                    current.gridLines.add(line);
                }
                continue;
            }
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }

            String keyword = firstWord(trimmed).toUpperCase(Locale.ROOT);
            String value = remainder(trimmed);

            switch (keyword) {
                case "JOB" -> {
                    if (current != null) {
                        requests.add(current.build(base));
                    }
                    current = new Builder(value.isBlank() ? String.valueOf(requests.size() + 1) : value);
                }
                case "MODE" -> require(current, i).mode = OcrMode.parse(value);
                case "LANG", "LANGUAGE" -> require(current, i).language = Language.parse(value);
                case "FILE", "IMAGE", "PATH" -> require(current, i).file = value.trim();
                case "EXPECTED" -> require(current, i).expected = value;
                case "FILTERS" -> require(current, i).filters = value;
                case "GRID" -> require(current, i).collectingGrid = true;
                default -> { }
            }
        }
        if (current != null) {
            requests.add(current.build(base));
        }
        return requests;
    }

    private Builder require(Builder current, int lineNumber) {
        if (current == null) {
            throw new IllegalArgumentException(
                    "Line " + (lineNumber + 1) + " appears before any JOB line.");
        }
        return current;
    }

    private static String firstWord(String line) {
        int space = line.indexOf(' ');
        return space < 0 ? line : line.substring(0, space);
    }

    private static String remainder(String line) {
        int space = line.indexOf(' ');
        return space < 0 ? "" : line.substring(space + 1).trim();
    }

    private static final class Builder {

        private final String id;
        private OcrMode mode = OcrMode.FAST;
        private Language language = Language.EN;
        private String file;
        private String expected;
        private String filters;
        private boolean collectingGrid;
        private final List<String> gridLines = new ArrayList<>();

        private Builder(String id) {
            this.id = id;
        }

        private JobRequest build(Path base) {
            OcrJob job = new OcrJob(id, mode, language, expected);
            if (filters != null) {
                for (String name : filters.split("[,;\\s]+")) {
                    job.addFilter(name);
                }
            }

            Path resolved = null;
            if (file != null && !file.isBlank()) {
                Path named = Path.of(file);
                resolved = named.isAbsolute() ? named : base.resolve(named);
            }
            return new JobRequest(job, resolved, gridLines.isEmpty() ? null : gridLines);
        }
    }
}
