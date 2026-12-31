package io.github.nahushkashyap.ocr.io;

import io.github.nahushkashyap.ocr.model.OcrJob;
import io.github.nahushkashyap.ocr.model.OcrResult;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

// Writes the .op results file.
public class ResultWriter {

    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String RULE = "=".repeat(74);

    public void write(Path outputFile, Path inputFile, List<Entry> entries) throws IOException {
        try (PrintWriter out = new PrintWriter(
                Files.newBufferedWriter(outputFile, StandardCharsets.UTF_8))) {

            out.println(RULE);
            out.println("MULTI-MODEL OCR SYSTEM - BATCH RESULTS");
            out.println(RULE);
            out.println("Input file : " + inputFile.getFileName());
            out.println("Run at     : " + LocalDateTime.now().format(TIMESTAMP));
            out.println("Jobs       : " + entries.size());
            out.println(RULE);
            out.println();

            for (Entry entry : entries) {
                writeEntry(out, entry);
            }

            writeSummary(out, entries);
        }
    }

    private void writeEntry(PrintWriter out, Entry entry) {
        OcrJob job = entry.job();
        OcrResult result = entry.result();

        out.println("JOB " + job.getJobId());
        out.println("  Source            : " + entry.sourceDescription());
        out.println("  Requested mode    : " + job.getMode());
        out.println("  Language          : " + job.getLanguage());
        out.println("  Strategy selected : " + result.getStrategyName());
        out.println("  Selection reason  : " + entry.selectionReason());
        out.println("  Engine used       : " + result.getEngineUsed());
        out.println("  Fallback used     : " + (result.isFallbackUsed() ? "YES" : "no"));
        if (result.isFallbackUsed()) {
            out.println("  Fallback reason   : " + result.getFallbackReason());
        }
        List<String> filters = result.getAppliedFilters();
        out.println("  Filters applied   : "
                + (filters.isEmpty() ? "(none)" : String.join(" -> ", filters)));
        out.printf("  Confidence        : %.3f%n", result.getConfidence());
        out.println("  Elapsed           : " + result.getElapsedMillis() + " ms");

        if (job.hasExpectedText()) {
            out.println("  Expected text     : " + TextScoring.normalise(job.getExpectedText()));
            Double cer = result.getCharacterErrorRate();
            int edits = TextScoring.normalisedEditDistance(job.getExpectedText(), result.getRecognizedText());
            out.printf("  Character errors  : %d  (CER %.1f%%)%n", edits, cer == null ? 0.0 : cer * 100);
        }

        out.println("  --- recognised text ---");
        String text = result.getRecognizedText();
        if (text.isBlank()) {
            out.println("  (no text recognised)");
        } else {
            for (String line : text.split("\\R")) {
                out.println("  " + line);
            }
        }
        out.println("  -----------------------");
        out.println();
    }

    private void writeSummary(PrintWriter out, List<Entry> entries) {
        int scored = 0;
        int fallbacks = 0;
        for (Entry entry : entries) {
            if (entry.job().hasExpectedText()) {
                scored++;
            }
            if (entry.result().isFallbackUsed()) {
                fallbacks++;
            }
        }

        out.println(RULE);
        out.println("SUMMARY");
        out.println("  Jobs run          : " + entries.size());
        out.println("  Fallbacks used    : " + fallbacks);

        if (scored > 0) {
            int totalEdits = 0;
            int totalExpected = 0;
            for (Entry entry : entries) {
                if (!entry.job().hasExpectedText()) {
                    continue;
                }
                totalEdits += TextScoring.normalisedEditDistance(
                        entry.job().getExpectedText(), entry.result().getRecognizedText());
                totalExpected += TextScoring.normalise(entry.job().getExpectedText()).length();
            }
            out.println("  Scored jobs       : " + scored);
            out.printf("  Overall CER       : %.1f%%  (%d edits over %d characters)%n",
                    100.0 * totalEdits / totalExpected, totalEdits, totalExpected);
        }
        out.println(RULE);
    }

    public record Entry(OcrJob job, OcrResult result, String sourceDescription, String selectionReason) {
    }
}
