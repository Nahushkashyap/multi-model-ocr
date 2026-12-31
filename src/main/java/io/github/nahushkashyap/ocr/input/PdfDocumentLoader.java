package io.github.nahushkashyap.ocr.input;

import io.github.nahushkashyap.ocr.model.OcrImage;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Set;

// Loads a PDF. Each page is rendered only when the iterator reaches it, because one
// A4 page at 300 DPI is about 35 MB.
public class PdfDocumentLoader implements DocumentLoader {

    public static final int RENDER_DPI = 300;

    private static final Set<String> EXTENSIONS = Set.of("pdf");

    @Override
    public boolean supports(String fileName) {
        return EXTENSIONS.contains(DocumentLoader.extensionOf(fileName));
    }

    @Override
    public LoadedDocument load(Path path) throws IOException {
        return new PdfDocument(Loader.loadPDF(path.toFile()));
    }

    @Override
    public String getFormatName() {
        return "PDF";
    }

    @Override
    public Set<String> getSupportedExtensions() {
        return EXTENSIONS;
    }

    private static class PdfDocument implements LoadedDocument {

        private PDDocument document;
        private PDFRenderer renderer;

        private PdfDocument(PDDocument document) {
            this.document = document;
            this.renderer = new PDFRenderer(document);
        }

        @Override
        public String getFormatName() {
            return "PDF";
        }

        @Override
        public int getPageCount() {
            return document.getNumberOfPages();
        }

        @Override
        public Iterator<OcrImage> iterator() {
            return new Iterator<OcrImage>() {

                private int nextPage;

                @Override
                public boolean hasNext() {
                    return nextPage < document.getNumberOfPages();
                }

                @Override
                public OcrImage next() {
                    try {
                        return new OcrImage(
                                renderer.renderImageWithDPI(nextPage++, RENDER_DPI, ImageType.RGB));
                    } catch (IOException ex) {
                        throw new UncheckedIOException("Could not render page " + nextPage, ex);
                    }
                }
            };
        }

        @Override
        public void close() {
            try {
                document.close();
            } catch (IOException ex) {
                throw new UncheckedIOException("Could not close the PDF", ex);
            }
        }
    }
}
