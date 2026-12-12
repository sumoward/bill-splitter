# BillSplit for Android

[![Android checks](https://github.com/sumoward/bill-splitter/actions/workflows/android.yml/badge.svg)](https://github.com/sumoward/bill-splitter/actions/workflows/android.yml)
[![Wiki](https://img.shields.io/badge/Docs-Wiki-2b6777.svg)](https://github.com/sumoward/bill-splitter/wiki)
[![Learning Lab](https://img.shields.io/badge/Lab-sumoward.github.io-1f7a4c.svg)](https://sumoward.github.io)

BillSplit helps a group split a restaurant bill: photograph or import a receipt, check the recognized items, assign them to diners, then review and share the split. You can also enter items manually or try a built-in demo without a camera.

## How it works

1. **Snap:** Take a picture with CameraX or choose a photo. The bundled ML Kit recognizer processes the image on-device, with no API key. Review the results: OCR can misread prices, miss charges, or confuse a line item with a subtotal.
2. **Assign:** Choose diners from your favorites. Assign an item to one person, share it evenly or by weight, or split an item by quantity. Edit or add any missed items.
3. **Split:** Check tax, discounts, service charges, tip, and each person's total. Extra tip defaults to 10% of the discounted item subtotal, or 0% when a service charge is present. Tax and discounts are proportional; service charge and tip can be even or proportional. Proportional calculations reserve a share for items that haven't been assigned. Check the remaining amount before requesting payments.

Save a split to local history and search it by bill title, diner, or item. The settlement card shows how much of the assigned bill still needs to be reimbursed to the payer. Share text or a PNG through Android's share sheet; both include the remaining balance when a bill is only partially assigned. Payment links open an external provider; BillSplit does not transfer money or confirm that a payment cleared.

## Build and run

- Android Studio with **JDK 17**, **Android SDK Platform 35**, and **Build Tools 34.0.0**. The included Gradle wrapper downloads Gradle 8.10.2.
- Android **8.0 (API 26)** or newer. Use a device with a camera to test live capture, or use **Demo** in the Snap tab on an emulator.

Clone this repository, open its root in Android Studio, sync Gradle, and run the `app` configuration. For command-line builds, set `ANDROID_HOME` to the SDK directory or let Android Studio create the untracked `local.properties`.

```sh
./gradlew testDebugUnitTest assembleDebug lint
```

On Windows, use `gradlew.bat` instead of `./gradlew`. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The optional `Launch-BillSplit.bat` is a machine-specific launcher for an **already installed** app; it needs an existing `BillSplit_Galaxy_S24_Ultra` AVD and local IDE/SDK paths. It is not needed for a normal build or run.

## Project layout and checks

- `app/src/main/java/com/billsplitter/app/ui` — Compose screens and the view model that coordinates scanning, assignment, and history.
- `app/src/main/java/com/billsplitter/app/data` — OCR, receipt parser, split calculator, local persistence, and PNG sharing.
- `app/src/main/java/com/billsplitter/app/model` — bill, item, diner, and summary models. Amounts are represented in integer cents; there is no exchange-rate conversion.
- `app/src/test` — JVM tests for receipt parsing, split math, money input, and payment links. GitHub Actions runs these tests, assembles the debug APK, and runs Android lint.

To smoke-test on Android, load a demo bill, assign items to two diners, compare the assigned and full totals, and share a summary. On a camera-capable device, check both a new capture and a photo selected from the gallery.

## Privacy

Favorites, settings, payment information, and up to 30 saved bills are stored in app-private preferences, excluded from Android backup and transfer. Imported images are read through Android's photo picker. New camera captures are temporary, and the original capture file is removed after scanning. Shared PNGs are created in the app cache and exposed to the chosen share target through a read-only content URI.

## Documentation

- **[GitHub Wiki](https://github.com/sumoward/bill-splitter/wiki)** — Setup guide, architecture overview, and usage FAQ
- **[Architecture](docs/ARCHITECTURE.md)** — OCR/split pipeline diagram and module breakdown
- **[Privacy Policy](PRIVACY.md)** — Detailed local-only data and permissions policy
- **[Changelog](CHANGELOG.md)** — Version history and documentation updates
