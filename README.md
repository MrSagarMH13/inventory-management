# ABLSoft – Product Inventory Management

Full-stack technical test: import product inventory from Excel, then browse it on a dashboard
with a sortable, paginated table, stock age per product and summary cards.

| Layer    | Stack |
|----------|-------|
| Backend  | Java 25 (LTS), Spring Boot 4.2, Spring Data JPA / Hibernate 7, Flyway, Apache POI 5.5, springdoc-openapi |
| Frontend | Angular 22 (standalone components, signals, zoneless), SheetJS, Vitest |
| Database | PostgreSQL 18 (H2 for tests / local profile) |
| Runtime  | Docker Compose (PostgreSQL + Spring Boot + nginx serving Angular and proxying `/api`) |

---

## Demo

![Walkthrough of every import scenario](docs/media/demo.gif)

The walkthrough starts from an empty database and goes through: a valid import, sorting and
paging, re-uploading the same file, records that already exist, duplicate rows inside a file,
invalid cell data, missing columns, a non-Excel file, alternative header names
(`sku`, `NAME`, `Price`, `Qty` plus an extra `Notes` column) and a second valid batch.
Every file used is in [`sample-data/`](sample-data).

### Screenshots

| | |
|---|---|
| **Empty dashboard**<br>![Empty dashboard](docs/media/01-empty-dashboard.jpg) | **Valid file imported (46 rows)**<br>![Import success](docs/media/02-import-success.jpg) |
| **Sorted by unit price, paginated**<br>![Sorting](docs/media/03-sort-and-paginate.jpg) | **Same file uploaded again: blocked by its SHA-256 checksum**<br>![Duplicate file](docs/media/04-duplicate-file.jpg) |
| **Rows already in the database (exact match / same key with different values)**<br>![Existing records](docs/media/05-records-already-in-system.jpg) | **Duplicate rows inside one file**<br>![Duplicate rows](docs/media/06-duplicate-rows-in-file.jpg) |
| **Invalid cell values, reported per row and column**<br>![Invalid data](docs/media/07-invalid-cell-data.jpg) | **Missing or duplicated required columns**<br>![Missing columns](docs/media/08-missing-columns.jpg) |

---

## 1. Run it with Docker (recommended)

Prerequisites: Docker with the Compose plugin.

```bash
git clone https://github.com/MrSagarMH13/inventory-management.git
cd inventory-management
docker compose up --build -d
```

| What | URL |
|------|-----|
| Application (dashboard) | http://localhost:4200 |
| REST API | http://localhost:8080/api/v1 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Health | http://localhost:8080/actuator/health |

Then click **Import Data** and pick a file from [`sample-data/`](sample-data) (see §4).

```bash
docker compose logs -f backend   # follow backend logs (each line carries the request id)
docker compose down              # stop
docker compose down -v           # stop and wipe the database
```

Ports and credentials can be overridden with environment variables or a `.env` file:
`FRONTEND_PORT` (4200), `BACKEND_PORT` (8080), `DB_USERNAME`, `DB_PASSWORD`, `TZ` (UTC – the
time zone used to compute "today" for stock age).

## 2. Run locally without Docker

Prerequisites: JDK 25+, Maven 3.9+, Node 22.22+/24.15+.

```bash
# Backend with an in-memory H2 database (no PostgreSQL needed)
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=local      # http://localhost:8080

# ...or against a PostgreSQL of your own
DB_URL=jdbc:postgresql://localhost:5432/inventory DB_USERNAME=inventory DB_PASSWORD=inventory mvn spring-boot:run

# Frontend (second terminal) – dev server proxies /api to :8080
cd frontend
npm ci
npm start                                                  # http://localhost:4200
```

**Frontend live reload against the Docker backend.** Keep the database and backend in Docker and
run only Angular locally:

```bash
docker compose stop frontend          # frees port 4200
cd frontend
API_PROXY_TARGET=http://localhost:${BACKEND_PORT:-8080} npm start
```

`API_PROXY_TARGET` (see `frontend/proxy.conf.mjs`) is where the dev server forwards `/api`;
it defaults to `http://localhost:8080`.

## 3. Tests

```bash
cd backend  && mvn verify               # 180 JUnit 5 tests + JaCoCo report (target/site/jacoco)
cd frontend && npm test                 # 160 Vitest tests (headless, jsdom)
cd frontend && npm run test:coverage    # ~99% statement coverage report in coverage/
```

GitHub Actions (`.github/workflows/ci.yml`) runs both suites and the Docker build on every push / PR.

| Backend test | Covers |
|---|---|
| `CellConvertersTest`, `ExcelColumnTest`, `ProductRowTest` | type conversion of every cell kind, date formats, currency parsing, header matching |
| `PoiExcelParserTest` | real workbooks (.xlsx and .xls): column order, formulas, `#DIV/0!`, `#REF!`, unsupported functions, bad headers, empty/oversized/corrupt files |
| `ProductRowValidatorTest`, `DuplicateRecordDetectorTest`, `UploadedFileValidatorTest` | business rules, duplicates, magic bytes, file name sanitising |
| `ImportServiceImplTest`, `ProductServiceImplTest`, … | service orchestration with Mockito, sorting map, summary maths, race conditions |
| `ImportControllerTest`, `ProductControllerTest` (`@WebMvcTest`) | HTTP contract, status codes, uniform error body, CORS, request id |
| `ProductRepositoryTest` (`@DataJpaTest`) | Flyway schema, unique constraints, aggregate queries |
| `ImportFlowIntegrationTest` (`@SpringBootTest`) | end-to-end: import → page/sort → summary → re-upload / duplicate / invalid file |

Frontend tests cover the validation rules, the SheetJS-based file validator with generated
workbooks, interceptors, every shared component, API services, the signal store and the
dashboard page with real services and a faked HTTP backend.

## 4. Excel format

First sheet, first row = headers. Header matching is lenient: columns may be in any order,
case, spaces, `_`, `-` and `.` are ignored (`Product SKU` = `product_sku` = `ProductSKU` = `PRODUCT sku`),
common alternative names are accepted, and extra columns (e.g. `Notes`) are ignored. Only a
missing or duplicated required column is an error, and the message names it. A ready-made
template can be downloaded from the dashboard (**Download template**) or `GET /api/v1/imports/template`.

| Column | Also accepted as | Rules |
|---|---|---|
| Product SKU | SKU, Item SKU | required, letters/digits/`.`/`_`/`-`, max 50, stored upper-case |
| Product Name | Name, Item Name | required, max 255 |
| Category | Product Category | required, max 100 |
| Purchase Date | Date Purchased, Purchased On | date cell or text `yyyy-MM-dd`, `dd/MM/yyyy`, `dd-MM-yyyy`, `yyyy/MM/dd`, `dd-MMM-yyyy`, `dd MMM yyyy`; not in the future, not before 1900 |
| Unit Price | Price, Unit Cost, Price Per Unit | number > 0 (currency symbols / thousands separators allowed), rounded to 2 decimals |
| Quantity | Qty, Units | whole number 0 – 10,000,000 |

* **Product SKU + Purchase Date is unique** (DB constraint + pre-checks).
* Formulas are evaluated (Apache POI); formula errors are reported per cell.
* Max 5 MB and 10,000 data rows (configurable: `IMPORT_MAX_FILE_SIZE`, `IMPORT_MAX_ROWS`). Blank rows are ignored.
* **All-or-nothing**: if any row is invalid nothing is imported, and every problem is listed with row, column, value and reason.

Sample files in [`sample-data/`](sample-data):

| File | Expected result |
|---|---|
| `products-valid.xlsx` | imports 46 products (includes formulas and text dates/prices) |
| `products-valid-batch-2.xlsx` | imports 25 more products |
| `products-valid.xlsx` again | **rejected – file already processed** (checksum) |
| `products-existing-records.xlsx` (after the first import) | rejected – rows already exist / conflict with stored SKU+date |
| `products-duplicate-rows.xlsx` | rejected – exact duplicate row and same SKU+date with different values |
| `products-invalid-data.xlsx` | rejected – one error per row incl. `#DIV/0!` and `#REF!` formulas |
| `products-alternate-headers.xlsx` | imports 10 products – headers `sku`, `NAME`, `purchase_date`, `Price`, `Qty` plus an extra `Notes` column |
| `products-missing-columns.xlsx` | rejected – names the missing columns (Purchase Date, Unit Price, Quantity) and the duplicated Product SKU |
| `not-excel.csv` | rejected – not an Excel file |

## 5. How an import is protected

Validation runs on **both** sides with the same rules and error codes – the browser gives
instant feedback, the server is the authority.

```
Browser                                              Server (POST /api/v1/imports)
───────                                              ─────────────────────────────
1. extension, size, magic bytes                      1. presence, size, extension, magic bytes
2. headers, every cell, business rules (SheetJS)     2. SHA-256 checksum ─► 409 DUPLICATE_FILE
3. duplicate rows inside the file                    3. headers ─► 422 INVALID_EXCEL_FORMAT
4. SHA-256 in the browser ─► GET /imports/checksums  4. cells, formulas, rules ─► 422 EXCEL_VALIDATION_FAILED
   (already processed? stop, no upload)              5. duplicates in file + vs DB ─► 409 DUPLICATE_RECORD
5. upload                                            6. save batch + products in ONE transaction
                                                        (unique constraints guard concurrent uploads)
```

* **Duplicate file**: the SHA-256 of the file content is stored per successful import
  (unique column). Re-uploading the same file – even renamed – is refused with the original
  file name and import time. Failed imports are not recorded, so a fixed file can be uploaded.
* **Duplicate records**: `DUPLICATE_ROW` / `RECORD_EXISTS` when every column is equal,
  `DUPLICATE_KEY` / `KEY_CONFLICT` when SKU + Purchase Date match but other values differ.

## 6. API

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/v1/imports` | multipart `file` → `201` import result |
| `GET` | `/api/v1/imports` | 50 most recent imports |
| `GET` | `/api/v1/imports/checksums/{sha256}` | `{ processed, importBatch? }` |
| `GET` | `/api/v1/imports/template` | empty .xlsx template |
| `GET` | `/api/v1/products?page=0&size=10&sortBy=stockAgeDays&direction=desc` | page of products (size 1–100; sort: `sku, productName, category, purchaseDate, unitPrice, quantity, stockAgeDays`) |
| `GET` | `/api/v1/products/summary` | total products, total quantity, total inventory value, average stock age |

Every error has the same body:

```json
{
  "timestamp": "2026-12-22T12:50:11Z",
  "status": 422,
  "error": "Unprocessable Content",
  "code": "EXCEL_VALIDATION_FAILED",
  "message": "Found 2 error(s) in 2 row(s). Nothing was imported; fix the file and upload again.",
  "path": "/api/v1/imports",
  "requestId": "6f0c…",
  "details": [
    { "row": 11, "column": "Unit Price", "field": "unitPrice", "rejectedValue": "#FORMULA_ERROR",
      "code": "FORMULA_ERROR", "message": "Unit Price: Formula '=10/0' evaluates to an error #DIV/0!." }
  ],
  "totalErrors": 2
}
```

## 7. Architecture

```
backend/src/main/java/com/ablsoft/inventory
├── controller/        REST controllers + ApiPaths (all routes in one place)
├── service/           service interfaces (ImportService, ProductService, ExcelParser, ChecksumService, …)
│   └── impl/          implementations (ImportServiceImpl, PoiExcelParser, Sha256ChecksumService, …)
├── repository/        Spring Data JPA repositories + projections
├── entity/            JPA entities (Product, ImportBatch)
├── dto/               API request/response records, PageResponse, sort whitelist
├── mapper/            entity ⇄ DTO mapping
├── excel/             ExcelColumn (single source of the file layout), sealed cell model, converters
├── validation/        file, row (Bean Validation) and duplicate validators
├── exception/         ErrorCode catalogue + ApplicationException hierarchy
├── web/error/         GlobalExceptionHandler + ApiErrorResponse (uniform errors)
├── web/interceptor/   CorrelationIdFilter (X-Request-Id → MDC/logs/errors), RequestLoggingInterceptor
└── config/            typed properties, CORS/interceptors, Clock, OpenAPI

frontend/src/app
├── core/              config tokens, API endpoints, ApiError model + mapper,
│                      interceptors (request id, loading, uniform error), notification/loading services
├── shared/            reusable UI kit: data-table, paginator, stat-card, file-upload-button,
│                      error-details, toast-container, progress-bar, icon (single SVG icon set),
│                      cell-format pipe; design tokens in styles.scss
└── features/inventory
    ├── data-access/   ProductApiService, ImportApiService
    ├── excel/         excel-schema (mirror of ExcelColumn), validation rules, SheetJS validator, checksum
    ├── state/         InventoryStore (signals) – single source of truth for the page
    ├── components/    inventory-summary, product column definitions
    └── pages/         dashboard
```

Design choices worth noting:

* **Single point of change.** The file layout lives in `ExcelColumn` (backend) / `excel-schema.ts`
  (frontend); routes in `ApiPaths` / `API_ENDPOINTS`; error codes in `ErrorCode`; currency, locale
  and page sizes in `APP_SETTINGS`; colours and spacing in CSS variables in `styles.scss`. Table
  columns are declared data (`product-columns.ts`) rendered by the generic `<app-data-table>`.
* **Uniform error handling.** Backend: any `ApplicationException` subclass is rendered by one
  handler through one factory. Frontend: the error interceptor turns every failure into the same
  `ApiError` shape, toasts only infrastructure errors (network/5xx) and leaves business errors to
  `<app-error-details>`, which renders server and client validation identically.
* **Request correlation.** The Angular interceptor sends `X-Request-Id`; the backend filter puts it
  in the MDC (every log line), echoes it as a header and includes it in error bodies.
* **Stock age** = days between purchase date and today, computed in one place
  (`StockAgeCalculator`, injectable `Clock`). Sorting by stock age sorts by purchase date reversed, so
  it stays a database sort. Average stock age is weighted over all products.
* **Visual design.** Content first and deliberately plain: warm neutral palette, ink-black
  primary action, colour only where it means something (errors), one metrics strip instead of
  decorated cards, sentence-case headers, tabular numerals and one small line-icon set (no emoji).
* **Server-side paging and sorting** with a whitelist of sortable fields and deterministic tie-breakers.
* Flyway migrations with `ddl-auto=validate`; batched inserts via a pooled sequence.
* Modern Java: records, sealed interfaces, pattern-matching `switch` and `HexFormat`.
