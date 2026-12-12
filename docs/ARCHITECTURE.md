# Architecture — BillSplit for Android

BillSplit pairs Jetpack Compose UI with on-device ML Kit OCR, deterministic integer-cent split calculations, and app-private local storage.

## Processing Flow

```mermaid
flowchart LR
    CAM["CameraX / Photo Picker / Demo"] --> OCR["ReceiptOcrScanner (On-Device ML Kit)"]
    OCR --> PARSER["ReceiptParser"]
    PARSER --> VM["BillSplitterViewModel"]
    VM --> CALC["SplitCalculator (Integer Cents)"]
    CALC --> UI["Jetpack Compose Screens (Snap / Assign / Split / History)"]
    VM --> STORE["BillHistoryStore · FavoritesStore · SettingsStore"]
    CALC --> EXPORT["SummaryExport (Text) & SummaryImageRenderer (PNG via FileProvider)"]
```

## Module Layout (`com.billsplitter.app`)

| Path | Responsibility |
| --- | --- |
| `MainActivity.kt` | Single-activity Compose entry point |
| `ui/` (`BillSplitterApp`, `BillSplitterViewModel`, `screens/`, `theme/`) | Material 3 Compose screens and state coordination across scanning, assignment, splitting, and history |
| `data/ReceiptOcrScanner.kt`, `ReceiptParser.kt` | Bundled on-device ML Kit text recognition (`16.0.1`) and line-item/total parsing |
| `data/SplitCalculator.kt`, `BillInsights.kt` | Integer-cent split math (proportional tax/discounts, even or proportional service charge/tip, partial assignment handling) |
| `data/BillHistoryStore.kt`, `FavoritesStore.kt`, `SettingsStore.kt`, `LocalWrites.kt` | App-private persistence for up to 30 saved bills, favorite diners, and preferences (`allowBackup="false"`) |
| `data/SummaryExport.kt`, `SummaryImageRenderer.kt`, `PaymentLinks.kt` | Text and PNG summary rendering via read-only `FileProvider` URIs, plus external payment links |
| `model/BillModels.kt` | Bill, item, diner, and summary data models |
| `app/src/test/.../data/` | JVM unit tests (`ReceiptParserTest`, `SplitCalculatorTest`, `MoneyAndPaymentTest`, `BillInsightsTest`, `LocalWritesTest`, `TemporaryCaptureTest`) |
