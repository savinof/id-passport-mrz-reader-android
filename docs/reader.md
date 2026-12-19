# From the 2019 thesis to the offline reader

The historical implementation combined a Java OpenCV camera, document-specific framing, OCR-B recognition, MRZ checks and a contactless chip reader. The original source also included QR-based operator login and remote submission. This edition keeps the document-reading experiment independent of that infrastructure.

## Design choices

- CameraX delivers the latest frame to a single analysis worker. The worker owns Tesseract and releases each frame even when analysis fails.
- The card and passport use different crop proportions from the historical implementation. Recheck alignment on devices with different sensor rotations and aspect ratios.
- The parser is independent of Android. A successful read must pass the composite check as well as the field checks. Whitespace is ignored. Ambiguous OCR characters are rejected rather than silently substituted.
- The original chip reader and certificate code remain experimental. A read and a successful verification are distinct outcomes.

## Device checklist

| Test | Expected observation |
| --- | --- |
| Deny camera permission | Document selection remains available |
| Airplane mode with NFC enabled | Scan can start without QR login |
| Card front and retake | Preview stays local and retake returns to the camera |
| Standard synthetic TD1 and TD3 | Correct format advances to preview |
| Altered check digit | Camera keeps scanning |
| Rotate or background the app | Camera releases cleanly and sensitive screens stay out of screenshots |
| Remove test chip during reading | No successful verification is reported |
| Unknown issuer | Data must not be presented as verified |

For a reproducible study, record the device, Android version, lighting, document format, attempt count, exact-field match rate and time to capture. Use only synthetic or approved specimens. Unit test results do not measure camera accuracy. No historical accuracy figures are inferred from the source code.
