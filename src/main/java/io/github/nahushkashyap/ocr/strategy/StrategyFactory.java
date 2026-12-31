package io.github.nahushkashyap.ocr.strategy;

import io.github.nahushkashyap.ocr.adapter.PythonServiceClient;
import io.github.nahushkashyap.ocr.model.Language;
import io.github.nahushkashyap.ocr.model.OcrJob;
import io.github.nahushkashyap.ocr.model.OcrMode;

// Factory: chooses a strategy from the job's mode and language.
public class StrategyFactory {

    private FastOcrStrategy fast;
    private MultilingualOcrStrategy multilingual;
    private AccurateOcrStrategy accurate;
    private BasicJavaFallbackStrategy offline = new BasicJavaFallbackStrategy();

    public StrategyFactory(PythonServiceClient client) {
        this.fast = new FastOcrStrategy(client);
        this.multilingual = new MultilingualOcrStrategy(client);
        this.accurate = new AccurateOcrStrategy(client);
    }

    // Anything that needs Python is wrapped in the proxy, so a job still finishes
    // when the service is down.
    public OcrStrategy createStrategy(OcrJob job) {
        OcrStrategy chosen = selectEngine(job);
        return chosen.requiresExternalService() ? new FallbackOcrStrategy(chosen, offline) : chosen;
    }

    public OcrStrategy selectEngine(OcrJob job) {
        if (job.getMode() == OcrMode.OFFLINE) {
            return offline;
        }
        if (job.getLanguage() != Language.EN) {
            return multilingual;
        }
        return switch (job.getMode()) {
            case ACCURATE -> accurate;
            case MULTILINGUAL -> multilingual;
            default -> fast;
        };
    }

    // The same decision in words, so the .op file and the web page can show it.
    public String explainChoice(OcrJob job) {
        if (job.getMode() == OcrMode.OFFLINE) {
            return "OFFLINE mode requested: using the built-in Java recogniser, no service needed.";
        }
        if (job.getLanguage() != Language.EN) {
            return "Language " + job.getLanguage()
                    + " needs multilingual recognition, which outranks the requested mode.";
        }
        return switch (job.getMode()) {
            case ACCURATE -> "ACCURATE mode requested: using the deep-learning engine for a difficult scan.";
            case MULTILINGUAL -> "MULTILINGUAL mode requested explicitly.";
            default -> "FAST mode on English text: using the lightweight Tesseract engine.";
        };
    }
}
