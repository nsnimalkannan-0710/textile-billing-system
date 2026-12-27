# Textile Shop Billing System — Requirements

## 1. Project Overview

Develop a standalone, offline-capable **Textile Shop Billing and Inventory Management System** using Java. The primary deliverable is an executable `.jar` application for desktop computers.

The application must support product and stock management, barcode-based billing, manual barcode entry as a fallback, invoice generation, and sales reporting.

**The application does not require MySQL or another external database.** It will store its data locally in structured files.

## 2. Goals

- Make shop billing quick and reliable.
- Retrieve products by scanning their barcodes.
- Allow manual barcode entry when scanning is unavailable or fails.
- Maintain accurate stock quantities.
- Save each completed bill separately.
- Work offline after installation.
- Keep product, inventory, and sales data on the shop computer.

## 3. Target Platform and Technology

| Area | Requirement |
|---|---|
| Programming language | Java |
| Desktop UI | Java Swing |
| Application package | Executable JAR |
| Data storage | Local JSON files |
| Barcode scanner | USB scanner operating in HID/keyboard mode |
| Barcode generation | ZXing (if in-house barcode generation is enabled) |
| PDF invoices | Apache PDFBox |
| Network / cloud | Not required |
| Database server | Not required |

A compatible Java runtime must be installed to run the JAR. Optionally, the application may later be packaged with a bundled runtime for easier installation.

## 4. User Roles

The initial version may use a single shop administrator/cashier login. The design should allow separate administrator and cashier roles to be added later.

## 5. Functional Requirements

### 5.1 Product Management

The user must be able to:

- Add a product.
- Edit product details.
- Search products by name, category, or barcode.
- View product details and available quantity.
- Deactivate or remove products, subject to sales-history safeguards.
- Prevent duplicate barcodes.

Suggested product fields:

| Field | Description |
|---|---|
| Product ID | Internal unique identifier |
| Product name | Name of the item |
| Category | Shirt, trouser, saree, etc. |
| Brand | Brand name, if applicable |
| Size | Product size |
| Colour | Product colour |
| Barcode | Unique barcode value for the sellable variant |
| Purchase price | Cost price |
| Selling price | Retail price |
| GST rate | Applicable tax rate, if enabled |
| Active status | Whether the item can be sold |

For textile products, different size/colour variants should be represented separately when they have different stock quantities or barcodes.

### 5.2 Stock Management

The user must be able to:

- Add newly received stock.
- Increase or correct available quantities.
- View current stock.
- View stock movement/history.
- Receive a low-stock warning.
- Prevent a sale when sufficient stock is not available.

Stock must be reduced only after a sale is successfully completed. Scanning or adding an item to an unfinished bill must not reduce stock.

### 5.3 Barcode Billing

The billing screen must provide a single barcode input field that supports both scanner input and manual typing.

**Scanner workflow:**

1. Keep the barcode input field ready for input.
2. The cashier scans a product using a USB barcode scanner.
3. The scanner enters the barcode as keyboard input.
4. Most HID scanners send an Enter key after the barcode.
5. The application detects Enter and looks up the barcode in local product data.
6. If found and in stock, the product is added to the current bill.
7. The input field is cleared and refocused for the next scan.

**Manual-entry fallback:**

1. The cashier clicks or focuses the same barcode input field.
2. The cashier types the barcode number.
3. The cashier presses Enter or clicks Search.
4. The application performs the same local lookup used for scanner input.
5. If found and in stock, the product is added to the current bill.

Both methods must call the same product-lookup and bill-item handling logic.

The application must also:

- Display a clear “Product not found” message for unknown barcodes.
- Display an out-of-stock warning when stock is unavailable.
- Allow the cashier to remove an item from the current bill.
- Allow quantity changes, subject to stock availability.
- Handle repeated scans by increasing the line quantity or adding a separate line consistently.
- Show product name, size, colour, unit price, quantity, discount, and line total.
- Allow product search by name as an additional fallback when a barcode is damaged or unreadable.

### 5.4 Billing and Invoice Generation

The billing module must:

- Create a unique bill/invoice number.
- Record the date and time.
- Show all purchased items and quantities.
- Calculate subtotal, discounts, applicable taxes, and grand total.
- Support cash and other payment-method labels if required.
- Save a completed bill as a separate file.
- Save the transaction in sales history.
- Update inventory safely after successful completion.
- Allow a previous invoice to be viewed and reprinted.

Invoice output should support:

- A4 PDF invoices.
- Thermal receipt printing.

The selected shop details, invoice layout, currency, and tax configuration should be stored in settings.

### 5.5 GST

GST support should be configurable.

If enabled, the application must:

- Store the applicable GST rate for each product or category.
- Calculate tax correctly based on the configured pricing method (tax-inclusive or tax-exclusive).
- Show the relevant tax breakdown on the invoice.
- Support the shop's required invoice details.

GST rates and invoice rules must be confirmed with the shop's accountant or tax adviser before production use. The application must not assume one tax rate applies to every textile product.

### 5.6 Sales History and Reports

The user must be able to:

- View previous bills.
- Search bills by invoice number or date.
- View daily sales totals.
- View weekly and monthly sales summaries.
- View sold-item quantities.
- Reprint a previous bill.

### 5.7 Dashboard

The dashboard should show:

- Today's sales amount.
- Number of bills generated today.
- Current product/variant count.
- Low-stock items.
- Recent bills.

### 5.8 Backup and Recovery

The application must:

- Provide a manual backup option.
- Create automatic backups at a configurable interval or before important data updates.
- Allow restoration from a valid backup.
- Avoid overwriting the only valid copy of data.
- Display clear errors if data files are missing, unreadable, or invalid.

## 6. Local Data Storage

No database server is required. Store data in a predictable application data directory, separate from the JAR itself.

Suggested structure:

```text
TextileBilling/
├── TextileBilling.jar
├── data/
│   ├── products.json
│   ├── inventory.json
│   ├── sales.json
│   └── settings.json
├── bills/
│   ├── BILL-000001.pdf
│   └── BILL-000002.pdf
├── backups/
└── logs/
```

The application must create required folders and initial data files when first launched.

### Data integrity requirements

- Validate data before saving.
- Write updates to temporary files and replace the original only after a successful write.
- Keep backups before risky changes.
- Use unique identifiers for products, variants, and invoices.
- Prevent duplicate barcode values.
- Handle unexpected shutdowns without silently losing or corrupting data.
- Do not store the only copy of important data inside a temporary directory or inside the JAR.

For a small initial deployment, JSON files are acceptable. If transaction volume or simultaneous users grow, consider migrating to an embedded database such as SQLite while still avoiding a database server.

## 7. User Interface Requirements

The preferred interface is a modern, professional desktop layout with:

- A dashboard.
- A sidebar or clear navigation.
- Product and stock tables.
- A dedicated billing screen.
- A clearly visible barcode input field.
- A readable current-bill table.
- Clear success, warning, and error messages.
- Keyboard-friendly operation for fast checkout.

The billing screen should automatically return focus to the barcode field after a successful lookup so the cashier can scan the next item without repeatedly using the mouse.

## 8. Non-Functional Requirements

- **Offline operation:** Core product, stock, and billing features must work without internet access.
- **Usability:** Common billing actions should require minimal clicks.
- **Performance:** Barcode lookup should be fast for the expected shop inventory.
- **Reliability:** Completed bills and stock updates must be saved consistently.
- **Maintainability:** Keep UI, business logic, storage, and invoice generation in separate classes/modules.
- **Portability:** The JAR should run on compatible desktop operating systems with a suitable Java runtime.
- **Security:** Restrict access to shop data through operating-system permissions and application login where enabled.

## 9. Suggested Project Structure

```text
src/
└── main/
    └── java/
        └── com/textilebilling/
            ├── Main.java
            ├── ui/
            │   ├── DashboardFrame.java
            │   ├── BillingPanel.java
            │   ├── ProductPanel.java
            │   ├── InventoryPanel.java
            │   └── ReportsPanel.java
            ├── model/
            │   ├── Product.java
            │   ├── ProductVariant.java
            │   ├── Bill.java
            │   ├── BillItem.java
            │   └── StockEntry.java
            ├── service/
            │   ├── ProductService.java
            │   ├── BarcodeService.java
            │   ├── BillingService.java
            │   └── InventoryService.java
            ├── storage/
            │   ├── JsonStorage.java
            │   └── BackupService.java
            ├── invoice/
            │   └── InvoiceGenerator.java
            └── util/
                └── ValidationUtils.java
```

This is a suggested structure; it may be adjusted during implementation.

## 10. Acceptance Criteria

The first release is considered ready when all of the following work:

1. The application launches from its JAR on a compatible desktop computer.
2. A user can add a product with a unique barcode.
3. Product and stock information remains available after closing and reopening the application.
4. Scanning a known barcode retrieves the correct product.
5. Typing the same barcode manually retrieves the same product.
6. Both scanner and manual entry use the same lookup logic.
7. Unknown barcodes show a clear error without crashing the application.
8. Out-of-stock products cannot be sold.
9. A completed bill is saved separately and appears in sales history.
10. Stock is reduced correctly after a successful sale.
11. An unfinished or cancelled bill does not reduce stock.
12. The application can generate and reprint invoices in the configured format.
13. Backup and restore work with valid data.
14. The core application works without an internet connection.

## 11. Development Phases

1. **Project setup:** Create the Java project, Swing window, navigation, and local data folders.
2. **Product management:** Implement product and variant entry, editing, search, and barcode uniqueness checks.
3. **Inventory:** Implement stock entry, stock adjustments, and low-stock warnings.
4. **Billing:** Implement scanner input, manual barcode entry, product lookup, cart, quantity handling, and totals.
5. **Invoices:** Implement PDF generation and A4/thermal printing.
6. **Sales and reports:** Implement bill history and sales summaries.
7. **Reliability:** Implement backup, restore, validation, and error handling.
8. **Packaging and testing:** Build the executable JAR and test with the actual barcode scanner and printer.

## 12. Out of Scope for the Initial Release

- A separate Android application.
- Cloud hosting or online synchronization.
- A central multi-device server.
- MySQL or another external database server.
- Online payment gateway integration.

These can be considered as future enhancements if the shop's needs change.
