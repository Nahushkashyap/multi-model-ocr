package io.github.nahushkashyap.ocr.web;

import io.github.nahushkashyap.ocr.adapter.PythonServiceClient;
import io.github.nahushkashyap.ocr.input.LoadedDocument;
import io.github.nahushkashyap.ocr.model.Language;
import io.github.nahushkashyap.ocr.model.OcrImage;
import io.github.nahushkashyap.ocr.model.OcrJob;
import io.github.nahushkashyap.ocr.model.OcrMode;
import io.github.nahushkashyap.ocr.model.OcrResult;
import io.github.nahushkashyap.ocr.pipeline.OcrManager;
import io.github.nahushkashyap.ocr.preprocess.ImageFilter;
import io.github.nahushkashyap.ocr.preprocess.PreprocessingChainBuilder;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

// REST endpoints used by the browser demo.
@RestController
@RequestMapping("/api")
public class OcrController {

    private OcrManager manager;

    public OcrController(OcrManager manager) {
        this.manager = manager;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        PythonServiceClient client = manager.getPythonClient();
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("pythonServiceUrl", PythonServiceClient.BASE_URL);
        status.put("pythonServiceUp", client.isAvailable());
        status.put("supportedFormats", manager.getLoaderRegistry().describeSupportedFormats());
        status.put("modes", OcrMode.values());
        status.put("languages", Language.values());
        return status;
    }

    @PostMapping(value = "/ocr", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public OcrResponseDto recognise(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "mode", defaultValue = "FAST") String mode,
            @RequestParam(value = "language", defaultValue = "EN") String language) {

        if (file.isEmpty()) {
            return OcrResponseDto.failed("No file was uploaded.");
        }

        String name = file.getOriginalFilename();
        OcrJob job = new OcrJob(
                "web-" + System.currentTimeMillis(), OcrMode.parse(mode), Language.parse(language), null);

        Path temporary = null;
        try {
            temporary = Files.createTempFile("ocr-upload-", suffixOf(name));
            file.transferTo(temporary);

            // The preview runs first: the pipeline consumes the page iterator.
            String preview = renderPreview(job, temporary);

            try (LoadedDocument document = manager.getLoaderRegistry().load(temporary)) {
                int pageCount = document.getPageCount();
                String format = document.getFormatName();
                OcrResult result = manager.process(job, document);
                return OcrResponseDto.from(
                        result,
                        manager.getStrategyFactory().explainChoice(job),
                        pageCount,
                        format,
                        preview);
            }
        } catch (IOException ex) {
            return OcrResponseDto.failed(ex.getMessage());
        } finally {
            deleteQuietly(temporary);
        }
    }

    // The first page after the filter chain, as a data URL the page can show.
    private String renderPreview(OcrJob job, Path path) throws IOException {
        try (LoadedDocument document = manager.getLoaderRegistry().load(path)) {
            Iterator<OcrImage> pages = document.iterator();
            if (!pages.hasNext()) {
                return null;
            }
            ImageFilter chain = PreprocessingChainBuilder.buildFor(job);
            OcrImage page = pages.next();
            OcrImage processed = chain == null ? page : chain.apply(page);

            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            ImageIO.write(processed.getImage(), "png", buffer);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(buffer.toByteArray());
        }
    }

    private String suffixOf(String fileName) {
        int dot = fileName == null ? -1 : fileName.lastIndexOf('.');
        return dot < 0 ? ".bin" : fileName.substring(dot);
    }

    private void deleteQuietly(Path path) {
        try {
            if (path != null) {
                Files.deleteIfExists(path);
            }
        } catch (IOException ex) {
            // A leftover temporary file is not worth failing the request over.
        }
    }
}
