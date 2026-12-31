package io.github.nahushkashyap.ocr.adapter;

import io.github.nahushkashyap.ocr.model.OcrImage;
import io.github.nahushkashyap.ocr.model.OcrJob;
import io.github.nahushkashyap.ocr.strategy.OcrServiceException;
import io.github.nahushkashyap.ocr.strategy.OcrStrategy;
import io.github.nahushkashyap.ocr.strategy.PageRecognition;

import java.util.Map;

// Adapter: makes the Python HTTP service usable as an OcrStrategy.
public abstract class PythonOcrServiceAdapter implements OcrStrategy {

    private PythonServiceClient client;

    protected PythonOcrServiceAdapter(PythonServiceClient client) {
        this.client = client;
    }

    protected abstract String engineId();

    protected abstract Map<String, Object> engineOptions(OcrJob job);

    protected abstract int timeoutSeconds();

    @Override
    public final PageRecognition recognizeText(OcrImage page, OcrJob job) throws OcrServiceException {
        PythonServiceClient.ServiceReply reply =
                client.recognise(engineId(), page.getImage(), engineOptions(job), timeoutSeconds());
        return new PageRecognition(reply.text(), reply.confidence());
    }

    @Override
    public String getEngineName() {
        return engineId();
    }

    @Override
    public boolean requiresExternalService() {
        return true;
    }
}
