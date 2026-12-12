# Privacy Policy — BillSplit for Android

BillSplit processes receipts **entirely on your device**—with no OCR API keys, no remote servers, no ads, and no analytics.

## Data Storage & Backups

- Favorites, settings, payment details, and up to 30 saved bills are stored in app-private local preferences.
- Android cloud backup and device-to-device transfer are explicitly disabled (`allowBackup="false"`, `fullBackupContent="false"`).

## Camera, Photos & Sharing

- **Camera (`CAMERA` permission):** Used solely to capture receipt photos when you choose live capture. Temporary capture files are deleted immediately after on-device ML Kit OCR completes.
- **Photo Picker:** Imported receipt images are read on demand via Android's system photo picker.
- **Sharing:** Generated PNG summaries are written to app cache and shared only with your chosen target app via a read-only `FileProvider` content URI.
- **Payment Links:** Tapping a payment link opens your chosen external payment provider; BillSplit never transfers funds or accesses payment accounts.
