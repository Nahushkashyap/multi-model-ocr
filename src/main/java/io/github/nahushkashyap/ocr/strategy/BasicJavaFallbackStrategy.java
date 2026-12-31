package io.github.nahushkashyap.ocr.strategy;

import io.github.nahushkashyap.ocr.model.OcrImage;
import io.github.nahushkashyap.ocr.model.OcrJob;
import io.github.nahushkashyap.ocr.recognition.PageRecogniser;
import io.github.nahushkashyap.ocr.recognition.PrototypeLibrary;

// The built-in Java recogniser. Needs no external service, and follows the pipeline
// of the paper the project is based on.
public class BasicJavaFallbackStrategy implements OcrStrategy {

    private PageRecogniser recogniser;

    public BasicJavaFallbackStrategy() {
        this.recogniser = new PageRecogniser(new PrototypeLibrary());
    }

    @Override
    public PageRecognition recognizeText(OcrImage page, OcrJob job) {
        PageRecogniser.Reading reading = recogniser.read(page);
        if (reading.characterCount() == 0) {
            return PageRecognition.empty();
        }
        return new PageRecognition(reading.text(), reading.confidence());
    }

    @Override
    public String getStrategyName() {
        return "BasicJavaFallbackStrategy";
    }

    @Override
    public String getEngineName() {
        return "java-outline-features";
    }

    @Override
    public boolean requiresExternalService() {
        return false;
    }
}
