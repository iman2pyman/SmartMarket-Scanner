# SmartMarket Scanner

Offline-first Android inventory and checkout app for small grocery stores.

## Current prototype
- Kotlin core for GTIN/EAN and GS1 application-identifier parsing.
- Persian/Arabic digit normalization and Jalali/Gregorian date-text parsing.
- Local catalog and checkout basket arithmetic.
- CameraX + ML Kit barcode analyzer scaffold.
- Tesseract OCR adapter scaffold (traineddata files still need to be added).

## Technology
Kotlin, Android, CameraX, ML Kit Barcode Scanning, Tesseract OCR, Room/SQLite, WorkManager.

## Status
Core parsing and checkout smoke tests passed. Android camera integration and OCR against real package images remain to be built and tested on a device. No APK is included yet.
