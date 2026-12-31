package io.github.nahushkashyap.ocr.batch;

import io.github.nahushkashyap.ocr.input.AsciiGridLoader;
import io.github.nahushkashyap.ocr.input.InMemoryDocument;
import io.github.nahushkashyap.ocr.input.LoadedDocument;
import io.github.nahushkashyap.ocr.io.JobFileParser;
import io.github.nahushkashyap.ocr.io.JobRequest;
import io.github.nahushkashyap.ocr.io.ResultWriter;
import io.github.nahushkashyap.ocr.io.TextScoring;
import io.github.nahushkashyap.ocr.model.OcrImage;
import io.github.nahushkashyap.ocr.model.OcrJob;
import io.github.nahushkashyap.ocr.model.OcrResult;
import io.github.nahushkashyap.ocr.pipeline.OcrManager;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

// Runs every job in an .ip file and writes the matching .op file.
@Component
public class BatchRunner implements ApplicationRunner, ExitCodeGenerator {

    private OcrManager manager;
    private JobFileParser parser = new JobFileParser();
    private ResultWriter writer = new ResultWriter();

    private int failures;

    public BatchRunner(OcrManager manager) {
        this.manager = manager;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (String file : args.getNonOptionArgs()) {
            runFile(Path.of(file));
        }
    }

    @Override
    public int getExitCode() {
        return failures == 0 ? 0 : 1;
    }

    private void runFile(Path inputFile) {
        Path outputFile = deriveOutputPath(inputFile);
        System.out.println("Reading  " + inputFile);

        List<ResultWriter.Entry> entries = new ArrayList<>();
        try {
            for (JobRequest request : parser.parse(inputFile)) {
                entries.add(runJob(request));
            }
            writer.write(outputFile, inputFile, entries);
        } catch (IOException ex) {
            System.err.println("Could not process " + inputFile + ": " + ex.getMessage());
            failures++;
            return;
        }
        System.out.println("Wrote    " + outputFile + "  (" + entries.size() + " jobs)");
    }

    private ResultWriter.Entry runJob(JobRequest request) throws IOException {
        OcrJob job = request.job();
        String reason = manager.getStrategyFactory().explainChoice(job);

        LoadedDocument document = request.isInlineGrid()
                ? new InMemoryDocument("GRID", new OcrImage(AsciiGridLoader.toImage(request.gridLines())))
                : manager.getLoaderRegistry().load(request.file());

        try (document) {
            String source = request.describeSource() + " (" + document.getFormatName()
                    + ", " + document.getPageCount() + " page"
                    + (document.getPageCount() == 1 ? "" : "s") + ")";

            OcrResult result = manager.process(job, document);
            result.setCharacterErrorRate(
                    TextScoring.characterErrorRate(job.getExpectedText(), result.getRecognizedText()));

            System.out.printf("  job %-4s %-28s %s%n",
                    job.getJobId(), result.getStrategyName(),
                    result.isFallbackUsed() ? "[fallback]" : "");
            return new ResultWriter.Entry(job, result, source, reason);
        }
    }

    // offline.ip1 -> offline.op1
    static Path deriveOutputPath(Path inputFile) {
        String name = inputFile.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String output = dot >= 0 && name.substring(dot).startsWith(".ip")
                ? name.substring(0, dot) + ".op" + name.substring(dot + 3)
                : name + ".op";
        return inputFile.toAbsolutePath().normalize().getParent().resolve(output);
    }
}
