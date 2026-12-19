# Changelog

## Unreleased · Offline Android reader

Changes relative to the [2024 snapshot](https://github.com/savinof/id-passport-mrz-reader-android/tree/92d70e49728810a8e630daed349932ae7c1455bc) of the 2019 project.

### Removed

- QR operator login, remote session handling, document upload and Internet permission. The offline edition cannot submit scans to the previous service.

### Changed

- Moved capture and analysis to Kotlin and CameraX with OpenCV preprocessing and the bundled OCR-B model.
- Updated the build to Gradle 8.9 and Android SDK 35. Android 6.0 is the minimum supported version.

### Added

- Standalone Java module for TD1 and TD3 parsing with synthetic regression tests.
- [Android workflow](.github/workflows/android.yml) for unit tests, debug builds, APK signature and permission checks.
- [Device test plan](docs/reader.md) covering capture, permissions and chip handling.

### Known limitations

The legacy NFC implementation and its limited certificate coverage remain experimental. Camera accuracy and chip compatibility need physical-device testing.
