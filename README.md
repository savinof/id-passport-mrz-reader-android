# Document Reader · Android

![Android API 23+](https://img.shields.io/badge/Android-API%2023%2B-08776C) ![OpenCV 4.10.0](https://img.shields.io/badge/OpenCV-4.10.0-315774) [![CI configuration](https://img.shields.io/badge/CI-workflow%20file-315774)](.github/workflows/android.yml)

An offline Android prototype for reading the machine-readable zone (MRZ) of identity cards and passports and inspecting data from compatible NFC documents.

The project began during an internship in 2019. The [historical snapshot](https://github.com/savinof/id-passport-mrz-reader-android/tree/92d70e49728810a8e630daed349932ae7c1455bc) was published in 2024. This branch modernizes the camera and build while keeping the original OCR-B model and the experimental Java NFC reader.

**Research prototype.** Use synthetic examples and approved test documents. Do not rely on this app for identity decisions. The historical branch includes backend integration and should not be used with personal documents.

## How it works

![CameraX capture, OpenCV processing, Tesseract recognition, Java validation and NFC reading after confirmation](docs/architecture.svg)

If a check fails, the camera continues scanning. Review the captured image before starting the chip read. [Compare the two editions](docs/reader.md) or browse the [changelog](CHANGELOG.md).

## Supported layouts

| Format | Layout | Example |
| --- | --- | --- |
| TD1 | 3 × 30 | Identity card |
| TD3 | 2 × 44 | Passport |

The [Java parser](mrz-core/src/main/java/it/links/scanmrz/MrzFields.java) checks the selected format, character set, field check digits and composite digit. It supports standard nine-position document numbers. It does not interpret extended document numbers or establish authenticity.

![Synthetic TD1 card and TD3 passport MRZ lines](docs/fixtures.svg)

These illustrations reproduce the [parser test inputs](mrz-core/src/test/java/it/links/scanmrz/MrzFieldsTest.java). They show the expected line layouts. They are neither app screenshots nor camera test results.

## Build and test

Use JDK 21, Android SDK Platform 35 and Build Tools 35.0.0. Set `ANDROID_HOME` to the SDK location. The first build downloads dependencies from Maven Central and Google Maven. OpenCV is supplied as an Android dependency.

```bash
./gradlew :mrz-core:test :app:assembleDebug
bash tests/check-apk.sh
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The [GitHub Actions workflow](.github/workflows/android.yml) defines the same checks. The archived upstream repository does not run them. See the [device test plan and design notes](docs/reader.md).

## Try a scan

1. Use a test device with Android 6.0 or later, a rear camera and NFC. Select the document type and grant camera permission.
2. For a card, capture and confirm the front. That preview is discarded before reading the back. For a passport, start on the data page.
3. Align the whole document with the frame. Keep the MRZ at the bottom, avoid glare and hold still for automatic capture. Confirm the preview or retake.
4. Hold the test document against the NFC antenna. Treat unverified data as untrusted.

## Privacy and limitations

The modern branch removes the QR sign-in, session service and document upload. Images are processed in memory. The packaged OCR model is copied to app-private storage. The application does not request Internet access. Never attach real document images, scan outputs or personal logs to issues.

Chip compatibility, native-library support and OCR accuracy require physical-device testing. The legacy reader uses BAC and one bundled Italian CSCA certificate. It lacks current international trust lists and online revocation checks. Even successful local checks are insufficient to establish document authenticity.


## Artwork

Android, Kotlin and OpenCV icons from [Devicon](https://github.com/devicons/devicon) ([MIT license](docs/devicon-LICENSE)). Product marks belong to their respective owners.
