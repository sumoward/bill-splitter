# BillSplit â€” Android Prototype

A native Kotlin + Jetpack Compose Android prototype for snapping a photo of a restaurant bill, tapping individual items to assign them to people, and splitting totals with smart service-charge & tip calculation.

## Features Implemented
- **Crisp Bill Capture (`CameraCaptureScreen`)**: Full-clarity CameraX live viewfinder with clean corner alignment brackets (no dark overlay over the bill), flash toggle for dimly lit restaurants, gallery photo import, and built-in demo receipts.
- **On-Device Bill Parsing (`ReceiptOcrScanner` & `ReceiptParser`)**: Uses Google ML Kit Text Recognition (offline, no API key required) to pair left-aligned item names with right-aligned prices, extract quantities, and automatically detect service charges / gratuities.
- **Tap-to-Assign Visual Bill (`AssignItemsScreen`)**:
  - Defaults to a **2-Person** split with a one-tap **3+ Group** mode for outings with 3â€“4+ friends.
  - Persistent editable **Favorites** preloaded with **Me, Brian, Lexi, Denise, Sam, Jordan** plus a quick **+ Add** button.
  - Tap a person chip, then tap items on the bill to assign them (with a one-tap **All** button for shared dishes, **Share Tap** mode for multi-person dishes, and inline edit/add/delete).
  - Collapsible preview of the captured bill photo right above the parsed list for quick visual verification.
- **Smart Tip & Service Charge (`SplitSummaryScreen`)**:
  - If a **service charge** is detected on the bill, extra tip automatically defaults to **0%**.
  - If **no service charge** is present, defaults to a **10% tip divided across everyone**.
  - Left/right swipe navigation across stages (`1. Snap` â†” `2. Assign` â†” `3. Split`) and a smooth left/right **Tip Slider** (0%â€“30%) with quick preset chips.
  - Colorful per-person cards showing what everyone owes and one-tap **Share** via Android's share sheet.

## Running the Project
1. Install **Android Studio** (or the **Android CLI** plugin) with JDK 17 and Android SDK 35.
2. Open `C:\Users\sumow\PycharmProjects\bill-splitter` in Android Studio and let Gradle sync.
3. Run the `app` configuration on a physical Android device (recommended for live camera capture) or an Android emulator (use the **Demo** menu in the top-right of the camera screen to test both the no-service-charge and 12.5% service-charge sample bills immediately).
4. Run unit tests for receipt parsing and split math:
   ```bash
   ./gradlew testDebugUnitTest
   ```

## Samsung Galaxy S24 Series Compatibility
- **Emulator**: Configured for **Samsung Galaxy S24 Ultra** (`BillSplit_Galaxy_S24_Ultra` — 6.8" QHD+ `1440x3120` @ `560dpi`, Android 15 / API 35), with additional AVD hardware profiles for **Galaxy S24**, **Galaxy S24+**, and **Galaxy S24 FE**.
- **200MP / 50MP Camera & Gallery Support**: Gallery and camera imports automatically downsample (`<= 2048px`) and apply EXIF orientation before on-device ML Kit OCR, preventing OOM errors and rotated previews on S24 Ultra (200MP) and S24 / S24+ / S24 FE (50MP) photos. Includes tap-to-focus for close-up receipts.
- **One UI & Multi-Size Layout**: Explicit light system bar styling for One UI Dark Mode, display cutout padding for the Infinity-O punch-hole camera, responsive `FlowRow` wrapping from compact Galaxy S24 (6.2") to S24 Ultra (6.8"), 64-bit `arm64-v8a` native libraries, predictive back, and Multi-Window / DeX resizeable activity support.


