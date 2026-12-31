"""
Multi-model OCR service for the Java application.

    POST /ocr/tesseract   fast, English
    POST /ocr/easyocr     multilingual, handles Devanagari
    POST /ocr/doctr       deep learning, for noisy scans
    GET  /health          used by the Java client

All three endpoints take and return the same shape, which is why one Java
adapter class can serve all of them.

Run with:
    python/.venv/bin/python -m uvicorn ocr_service:app --app-dir python --port 8000
"""

from __future__ import annotations

import base64
import binascii
import io
import logging
import threading
from typing import Any

import numpy as np
from fastapi import FastAPI
from fastapi.responses import JSONResponse
from PIL import Image
from pydantic import BaseModel, Field

logging.basicConfig(level=logging.INFO, format="%(asctime)s  %(levelname)-7s %(message)s")
log = logging.getLogger("ocr-service")

app = FastAPI(title="Multi-Model OCR Service", version="1.0.0")


class OcrRequest(BaseModel):
    image_base64: str = Field(..., description="The page, PNG then base64 encoded.")
    language: str | None = Field(None, description="Tesseract code, e.g. 'hin+eng'.")
    languages: list[str] | None = Field(None, description="EasyOCR list, e.g. ['hi','en'].")
    mode: str | None = Field(None, description="Hint from the caller.")


class OcrResponse(BaseModel):
    text: str
    confidence: float
    engine: str


# Models are loaded on first use, not at import: the weights are hundreds of MB.
_models: dict[str, Any] = {}
_model_lock = threading.Lock()


def decode_image(payload: str) -> Image.Image:
    try:
        raw = base64.b64decode(payload, validate=True)
    except (binascii.Error, ValueError) as exc:
        raise ValueError(f"image_base64 is not valid base64: {exc}") from exc
    try:
        return Image.open(io.BytesIO(raw)).convert("RGB")
    except Exception as exc:
        raise ValueError(f"The decoded bytes are not a readable image: {exc}") from exc


def failure(engine: str, message: str) -> JSONResponse:
    # HTTP 200 with an 'error' field, so the Java proxy has one path for every failure.
    log.warning("%s failed: %s", engine, message)
    return JSONResponse(status_code=200, content={"error": message, "engine": engine})


@app.get("/health")
def health() -> dict[str, Any]:
    return {"status": "ok", "engines": ["tesseract", "easyocr", "doctr"], "loaded": sorted(_models)}


@app.post("/ocr/tesseract", response_model=OcrResponse)
def ocr_tesseract(request: OcrRequest):
    try:
        import pytesseract
    except ImportError as exc:
        return failure("tesseract", f"pytesseract is not installed: {exc}")

    try:
        image = decode_image(request.image_base64)
    except ValueError as exc:
        return failure("tesseract", str(exc))

    language = request.language or "eng"
    try:
        data = pytesseract.image_to_data(
            image, lang=language, output_type=pytesseract.Output.DICT
        )
    except Exception as exc:
        return failure("tesseract", f"{type(exc).__name__}: {exc}")

    words: list[str] = []
    scores: list[float] = []
    # A score of -1 means Tesseract rejected the word, so skip it.
    for word, score in zip(data.get("text", []), data.get("conf", [])):
        try:
            numeric = float(score)
        except (TypeError, ValueError):
            continue
        if numeric < 0 or not word.strip():
            continue
        words.append(word)
        scores.append(numeric / 100.0)

    return OcrResponse(
        text=" ".join(words),
        confidence=sum(scores) / len(scores) if scores else 0.0,
        engine="tesseract",
    )


@app.post("/ocr/easyocr", response_model=OcrResponse)
def ocr_easyocr(request: OcrRequest):
    try:
        import easyocr
    except ImportError as exc:
        return failure("easyocr", f"easyocr is not installed: {exc}")

    try:
        image = decode_image(request.image_base64)
    except ValueError as exc:
        return failure("easyocr", str(exc))

    # EasyOCR wants a list of languages where Tesseract wants 'hin+eng'.
    languages = request.languages or ["en"]
    key = "easyocr:" + "+".join(sorted(languages))

    try:
        with _model_lock:
            if key not in _models:
                log.info("Loading EasyOCR for %s (first call may take a while)", languages)
                _models[key] = easyocr.Reader(languages, gpu=False, verbose=False)
            reader = _models[key]
        found = reader.readtext(np.array(image))
    except Exception as exc:
        return failure("easyocr", f"{type(exc).__name__}: {exc}")

    lines = [str(text) for _, text, _ in found]
    scores = [float(score) for _, _, score in found]

    return OcrResponse(
        text="\n".join(lines),
        confidence=sum(scores) / len(scores) if scores else 0.0,
        engine="easyocr",
    )


@app.post("/ocr/doctr", response_model=OcrResponse)
def ocr_doctr(request: OcrRequest):
    try:
        from doctr.models import ocr_predictor
    except ImportError as exc:
        return failure("doctr", f"python-doctr is not installed: {exc}")

    try:
        image = decode_image(request.image_base64)
    except ValueError as exc:
        return failure("doctr", str(exc))

    try:
        with _model_lock:
            if "doctr" not in _models:
                log.info("Loading docTR weights (first call may take a while)")
                _models["doctr"] = ocr_predictor(pretrained=True)
            predictor = _models["doctr"]
        result = predictor([np.array(image)])
    except Exception as exc:
        return failure("doctr", f"{type(exc).__name__}: {exc}")

    lines: list[str] = []
    scores: list[float] = []
    for page in result.export().get("pages", []):
        for block in page.get("blocks", []):
            for line in block.get("lines", []):
                words = line.get("words", [])
                if not words:
                    continue
                lines.append(" ".join(str(word.get("value", "")) for word in words))
                scores.extend(float(word.get("confidence", 0.0)) for word in words)

    return OcrResponse(
        text="\n".join(lines),
        confidence=sum(scores) / len(scores) if scores else 0.0,
        engine="doctr",
    )
