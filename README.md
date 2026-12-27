# Textile Shop Billing System

A standalone, offline-capable **Textile Shop Billing and Inventory Management System** built with **Java Swing**, **FlatLaf**, **Jackson (JSON)**, **Apache PDFBox**, and **ZXing**. No MySQL or external database server is required.

## Key Features
- **Dashboard (`F1`)**: Today's sales, bills generated today, active products/variants count, low-stock warnings, and recent bills.
- **Fast Barcode Billing POS (`F2`)**:
  - Single barcode input field supporting both **USB HID barcode scanners** (keyboard + Enter) and **manual entry** (Enter or *Search / Add*) through the exact same lookup logic.
  - Auto-refocuses the barcode field after every scan/action.
  - Name/category fallback search (`F7`).
  - Quantity adjustments, line & bill discounts, live change-due calculator, repeated scan handling, and cancel-bill safety (unfinished/cancelled bills never reduce stock).
- **Product & Variant Management (`F3`)**: Separate size/colour variants with unique barcodes, cost/selling prices, per-product/per-variant GST rates, deactivate/reactivate, sales-history delete safeguard, and printable **Code-128 barcode sticker labels** (ZXing + PDFBox).
- **Inventory & Stock (`F4`)**:
  - **Scan Stock-In**: *Bulk Mode* (scan once, enter e.g. `+100` with quick `+10`/`+50`/`+100` buttons) and *Rapid Scan Mode* (`+1` per beep, atomic batch commit), plus auto-prompt to register unknown barcodes with the scanned value pre-filled.
  - Receive stock, adjust/correct quantities, low-stock highlighting, and full immutable movement history (`inventory.json`).
- **Sales History & Reports (`F5`)**: Search invoices by number/date/customer/payment, view/reprint A4 PDF & thermal receipts (80mm / 58mm), daily/weekly/monthly summaries, payment breakdown, and sold-items totals.
- **Settings & Backup (`F6`)**: Shop header, GSTIN, currency symbol, invoice prefix, tax-inclusive vs. tax-exclusive GST toggle, login protection (`admin` / `admin123` default when enabled), manual & automatic ZIP backups with validation before restore, and optional one-click sample textile catalog loader.

## Local Data Storage
Stored next to `TextileBilling.jar` (or under `-Dtextilebilling.home=<path>`):
```text
TextileBilling/
├── TextileBilling.jar
├── data/
│   ├── products.json
│   ├── inventory.json
│   ├── sales.json
│   └── settings.json
├── bills/          # Individual BILL-000001.pdf + BILL-000001.json snapshots
├── backups/        # Validated ZIP backups (manual, auto, pre-restore)
├── barcodes/       # Generated Code-128 barcode label PDFs/PNGs
└── logs/app.log
```

## Build & Run
Requires **Java 17+** (JDK 17+ to build, JRE 17+ to run).

```powershell
# Run tests and build executable fat JAR (requires Apache Maven on PATH)
mvn clean package

# Launch the desktop application (no console window)
"Start Textile Billing.bat"

# Optional: Create a Desktop shortcut with the custom Textile Shop icon
"Create Desktop Shortcut.bat"

# Or run directly via Java
java -jar target\TextileBilling.jar
```

> **Note:** Always verify applicable textile GST rates and invoice compliance details with your accountant or tax adviser before production use.
