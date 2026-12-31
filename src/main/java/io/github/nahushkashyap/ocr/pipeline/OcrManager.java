package io.github.nahushkashyap.ocr.pipeline;

import io.github.nahushkashyap.ocr.adapter.PythonServiceClient;
import io.github.nahushkashyap.ocr.input.DocumentLoaderRegistry;
import io.github.nahushkashyap.ocr.model.OcrJob;
import io.github.nahushkashyap.ocr.preprocess.ImageFilter;
import io.github.nahushkashyap.ocr.preprocess.PreprocessingChainBuilder;
import io.github.nahushkashyap.ocr.strategy.OcrStrategy;
import io.github.nahushkashyap.ocr.strategy.StrategyFactory;
import org.springframework.stereotype.Service;

// Fills in the two steps the pipeline leaves to a subclass.
@Service
public class OcrManager extends AbstractOcrPipeline {

    private PythonServiceClient pythonClient = new PythonServiceClient();
    private StrategyFactory strategyFactory = new StrategyFactory(pythonClient);
    private DocumentLoaderRegistry loaderRegistry = new DocumentLoaderRegistry();

    public DocumentLoaderRegistry getLoaderRegistry() {
        return loaderRegistry;
    }

    public StrategyFactory getStrategyFactory() {
        return strategyFactory;
    }

    public PythonServiceClient getPythonClient() {
        return pythonClient;
    }

    @Override
    protected ImageFilter buildFilterChain(OcrJob job) {
        return PreprocessingChainBuilder.buildFor(job);
    }

    @Override
    protected OcrStrategy selectStrategy(OcrJob job) {
        return strategyFactory.createStrategy(job);
    }
}
