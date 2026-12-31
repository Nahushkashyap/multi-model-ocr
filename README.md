# Multi-Model OCR System

An OCR (optical character recognition) system in Java and Spring Boot that picks the recognition
engine for each document at run time, and falls back automatically when an engine is unavailable.
It routes between Tesseract, EasyOCR and docTR, served by a small FastAPI service, and a recogniser
written from scratch in Java, based on Ray Smith, *An Overview of the Tesseract OCR Engine*
(ICDAR 2007).

Built as an individual project for Object Oriented Analysis and Design at BITS Pilani, 2026.

![Component view](docs/diagrams/fig1_component.png)

## Running it

Only a JDK (Java 21) is needed for the offline jobs. The input file carries its test bitmaps inline.

```bash
./gradlew runBatch -Pip=jobs/offline.ip1     # writes jobs/offline.op1
```

Jobs 1, 2 and 5 use the built-in recogniser. Jobs 3 and 4 ask for engines that need Python; with
nothing listening they report `Fallback used: YES`, give the reason, and still produce text.

### With the three external engines

```bash
# with Docker, nothing else installed
docker compose up -d ocr-python
docker compose run --rm ocr-batch jobs/engines.ip2

# or with Python set up from python/requirements.txt, in two terminals
python/.venv/bin/python -m uvicorn ocr_service:app --app-dir python --port 8000
./gradlew runBatch -Pip=jobs/engines.ip2
```

### Web interface

```bash
./gradlew bootRun     # http://localhost:8080
```

Upload a document and choose a mode and language. The page reports the strategy the factory
selected and why, whether the proxy fell back, the filters applied, and the page before and after
thresholding.

---

## Design patterns

| Pattern | Class | What it prevents |
|---|---|---|
| Strategy | `strategy/OcrStrategy` and four implementations | A branch per engine at the point of recognition |
| Factory | `strategy/StrategyFactory` | The same mode and language tests duplicated in two entry points |
| Adapter | `adapter/PythonOcrServiceAdapter` | HTTP and engine-specific language codes reaching the pipeline |
| Proxy | `strategy/FallbackOcrStrategy` | A try/catch in the pipeline that knows some engines are remote |
| Template Method | `pipeline/AbstractOcrPipeline` | A variant pipeline recognising before thresholding |
| Chain of Responsibility | `preprocess/ImageFilter` | The caller knowing how many filters run, and in what order |
| Iterator | `input/LoadedDocument` | A page-count branch for PDFs, and a long scan held in memory at once |
| Builder | `model/OcrJob`, `model/OcrResult` | Long positional constructors and mutable objects a strategy could alter |

## Engines

| Mode | Engine | Suited to |
|---|---|---|
| `FAST` | Tesseract | Clean printed English. The engine from the paper. |
| `MULTILINGUAL` | EasyOCR | Devanagari and mixed scripts. Selected for any non-English language. |
| `ACCURATE` | docTR | Noisy or faint scans. Slowest and heaviest. |
| `OFFLINE` | Built-in Java recogniser | Needs no service, no weights and no network. |

## Input formats

PDF through Apache PDFBox, rasterised one page at a time at 300 DPI; PNG, JPEG, TIFF, BMP, GIF and
WBMP through `javax.imageio`; and character grids as plain text. The loader is selected by file
extension in `input/DocumentLoaderRegistry`.

---

## The built-in recogniser

This is the component that performs recognition within the project rather than delegating it, and
it follows the stages of Smith's paper.

1. **Blobs.** Connected-component labelling by flood fill, with 8-connectivity, finds each region
   of ink. `recognition/Blob`.
2. **Lines and baselines.** Blobs much shorter than the median are held back while lines are
   formed and returned to the nearest line afterwards. A baseline is fitted by least squares to
   the feet of the most populous group of blobs, and the x-height is taken from the line's own
   letters. Where every letter is the same height the line may be all capitals or all small
   letters, so both readings are kept and the classifier decides. `recognition/TextLineFinder`.
3. **Words.** Gaps are measured in the band between the baseline and the mean line rather than
   over the full height of the letters. Gaps that are not clearly one thing or the other are left
   to the linguistic stage. `recognition/WordFinder`.
4. **Outlines and features.** Each blob's outline is traced, holes included, and approximated by a
   polygon. The polygon of the unknown is cut into short pieces of one fixed length, each carrying
   a position and a direction, while prototypes keep their segments whole. Many short features of
   the unknown are matched onto the one longer prototype segment they lie along.
   `recognition/Outline`, `recognition/FeatureExtractor`.
5. **Normalisation.** In units of the line's x-height with the baseline at zero, which is what
   carries letter case: `o` lies between 0 and 1, `O` reaches past 1, `p` hangs below 0.
   `recognition/CharacterNormaliser`.
6. **Class pruner and match.** Twenty of sixty-five characters are shortlisted from a coarse
   division of the feature space, then scored in both directions: how much of the unknown the
   prototype explains, and how much of the prototype the unknown accounts for.
   `recognition/ClassPruner`, `recognition/PrototypeLibrary`.
7. **Chopping and associating.** A blob the classifier rates poorly is cut at a concave vertex of
   its polygon, or down the column with the least ink. If the word still reads poorly, its blobs
   are cut as far as they will go and a best-first search over the pieces finds the division into
   characters the classifier rates best. Both decisions are judged on the word rather than the
   blob. `recognition/CharacterChopper`, `recognition/BrokenCharacterAssociator`.
8. **Linguistic analysis.** The best plain reading, common word, dictionary word, all-capitals
   reading, all-lower-case reading and number are built and compared.
   `recognition/LinguisticPermuter`.
9. **Second pass.** Words read confidently on the first pass train an adaptive classifier on this
   page's own letterforms, normalised by their moments, and the remaining words are put to both
   classifiers. `recognition/CharacterClassifier`, `recognition/PageRecogniser`.

`preprocess/ThresholdFilter` implements Otsu's method, the thresholding stage of the paper.

Single characters classified on their own, with no word context:

| Fonts | Trained on | Correct, out of 62 |
|---|---|---|
| DejaVu Sans, Serif, Sans Mono | yes | 58–62 |
| Helvetica, Times New Roman, Georgia, Courier New | no | 52–61 |

The class pruner required correction during development. Ranking candidate characters by how many
of the unknown's features fall within the region each character occupies favours characters that
cover a large area, since almost any feature falls somewhere on a capital `W`, and the correct
character was often eliminated before the full match could score it. Ranking instead by the
proportion of each candidate the unknown accounts for, and widening the shortlist from ten to
twenty, raised single-character accuracy on the training fonts from 42 of 62 to 60 of 62.

## Measured results

With all three engines running (`jobs/engines.ip2`), 5.4 % overall:

| Job | Mode | Strategy | Engine | CER |
|---|---|---|---|---|
| 1 | FAST | `FastOcrStrategy` | tesseract | 0.0 % |
| 2 | MULTILINGUAL | `MultilingualOcrStrategy` | easyocr | 8.5 % |
| 3 | ACCURATE | `AccurateOcrStrategy` | doctr | 6.0 % |
| 4 | FAST, two-page PDF | `FastOcrStrategy` | tesseract | 0.0 % |
| 5 | OFFLINE | `BasicJavaFallbackStrategy` | java-outline-features | 13.9 % |

Job 3 is the result the design rests on: Tesseract returns no text at all on that scan, while
docTR reads it at 6.0 %. No single engine is adequate for every document.

With the Python service stopped (`jobs/offline.ip1`), every job still completes, two of them
through the fallback proxy, at 6.7 % overall. The grids in that file are set in Helvetica, Times
New Roman, Georgia and Courier New, none of which the recogniser is trained on.

---

## Layout

```
src/main/java/io/github/nahushkashyap/ocr/
├── model/        OcrJob, OcrResult, OcrImage, OcrMode, Language     (Builder)
├── input/        DocumentLoader, registry and three loaders         (Factory, Iterator)
├── preprocess/   ImageFilter, GrayscaleFilter, ThresholdFilter      (Chain of Responsibility)
├── recognition/  blobs, outlines, features, classifiers, chopper, associator, permuter
├── strategy/     OcrStrategy, four implementations, factory, proxy  (Strategy, Factory, Proxy)
├── adapter/      PythonOcrServiceAdapter, PythonServiceClient       (Adapter)
├── pipeline/     AbstractOcrPipeline, OcrManager                    (Template Method)
├── io/           JobFileParser, ResultWriter, TextScoring
├── web/          OcrController, OcrResponseDto
└── batch/        BatchRunner
python/ocr_service.py FastAPI: /ocr/tesseract, /ocr/easyocr, /ocr/doctr, /health
src/main/resources/   static/index.html, the web demonstration
samples/              test documents (PNG, PDF)
docs/diagrams/        UML used in the report
```

## Requirements

Java 21 and the included Gradle wrapper are enough to build and run. The three external engines
additionally need Python 3.12, Tesseract with `hin` language data, and the packages pinned in
`python/requirements.txt`. Model weights are downloaded on first use.
