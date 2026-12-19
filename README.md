# Document Reader · Android

An offline Android prototype for reading the machine-readable zone (MRZ) of identity cards and passports and inspecting data from compatible NFC documents.

The original project grew out of an internship and a 2019 degree thesis. The [historical snapshot](https://github.com/savinof/id-passport-mrz-reader-android/tree/92d70e49728810a8e630daed349932ae7c1455bc) was published in 2024. This branch modernizes the camera and build while keeping the original OCR-B model and the experimental Java NFC reader.

**Research prototype.** Use synthetic examples and approved test documents. Do not rely on this app for identity decisions. The historical branch includes backend integration and should not be used with personal documents.

## How it works

```mermaid
flowchart TD
    A[Select card or passport] --> B[CameraX preview]
    B --> C[Crop the lower document area]
    C --> D[OpenCV grayscale and Otsu threshold]
    D --> E[Tesseract OCR-B]
    E --> F{Format and check digits}
    F -->|Retry| B
    F -->|Match| G[Review capture]
    G -->|Confirm| H[NFC reader]
    H --> I[Local result and verification status]
```

| Format | Layout | Example |
| --- | --- | --- |
| TD1 | 3 × 30 | Identity card |
| TD3 | 2 × 44 | Passport |

The [Java parser](mrz-core/src/main/java/it/links/scanmrz/MrzFields.java) checks the selected format, character set, field check digits and composite digit. It supports standard nine-position document numbers. It does not interpret extended document numbers or establish authenticity.

## Build and test

Use JDK 21, Android SDK Platform 35 and Build Tools 35.0.0. Set `ANDROID_HOME` to the SDK location. The first build downloads dependencies from Maven Central and Google Maven. OpenCV is supplied as an Android dependency.

```bash
./gradlew :mrz-core:test :app:assembleDebug
bash tests/check-apk.sh
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The [workflow](.github/workflows/android.yml) repeats these checks on GitHub Actions. See the [device test plan and design notes](docs/reader.md).

## Try a scan

1. Use a test device with Android 6.0 or later, a rear camera and NFC. Select the document type and grant camera permission.
2. For a card, capture and confirm the front. That preview is discarded before reading the back. For a passport, start on the data page.
3. Align the whole document with the frame. Keep the MRZ at the bottom, avoid glare and hold still for automatic capture. Confirm the preview or retake.
4. Hold the test document against the NFC antenna. Treat unverified data as untrusted.

## Privacy and limitations

The modern branch removes the QR sign-in, session service and document upload. Images are processed in memory. The packaged OCR model is copied to app-private storage. The application does not request Internet access. Never attach real document images, scan outputs or personal logs to issues.

Chip compatibility, native-library support and OCR accuracy require physical-device testing. The legacy reader uses BAC and one bundled Italian CSCA certificate. It lacks current international trust lists and online revocation checks. Even successful local checks are insufficient to establish document authenticity.
