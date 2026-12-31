# Python side of the Multi-Model OCR System: Tesseract, EasyOCR and docTR
# behind one HTTP interface.

FROM python:3.12-slim
WORKDIR /service

# Tesseract is a native program, not a Python package, and needs its Hindi
# language data installed separately for the MULTILINGUAL comparison.
#
# libgl1 is needed because EasyOCR and docTR pull in the full opencv-python as a
# dependency, which loads libGL.so.1 on import even though this project pins
# opencv-python-headless. Without it both engines fail to import, the proxy
# falls back to the Java recogniser for every job, and .op2 is meaningless.
RUN apt-get update \
    && apt-get install -y --no-install-recommends \
        tesseract-ocr tesseract-ocr-hin libgl1 libglib2.0-0 libgomp1 \
    && rm -rf /var/lib/apt/lists/*

COPY requirements.txt ./
RUN pip install --no-cache-dir -r requirements.txt

# Fetch the EasyOCR and docTR weights at build time. Left to the first request
# they take longer than the Java client's timeout, so the proxy falls back and
# the first .ip2 run reports the wrong engines.
RUN python -c "\
import easyocr, warnings; warnings.filterwarnings('ignore'); \
easyocr.Reader(['hi','en'], gpu=False, verbose=False); \
easyocr.Reader(['en'], gpu=False, verbose=False); \
from doctr.models import ocr_predictor; ocr_predictor(pretrained=True); \
print('weights ready')"

COPY ocr_service.py ./

EXPOSE 8000
CMD ["uvicorn", "ocr_service:app", "--host", "0.0.0.0", "--port", "8000"]
