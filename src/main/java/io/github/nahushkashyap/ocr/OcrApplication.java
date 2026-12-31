package io.github.nahushkashyap.ocr;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

// Entry point. Starts the web app, or runs a batch job when given an .ip file.
@SpringBootApplication
public class OcrApplication {

    public static void main(String[] args) {
        // A plain argument means an .ip file was named, so run the batch and exit
        // instead of starting a web server on a port the demo may already hold.
        boolean batch = false;
        for (String argument : args) {
            if (!argument.startsWith("--")) {
                batch = true;
            }
        }

        ConfigurableApplicationContext context =
                new SpringApplicationBuilder(OcrApplication.class)
                        .web(batch ? WebApplicationType.NONE : WebApplicationType.SERVLET)
                        .run(args);

        if (batch) {
            System.exit(SpringApplication.exit(context));
        }
    }
}
