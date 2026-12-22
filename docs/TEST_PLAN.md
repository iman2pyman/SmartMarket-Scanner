# SmartMarket Scanner — Test Plan

## Passed local JVM smoke tests
- EAN/GTIN barcode parsing.
- GS1 application identifiers including expiry date (AI 17).
- Persian and Arabic digit normalization.
- Jalali and Gregorian date-text parsing; ambiguous dates are rejected.
- Checkout basket arithmetic and item quantity behavior.

## Pending device/integration tests
- Compile the Android application with Android SDK/Gradle.
- CameraX live preview and ML Kit barcode scanning on a low-end Android phone.
- Tesseract Persian (`fas`) and English (`eng`) traineddata packaging and OCR on real product labels.
- Validate OCR confidence and require seller confirmation before saving uncertain dates.
- Verify local persistence, expiry notifications, and checkout workflow.

## Important behavior
EAN-13 normally identifies a product only; it does not contain its retail price or expiry date. Price must come from the store's local catalog. Expiry can be decoded directly only when encoded in a supported GS1 2D barcode; otherwise use OCR or manual entry.
