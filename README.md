# SmartMarket Scanner

Offline-first Android inventory and checkout app for small grocery stores, designed for affordable Android phones.

## Current alpha scope
- Inventory screen with product registration, barcode, unit price, batch quantity, and optional ISO expiry date.
- CameraX live barcode scanner powered by on-device Google ML Kit.
- Automatic online product lookup by scanned barcode through Open Food Facts; product name and brand can be prefilled when available. Store-specific selling price remains manual/local.
- Offline SQLite storage for products and separate stock batches.
- Checkout basket with quantity controls, total calculation, and stock deduction (earliest expiry batches first).
- Daily WorkManager expiry check and notifications for expired goods / goods expiring within five days.
- Tesseract OCR adapter for Persian (fas) and English (eng) plus date candidate parsing. OCR candidates are not auto-saved; seller confirmation is required.
- GS1 AI parsing for GTIN, lot, production, best-before, and expiry date fields.

## Build
Open in Android Studio (Giraffe or newer), allow Gradle sync, then run the android-app configuration on a physical Android device. Grant camera and notification permissions when prompted.

## OCR model setup
The app expects fas.traineddata and eng.traineddata under the app-private directory files/tesseract/tessdata/. The traineddata files are not included yet; OCR remains incomplete until they are supplied and tested against real package photos.

## Important data behavior
A standard EAN-13 barcode normally identifies a product only; it does not contain its store price or expiry date. Price comes from the store's local product catalog. Product metadata lookup is an optional online convenience and may not find every barcode, especially local/private-label products. Expiry is directly decoded only when present in a supported GS1 2D barcode; otherwise use OCR or manual entry.

## Validation status
- Passed local Kotlin/JVM smoke tests for barcode parsing, GS1 expiry extraction, Persian/Jalali date parsing, and checkout arithmetic.
- Android build, camera operation, notification delivery, and OCR on real package images still require Android Studio / a physical-device test. No APK is claimed as built yet.
