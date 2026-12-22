# SmartMarket Scanner — Alpha Test Plan

## Implemented in source
- Persian-first initial inventory and checkout screens.
- Local SQLite catalog and separate stock batches.
- CameraX + ML Kit live barcode scanning.
- Product registration with manual expiry date entry (Persian Jalali or Gregorian text parsing).
- Basket quantity controls, total calculation, stock availability check, and batch stock deduction.
- Daily WorkManager expiry notifications for expired goods and goods due within five days.
- Tesseract OCR adapter and date candidate parser; OCR suggestions require seller confirmation.

## Passed local JVM smoke tests
- EAN/GTIN parsing.
- GS1 AI 01/10/11/15/17 extraction and expiry conversion.
- Persian/Arabic digit normalization and Jalali date parsing.
- Checkout basket arithmetic.

## Still needs Android Studio / physical phone verification
- Gradle Android build and APK generation.
- Camera permission, preview, and live barcode scan on a low-end phone.
- Notification delivery on Android 11 and Android 13+.
- Add the fas.traineddata and eng.traineddata files, then validate OCR on real package photos.
- Add a dedicated camera/photo OCR flow to the app UI.
- Test stock-batch edge cases and backup/export.

## Data correctness
EAN-13 usually carries product identity only. Store price comes from the local catalog. Expiry is directly parsed only from supported GS1 2D data; otherwise manual entry or OCR is needed. Never auto-save uncertain OCR dates.
