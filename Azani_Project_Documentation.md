# Azani ISP Management System

## Complete Project Documentation

**Project:** Azani ISP Management System  
**Application type:** Java Swing desktop application  
**Database:** MySQL 8 or compatible  
**Primary users:** ISP staff managing institutional internet subscriptions  
**Currency used by billing rules:** Kenyan shillings (KSh)

---

## 1. Project overview

Azani is a desktop management system for an internet service provider that serves schools and other learning institutions. Staff use its graphical interface to register institutions, assign a supported bandwidth tier, record infrastructure requirements, manage recurring bills and payments, and review operational reports. MySQL stores institution, subscription, infrastructure, and payment data.

The application is organized into four Java packages:

| Package | Purpose |
|---|---|
| `com.azani.ui` | Main Swing window, navigation, dashboard, forms, billing, and reports. |
| `com.azani.dao` | JDBC connection setup, SQL queries, persistence, and transaction handling. |
| `com.azani.service` | Billing calculations and input validation. |
| `com.azani.model` | Simple Java data objects for institutions, subscriptions, payments, and infrastructure. |

The application entry point is `com.azani.ui.MainDashboard`. The database is required for normal operation; the project does not include an offline data store.

## 2. Capabilities

- Register an institution with contact information, service tier, and infrastructure details.
- Calculate initial registration, installation, PC, and LAN charges.
- Search for an institution and inspect its account and billing status.
- Record monthly, overdue, and reconnection payments.
- Upgrade an active subscription to a supported higher bandwidth tier.
- Apply overdue and disconnection status changes through the billing engine.
- Review dashboard totals, monthly revenue history, and active institutions.
- View defaulter, disconnected, infrastructure, category charge, institution directory, and institution service reports.
- Permanently delete a disconnected institution from the reports screen.

## 3. Technology and requirements

- JDK 17 or later is the documented baseline. The checked-in packaging script currently points to a machine-specific JDK 27 installation and must be adjusted for another machine.
- MySQL 8 or a compatible MySQL server.
- MySQL Connector/J and FlatLaf JARs in `lib/` (the repository currently contains `mysql-connector-j.jar` and `flatlaf-3.7.2.jar`).
- Windows PowerShell for `build.ps1` and Windows installer packaging.
- Runtime access to the MySQL server and the configured database credentials.

## 4. Repository map

```text
Azani_Inet/
  src/com/azani/
    dao/             DatabaseHelper, InstitutionDAO, PaymentDAO
    model/           Institution, ServicePackage, PaymentRecord, Infrastructure
    service/         BillingManager, ValidationService
    ui/              MainDashboard
      Panels/        HomePanel, RegisterPanel, BillingPanel, ReportsPanel
      icons/         PNG icons used by the interface
  sql/
    shema.sql        Initial database and table definitions (filename as checked in)
    migrate_existing.sql  Additive migration for an existing database
  lib/               JDBC driver and FlatLaf dependencies
  build.ps1          Windows executable and installer packaging script
  build/             Installer output directory (generated)
  out/               Compiled classes (generated)
  app_input/         Packaged application staging (generated)
  jar_contents/      Fat JAR staging directory (generated)
  README.md          Quick start and build overview
  documentation.md   Developer notes and billing behavior
```

The generated output folders and any local configuration files should not be treated as source. Icons are loaded from `src/com/azani/ui/icons/`; include that directory on the runtime classpath when launching from compiled classes.

## 5. Setup and configuration

### 5.1 Configure the database

Create a database user with the permissions needed by the application. The default JDBC URL is `jdbc:mysql://localhost:3306/azani_isp`. Connection settings are read from process environment variables first and then from a `.env` file in the current working directory. Environment variables override `.env` values.

```text
DB_URL=jdbc:mysql://localhost:3306/azani_isp
DB_USER=your_mysql_user
DB_PASSWORD=your_mysql_password
```

Set `DB_USER` and `DB_PASSWORD` explicitly in the deployment environment. Do not put production credentials in source control. The connection helper contains fallback credential values in source; remove or replace those defaults before deployment and rotate any credentials that may have been used outside a local development database. Keep the actual `.env` private.

The project does not currently include an `.env.example` file. Create `.env` locally or configure the three environment variables in the process that launches the application. The `.env` parser supports simple `KEY=value` entries, ignores blank and comment lines, and strips matching single or double quotes around a value.

### 5.2 Initialize a new database

From the repository root, using a MySQL account allowed to create the database and tables:

```powershell
Get-Content -Raw .\sql\shema.sql | mysql --user=root --password
```

The script creates `azani_isp` using `utf8mb4` and creates the four application tables if they do not already exist. It does not drop existing data. The checked-in schema filename is spelled `shema.sql`.

### 5.3 Upgrade an existing database

Back up the database first, then apply the migration:

```powershell
Get-Content -Raw .\sql\migrate_existing.sql | mysql --user=root --password
```

The migration adds billing period fields, creates the infrastructure table if needed, derives billing periods from prior payments or registration dates, initializes missing infrastructure rows, and fills known disconnected-account fees. It cannot reconstruct historic PC and LAN counts from a legacy combined hardware payment; those amounts are preserved as `legacy_hardware_cost`.

## 6. Build and launch

### 6.1 Compile and run from source

Run in PowerShell from the repository root:

```powershell
New-Item -ItemType Directory -Force .\out | Out-Null
$javaFiles = Get-ChildItem .\src -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac -cp "lib/*" -d .\out $javaFiles
java -cp "out;lib/*;src" com.azani.ui.MainDashboard
```

Before launching, make sure MySQL is running, the schema is installed, and database settings are available to the process. Start the application with the repository root as the working directory so `.env` can be found.

### 6.2 Package a Windows installer

`build.ps1` compiles sources, extracts MySQL Connector/J and FlatLaf into a staging directory, adds compiled classes and icons, creates `app_input/AzaniBilling.jar`, and calls `jpackage` to create a Windows EXE installer in `build/`. It uses `logo.ico` where available.

The script currently contains a fixed JDK path (`C:\Program Files\Java\jdk-27.0.1.1`) and performs system and filesystem changes: it attempts to uninstall matching installed software and removes `jar_contents`, `out`, and `app_input` before rebuilding. Review and adapt the script for the target machine before running it. It also requires a working `jpackage` installation and Windows packaging support. The installer does not bundle a MySQL server or database credentials.

## 7. Application workflow

### 7.1 Dashboard

`HomePanel` presents institution and billing summaries, including active institution count, current monthly subscription revenue, lifetime recorded payments, overdue and disconnected account counts, recent registrations, a six-month revenue view, and a status chart. Dashboard loading invokes the automated billing engine before loading its data, so opening the dashboard can change subscription statuses when billing dates qualify.

### 7.2 Institution registration

`RegisterPanel` collects institution name and category, contact person, Kenyan phone, email, bandwidth, readiness, PC count, and LAN node count. On submission, `InstitutionDAO.registerInstitution` creates the institution, subscription, infrastructure record, and initial payment entries in one database transaction. Duplicate institution names and contact emails are rejected by database uniqueness constraints.

Phone numbers must be ten digits and begin with `07` or `01`. Email uses a basic address format check. PC count must be a non-negative integer. LAN nodes must be zero or between 2 and 100. A ready institution has zero required PCs/LAN in the registration flow and is charged the ready installation fee.

### 7.3 Billing and payments

`BillingPanel` searches for an institution and displays its service and billing details. A payment is accepted only when it matches the current total due. The payment DAO locks the subscription row and performs payment insertion and subscription update in a transaction. Successful payment clears applicable fine/reconnection values, returns the subscription to active, and updates the billing period.

Active accounts can upgrade to a higher supported bandwidth tier. The upgrade is recorded in the payment ledger and the new monthly price uses the upgrade discount. The code should be treated as the authority for eligibility and amount checks.

### 7.4 Reports

`ReportsPanel` loads report data in a `SwingWorker` and provides:

| Report | Information shown |
|---|---|
| Defaulters | Institution, category, monthly charge, and overdue fine. |
| Disconnected | Monthly charge, fine, reconnection fee, and total due. Includes permanent deletion. |
| Infrastructure | Readiness, PC/LAN requirements and costs, legacy hardware, installation, and total infrastructure cost. |
| Category Charges | Monthly charges, overdue fines, reconnection fees, and total due by category, with a grouped chart. |
| Registered Institutions | Contact, registration date, bandwidth, monthly cost, and connection status. |
| Institution Services | Initial charge categories, payments received, current monthly charge, fine, reconnection fee, and current/initial total. |

Deleting a disconnected institution is permanent. The foreign keys cascade deletion to its subscription, infrastructure, and payment rows, removing the associated history as well.

## 8. Billing rules

### 8.1 Monthly bandwidth prices

| Bandwidth | Standard monthly price |
|---:|---:|
| 4 Mbps | KSh 1,200 |
| 10 Mbps | KSh 2,000 |
| 20 Mbps | KSh 3,500 |
| 25 Mbps | KSh 4,000 |
| 50 Mbps | KSh 7,000 |

Other tiers are unsupported by `BillingManager`.

### 8.2 Initial and infrastructure charges

| Charge | Rule |
|---|---|
| Registration | KSh 8,500 per registered institution. |
| Ready installation | KSh 10,000 for an institution marked ready. |
| PC | KSh 40,000 per required PC. |
| LAN nodes 0 | KSh 0. |
| LAN nodes 2–10 | KSh 10,000. |
| LAN nodes 11–20 | KSh 20,000. |
| LAN nodes 21–40 | KSh 30,000. |
| LAN nodes 41–100 | KSh 40,000. |

PC counts cannot be negative. LAN counts must be zero or 2–100; one node is invalid. A non-ready institution's entered PC/LAN requirements determine the respective charges. Monetary values are rounded to two decimal places using half-up rounding.

### 8.3 Recurring billing, overdue, and disconnection

- The overdue fine is 15% of the monthly charge.
- The billing engine moves active subscriptions to overdue after the last day of the month following their stored billing period.
- An overdue subscription is disconnected when the engine runs on or after the configured date derived from the billing period (the SQL rule is the 10th day of the second month after the billing period).
- Disconnection adds a KSh 1,000 reconnection fee.
- The billing engine is a DAO method, not an independent scheduled service. Dashboard loading calls it; if the dashboard is not opened, no automatic run is guaranteed.
- A payment must equal the full amount currently due. Payments are transactional and update the subscription billing period to the current month.

### 8.4 Upgrade pricing

Supported upgrade price is calculated as 90% of the standard monthly price for the selected new tier (a 10% discount). Only active subscriptions are eligible, and the selected tier must be higher than the current one. Refer to the billing UI/DAO checks when operating because the recorded upgrade amount and effective monthly cost are validated in application code.

## 9. Database reference

All tables use InnoDB. Monetary fields use `DECIMAL(10,2)`. Institution-owned rows use foreign keys with `ON DELETE CASCADE`.

| Table | Main fields and role |
|---|---|
| `institutions` | `institution_id`, unique `name`, category, contact name/phone/email, registration date. Email is unique. |
| `subscriptions` | One row per institution; bandwidth, monthly cost, fine, reconnection fee, status, billing period, and overdue date. |
| `infrastructure` | One row per institution; readiness, PC/LAN counts and costs, legacy hardware cost, installation fee. |
| `payments` | Payment ledger with type, amount, date, and optional billing period; indexed by institution/type and billing period. |

Connection status values used in application logic are `ACTIVE`, `OVERDUE`, and `DISCONNECTED`. Payment types are descriptive strings written by the application (for example, monthly bill, overdue/reconnection, and upgrade payments); use the DAO implementation as the canonical list when querying or integrating.

## 10. Source file reference

| File | Responsibility |
|---|---|
| `src/com/azani/ui/MainDashboard.java` | Creates the main window and wires screen navigation. |
| `src/com/azani/ui/Panels/HomePanel.java` | Dashboard cards, charts, recent registrations, and refresh. |
| `src/com/azani/ui/Panels/RegisterPanel.java` | Registration form, validation, and initial charge preview. |
| `src/com/azani/ui/Panels/BillingPanel.java` | Institution lookup, bill/payment flow, and bandwidth upgrades. |
| `src/com/azani/ui/Panels/ReportsPanel.java` | Report tabs, tables, chart, and disconnected-client deletion. |
| `src/com/azani/dao/DatabaseHelper.java` | Reads connection settings and creates MySQL JDBC connections. |
| `src/com/azani/dao/InstitutionDAO.java` | Institution registration/search, dashboard and report queries, deletion, and automated billing. |
| `src/com/azani/dao/PaymentDAO.java` | Billing lookup, payment processing, and bandwidth upgrade transactions. |
| `src/com/azani/service/BillingManager.java` | Supported tiers and fee calculations. |
| `src/com/azani/service/ValidationService.java` | Phone, email, numeric, and infrastructure input validation. |
| `src/com/azani/model/Institution.java` | Institution contact data object. |
| `src/com/azani/model/ServicePackage.java` | Subscription data object. |
| `src/com/azani/model/PaymentRecord.java` | Payment data object. |
| `src/com/azani/model/Infrastructure.java` | Infrastructure data object. |
| `sql/shema.sql` | New database schema. |
| `sql/migrate_existing.sql` | Additive existing-database migration. |

## 11. Operations, data safety, and troubleshooting

| Problem | Checks and action |
|---|---|
| `java` or `javac` is not found | Install a JDK and add its `bin` directory to `PATH`; confirm with `java -version` and `javac -version`. |
| MySQL connection fails | Confirm server availability, JDBC URL, user permissions, database name, credentials, and working directory for `.env`. |
| Driver class missing | Include `lib/*` on both compile and runtime classpaths. |
| Duplicate institution rejected | Check for an existing name or contact email; both are unique. |
| Phone, email, or LAN input rejected | Follow the formats and ranges in section 7.2. |
| Payment rejected | Refresh the account details and submit the full current balance due. |
| Icons are missing | Confirm `src` is on the runtime classpath or icons are packaged at `com/azani/ui/icons/`. |
| Billing status did not change | Open the dashboard to invoke the billing engine or arrange an explicit external trigger. The application has no scheduler. |
| Existing legacy infrastructure totals differ | Review `legacy_hardware_cost`; old combined payments cannot be decomposed into PC and LAN counts. |

Back up MySQL before applying migrations or deleting records. Limit access to production credentials. Permanent deletion from the disconnected report also deletes payment history via cascading foreign keys.

## 12. Implementation notes and limitations

- The reports panel performs data reads in a `SwingWorker`; the registration and billing workflows include database interactions in UI actions and may feel blocked when MySQL is slow.
- Some DAO methods return empty collections or zero-like values after SQL errors. An empty report can therefore represent a database problem rather than a genuinely empty result set; inspect application output and database connectivity when results look unexpected.
- The project does not configure a connection pool or query timeouts.
- Billing transitions happen only when `runAutomatedBillingEngine()` is invoked; there is no built-in timer, service, or operating-system task.
- The schema supports one subscription and one infrastructure row per institution.
- Permanent institution deletion removes related payment and infrastructure history.
- The packaging script is Windows-specific, machine-specific, and performs cleanup/uninstall actions. The simple compile/run process is independent of installer packaging.

## 13. Change and maintenance guidance

- Keep fee rules in `BillingManager` and ensure UI previews and DAO transaction checks use the same values.
- Keep SQL schema changes and upgrade migration aligned. Back up real data before migration.
- Preserve payment ledger entries as historical records; avoid editing old payment amounts to represent current balances.
- Run potentially slow JDBC work outside Swing's event dispatch thread and update UI components on that thread.
- Do not commit `.env`, database exports, or production credentials.
- Verify the source map and billing behavior against the code whenever the application changes; this guide describes the checked-in project state.

## 14. Related files

- `README.md` — quick start and build commands.
- `documentation.md` — existing developer documentation.
- `optimization.md` — optimization notes.
- `error.md` and `final.md` — project notes retained in the repository.

