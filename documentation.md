# Azani ISP Developer Documentation

## Overview

Azani ISP is a Java Swing desktop application for managing internet subscriptions supplied to schools and other learning institutions. MySQL stores institution, subscription, infrastructure, and payment data.

The code is divided into four packages:

- `com.azani.ui` contains the main window and Swing panels.
- `com.azani.dao` contains JDBC queries and transaction handling.
- `com.azani.service` contains fee calculations and input validation.
- `com.azani.model` contains institution, subscription, payment, and infrastructure data objects.

## Requirements and project layout

- JDK 17 or later.
- MySQL 8 or a compatible server.
- MySQL Connector/J and FlatLaf libraries in `lib/`.
- Windows is required for the current `build.ps1` packaging script.

```text
src/com/azani/
  dao/       JDBC queries and transactions
  model/     Application data objects
  service/   Billing rules and validation
  ui/        Main window and Swing panels
sql/         Initial schema and existing-database migration
lib/         JDBC and Swing look-and-feel dependencies
```

The application entry point is `com.azani.ui.MainDashboard`. Icons are loaded from `src/com/azani/ui/icons/` as classpath resources.

## Configure and initialize MySQL

Copy `.env.example` to `.env` and provide a JDBC URL and MySQL credentials:

```text
DB_URL=jdbc:mysql://localhost:3306/azani_isp
DB_USER=your_mysql_user
DB_PASSWORD=your_mysql_password
```

Environment variables take precedence over `.env`. `DB_URL` defaults to `jdbc:mysql://localhost:3306/azani_isp`; `DB_USER` and `DB_PASSWORD` must be set. The `.env` file is ignored by Git. Do not store real credentials in Java source or commit them.

To create a new database, run from the repository root using a MySQL account allowed to create databases and tables:

```powershell
Get-Content -Raw .\sql\shema.sql | mysql --user=root --password
```

For an existing database created by an older version, back up the data and run the additive migration:

```powershell
Get-Content -Raw .\sql\migrate_existing.sql | mysql --user=root --password
```

The initial schema file is named `shema.sql` in this repository. Neither script should be run against production data without a current backup. The migration cannot reconstruct historic PC and LAN counts stored only as a combined payment; the reports retain those totals under legacy hardware where applicable.

## Database tables

| Table | Data |
|---|---|
| `institutions` | Name, category, primary contact, and registration date. Names and email addresses are unique. |
| `subscriptions` | One subscription per institution, bandwidth, monthly charge, status, billing period, fine, and reconnection fee. |
| `infrastructure` | Readiness, PC/LAN requirements, related costs, and installation fee. |
| `payments` | Payment type, amount, payment date, and optional billing period. |

Subscription, infrastructure, and payment records reference their institution. Deleting an institution cascades to these rows. Money columns use `DECIMAL(10,2)`.

## Billing rules

`BillingManager` centralizes fee constants and calculations.

### Monthly bandwidth prices

| Bandwidth | Monthly price |
|---:|---:|
| 4 Mbps | KSh 1,200 |
| 10 Mbps | KSh 2,000 |
| 20 Mbps | KSh 3,500 |
| 25 Mbps | KSh 4,000 |
| 50 Mbps | KSh 7,000 |

Other bandwidth tiers are rejected.

### Initial charges and infrastructure

- Registration fee: KSh 8,500.
- Ready institution installation fee: KSh 10,000.
- PC charge: KSh 40,000 per PC when the institution is not marked ready.
- LAN charge: 0 nodes costs KSh 0; 2-10 costs KSh 10,000; 11-20 costs KSh 20,000; 21-40 costs KSh 30,000; 41-100 costs KSh 40,000.
- A LAN node count of 1 or above 100 is invalid.
- The registration form sets PC/LAN requirements to zero for a ready institution. Otherwise, entered counts determine the relevant charges.

### Billing status and payments

- The overdue fine is 15% of the monthly charge.
- `InstitutionDAO.runAutomatedBillingEngine()` moves an active subscription to overdue after the end of the month following its stored billing period. It records the date when the subscription became overdue.
- The same method disconnects overdue subscriptions on its configured 10th-day rule and adds a KSh 1,000 reconnection fee.
- A payment must match the complete amount currently due. The payment transaction locks the subscription row, validates its status and amount, records the payment, and restores the subscription to active.
- Only active subscriptions can upgrade to a higher supported bandwidth tier. The new monthly price is discounted by 10%; the upgrade charge is recorded in the payment ledger.
- Monetary calculations are rounded to two decimal places using half-up rounding.

The billing engine is a DAO method, not a scheduled background service. `HomePanel` invokes it while loading dashboard data; deployments that do not open the dashboard need another explicit schedule or trigger.

## Application panels

### Dashboard

Shows active institution count, current monthly subscription revenue, lifetime recorded payments, overdue and disconnected counts, and active institutions. The charts show payment revenue by month for the latest six months and institutions by subscription status. Registration and payment flows request a dashboard refresh.

### Registration

Collects institution and contact details, service tier, readiness, and PC/LAN requirements. The DAO writes the institution, subscription, infrastructure record, and initial charge entries in a single transaction. Duplicate names and contact email addresses are prevented by database constraints.

Phone validation accepts Kenyan mobile numbers with 10 digits beginning `07` or `01`. Email validation uses a basic address pattern. LAN node count must be zero or between 2 and 100.

### Payments and billing

Searches for an institution and shows its billing details. Active accounts can pay an outstanding monthly bill; overdue and disconnected accounts must pay the full balance including fines and reconnection fees. Eligible active accounts can request a bandwidth upgrade.

### Reports

- **Defaulters:** overdue institution, monthly charge, and fine.
- **Disconnected:** monthly charge, fine, reconnection fee, and total due; supports permanent deletion of a selected disconnected institution.
- **Infrastructure:** readiness, PC/LAN counts, costs, and total infrastructure cost.
- **Category Charges:** grouped monthly charges, overdue fines, and reconnection fees, shown in a grouped bar chart and table.
- **Registered Institutions:** contact details, registration date, bandwidth, monthly cost, and status.
- **Institution Services:** initial fee and payment totals alongside current subscription charges.

Report queries run in a `SwingWorker`; update Swing components only from `done()` or another event-dispatch-thread callback. Other panel event handlers should follow the same rule for remote JDBC operations.

## Compile and run

Run from the repository root in PowerShell:

```powershell
New-Item -ItemType Directory -Force .\out | Out-Null
$javaFiles = Get-ChildItem .\src -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac -cp "lib/*" -d .\out $javaFiles
java -cp "out;lib/*;src" com.azani.ui.MainDashboard
```

The `src` directory is on the runtime classpath so the application can load its icon resources. A reachable MySQL database and valid `.env` values or environment variables are required for database-backed screens. For a packaged app, environment variables are the most reliable option; otherwise, place the private `.env` file in the application's working directory.

## Build script status

The checked-in `build.ps1` uses a fixed JDK installation path, uninstalls a detected application, removes several build directories, and proceeds to Windows installer packaging. Review those paths and cleanup actions before running it. The compile/run commands above avoid those packaging steps.

## Known implementation concerns

- Registration and billing panels currently make some JDBC calls from Swing event listeners. Slow database responses can block those interactions; move these operations into `SwingWorker` tasks and update components in `done()`.
- DAO methods that catch SQL exceptions and return empty collections or zero values can make a database failure look like a valid empty report. Prefer propagating errors to the UI or returning an explicit result type.
- The application has no connection pool or configurable query timeouts; remote MySQL latency can make sequential dashboard and report loads take time.
- Permanent institution deletion removes associated payment and infrastructure history because of the foreign-key cascade.

## Troubleshooting

| Symptom | Checks |
|---|---|
| Java command is missing | Install a JDK and add its `bin` directory to `PATH`. |
| Database connection fails | Check MySQL availability, JDBC URL, credentials, schema name, TLS requirements, and account permissions. |
| MySQL driver is missing | Include `lib/*` on both compile and runtime classpaths. |
| Duplicate name or email | Institution names and contact email addresses must be unique. |
| Phone, email, or LAN value is rejected | Follow the validation formats above. |
| Payment is rejected | Refresh the institution and submit the full amount currently due. |
| Icon is missing | Check that the expected icon file exists under `src/com/azani/ui/icons/` and is on the runtime classpath. |

## Source map

| File | Responsibility |
|---|---|
| `src/com/azani/ui/MainDashboard.java` | Main window, navigation, and panel wiring. |
| `src/com/azani/ui/Panels/HomePanel.java` | Dashboard summaries, charts, and active-institution table. |
| `src/com/azani/ui/Panels/RegisterPanel.java` | Registration form and initial charge preview. |
| `src/com/azani/ui/Panels/BillingPanel.java` | Billing search, payment, and upgrade controls. |
| `src/com/azani/ui/Panels/ReportsPanel.java` | Report tabs, tables, and category charges chart. |
| `src/com/azani/dao/DatabaseHelper.java` | JDBC configuration and connection creation. |
| `src/com/azani/dao/InstitutionDAO.java` | Institution persistence, reports, and status automation. |
| `src/com/azani/dao/PaymentDAO.java` | Payment and bandwidth upgrade transactions. |
| `src/com/azani/service/BillingManager.java` | Fee constants and calculations. |
| `src/com/azani/service/ValidationService.java` | Form validation rules. |
| `sql/shema.sql` | Initial schema. |
| `sql/migrate_existing.sql` | Migration for an existing schema. |
