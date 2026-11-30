# Azani ISP Management System

Azani ISP is a Java Swing desktop application for managing internet services provided to schools and other learning institutions. It stores institution, subscription, infrastructure, and payment records in MySQL.

## Features

- Register institutions, contacts, service tiers, and infrastructure requirements.
- Calculate registration, monthly subscription, installation, PC, and LAN charges.
- Search for institutions, review balances, record full payments, and upgrade active subscriptions.
- Apply overdue fines and disconnections using the billing rules in the application.
- Review dashboard summaries, including monthly revenue history and institution status charts.
- View reports for defaulters, disconnected institutions, infrastructure, category charges, registered institutions, and institution services.

## Requirements

- JDK 17 or later.
- MySQL 8 or a compatible server.
- MySQL Connector/J and FlatLaf JAR files in `lib/`.
- Windows is required for `build.ps1` and the optional Windows installer.

Check Java availability:

```powershell
java -version
javac -version
```

## Database setup

For a new database, run the schema script from the project root with a MySQL account allowed to create databases and tables:

```powershell
Get-Content -Raw .\sql\shema.sql | mysql --user=root --password
```

For an existing database created by an earlier version, back it up and apply the additive migration:

```powershell
Get-Content -Raw .\sql\migrate_existing.sql | mysql --user=root --password
```

The schema filename is `shema.sql` (the existing project spelling). The setup script does not drop tables or records. The migration adds billing period and infrastructure fields; it cannot recover historical PC and LAN counts from combined legacy charges.

## Database credentials

Copy `.env.example` to `.env` and set the connection values for your MySQL server:

```text
DB_URL=jdbc:mysql://localhost:3306/azani_isp
DB_USER=your_mysql_user
DB_PASSWORD=your_mysql_password
```

Environment variables override values from `.env`. The URL defaults to the local database shown above when `DB_URL` is omitted. `DB_USER` and `DB_PASSWORD` are required. Keep `.env` private; it is excluded by `.gitignore`.

## Compile and run

From the project root:

```powershell
New-Item -ItemType Directory -Force .\out | Out-Null
$javaFiles = Get-ChildItem .\src -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac -cp "lib/*" -d .\out $javaFiles
java -cp "out;lib/*;src" com.azani.ui.MainDashboard
```

MySQL must be reachable and the schema must be installed before using database-backed screens. When launching from a packaged application, set `DB_URL`, `DB_USER`, and `DB_PASSWORD` as environment variables, or make the private `.env` file available from the application's working directory.

## Build script

The checked-in `build.ps1` uses a machine-specific JDK path, checks for and uninstalls an existing application, deletes several build directories, and creates a Windows installer. Review its paths and cleanup behavior before running it. For a simple compile and run, use the commands above.

## Main source files

| Path | Responsibility |
|---|---|
| `src/com/azani/ui/MainDashboard.java` | Main window and navigation. |
| `src/com/azani/ui/Panels/HomePanel.java` | Dashboard summaries, charts, and recent institutions. |
| `src/com/azani/ui/Panels/RegisterPanel.java` | Institution registration form. |
| `src/com/azani/ui/Panels/BillingPanel.java` | Billing search, payment, and bandwidth upgrade interface. |
| `src/com/azani/ui/Panels/ReportsPanel.java` | Report tables, category charges chart, and disconnected-client deletion. |
| `src/com/azani/dao/DatabaseHelper.java` | JDBC connection configuration. |
| `src/com/azani/dao/InstitutionDAO.java` | Institution persistence, dashboard/report queries, and billing status updates. |
| `src/com/azani/dao/PaymentDAO.java` | Payment and bandwidth upgrade transactions. |
| `src/com/azani/service/BillingManager.java` | Fee rules and monetary calculations. |
| `src/com/azani/service/ValidationService.java` | Form input validation. |
| `sql/shema.sql` | New database schema. |
| `sql/migrate_existing.sql` | Migration for an existing database. |

See [documentation.md](documentation.md) for billing rules, screen details, and troubleshooting.
