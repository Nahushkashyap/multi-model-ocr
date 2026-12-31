package io.github.nahushkashyap.ocr.adapter;

import io.github.nahushkashyap.ocr.strategy.OcrServiceException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

// HTTP client for the Python OCR service.
public class PythonServiceClient {

    // Docker compose sets OCR_PYTHON_URL so the two containers can find each other.
    public static final String BASE_URL =
            System.getenv().getOrDefault("OCR_PYTHON_URL", "http://localhost:8000");

    private static final ObjectMapper JSON = new ObjectMapper();

    private HttpClient httpClient = HttpClient.newBuilder()
            // uvicorn rejects the HTTP/2 upgrade the JDK client offers by default.
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    public ServiceReply recognise(
            String engineId, BufferedImage page, Map<String, Object> options, int requestSeconds)
            throws OcrServiceException {

        Map<String, Object> payload = new LinkedHashMap<>(options);
        payload.put("image_base64", encodeAsPng(page));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/ocr/" + engineId))
                .timeout(Duration.ofSeconds(requestSeconds))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        JSON.writeValueAsString(payload), StandardCharsets.UTF_8))
                .build();

        String body;
        try {
            body = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                    .body();
        } catch (IOException | InterruptedException ex) {
            // A refused connection carries no message, so the exception type is the
            // only description there is of what went wrong.
            String cause = ex.getMessage() == null
                    ? ex.getClass().getSimpleName()
                    : ex.getMessage();
            throw new OcrServiceException(
                    "Python OCR service unreachable at " + BASE_URL + " (" + cause + ")", ex);
        }

        JsonNode root = JSON.readTree(body);
        if (root.hasNonNull("error")) {
            throw new OcrServiceException(engineId + " reported: " + root.get("error").asString());
        }
        return new ServiceReply(
                root.path("text").asString(""),
                root.path("confidence").asDouble(0.0),
                root.path("engine").asString(engineId));
    }

    public boolean isAvailable() {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/health"))
                .timeout(Duration.ofSeconds(2))
                .GET()
                .build();
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.ofString()).statusCode() == 200;
        } catch (IOException | InterruptedException ex) {
            return false;
        }
    }

    private String encodeAsPng(BufferedImage page) throws OcrServiceException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try {
            ImageIO.write(page, "png", buffer);
        } catch (IOException ex) {
            throw new OcrServiceException("Could not encode the page as PNG.", ex);
        }
        return Base64.getEncoder().encodeToString(buffer.toByteArray());
    }

    public record ServiceReply(String text, double confidence, String engine) {
    }
}
