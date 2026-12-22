# OCR language model attribution

SmartMarket Scanner downloads the Persian (fas) and English (eng) Tesseract LSTM language data from the official [tesseract-ocr/tessdata_fast](https://github.com/tesseract-ocr/tessdata_fast) repository.

- Files: fas.traineddata and eng.traineddata
- License: Apache License 2.0 (see the upstream repository LICENSE)
- Model family: compact integer LSTM models optimized for faster inference and smaller downloads.

Models are downloaded only after the user taps the OCR installation control. Once installed, recognition runs locally; package photos and recognized text are not uploaded.
