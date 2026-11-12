<div align="center">

# 🌐 Azani ISP Management System

### Internet services and infrastructure management for learning institutions

![Java](https://img.shields.io/badge/Java-17%2B-f89820?style=for-the-badge&logo=openjdk&logoColor=white)
![Swing](https://img.shields.io/badge/UI-Java%20Swing-6f42c1?style=for-the-badge)
![MySQL](https://img.shields.io/badge/Database-MySQL-00758f?style=for-the-badge&logo=mysql&logoColor=white)
![Platform](https://img.shields.io/badge/Platform-Windows-0078d4?style=for-the-badge&logo=windows&logoColor=white)

</div>

---

## 📥 Download the application

<div align="center">

[![Get Azani ISP](https://img.shields.io/badge/⬇%20Download-Azani%20ISP%20for%20Windows-22a06b?style=for-the-badge&logo=github&logoColor=white)](https://github.com/muddy65/Azani_Inet/releases/download/v1.2/AzaniBilling-1.1.0.exe)

**Replace `YOUR_GITHUB_USERNAME/YOUR_REPOSITORY` in the button link with your GitHub account and repository.**

The button will open the **latest release**. Add your Windows installer to that release so visitors can download it.

</div>

---

## ✨ About the project

Azani ISP is a Java desktop application for managing internet subscriptions and infrastructure supplied to primary, junior, and senior schools, and colleges. It uses **Java Swing** for the interface and **MySQL** for institution, subscription, infrastructure, and payment records.

## 🚀 What it can do

- 🏫 Register institutions and contact people, including service tier and connectivity readiness.
- 🖥️ Record PC requirements, LAN node requirements, and associated costs.
- 🧾 Calculate registration, first-month, installation, PC, and LAN charges.
- 💳 Search for an institution, preview its monthly or overdue balance, and record full payments.
- ⏰ Apply a **15% overdue fine** after the billing month ends; disconnect unpaid accounts on the **10th of the following month**.
- 🔌 Apply a **KSh 1,000 reconnection fee** to disconnected accounts.
- ✅ Restore service after the complete outstanding balance is paid.
- ⚡ Apply a **10% discount** when an active institution upgrades to a higher bandwidth tier.
- 📊 View dashboard, defaulter, disconnection, infrastructure, category charge, registered institution, and institution service reports.

## 💰 Fees in the project specification

| Service | Price |
|---|---:|
| Registration | KSh 8,500 |
| Installation for a ready institution | KSh 10,000 |
| Each PC supplied by Azani | KSh 40,000 |
| 4 Mbps per month | KSh 1,200 |
| 10 Mbps per month | KSh 2,000 |
| 20 Mbps per month | KSh 3,500 |
| 25 Mbps per month | KSh 4,000 |
| 50 Mbps per month | KSh 7,000 |
| LAN nodes 2–10 | KSh 10,000 |
| LAN nodes 11–20 | KSh 20,000 |
| LAN nodes 21–40 | KSh 30,000 |
| LAN nodes 41–100 | KSh 40,000 |
| Overdue fine | 15% of the monthly charge |
| Reconnection after disconnection | KSh 1,000 |
| Bandwidth upgrade discount | 10% of the new tier's monthly price |

## 🧰 Requirements

- Windows for the PowerShell build script and optional Windows installer.
- JDK 17 or later. The build script locates Java tools through `JAVA_HOME` or `PATH`.
- MySQL 8.x or a compatible MySQL server.
- The dependency JARs supplied in `lib/` (`mysql-connector-j` and FlatLaf).

## 🗄️ Database setup

For a new database, run the setup script using a MySQL account allowed to create databases and tables:

```powershell
Get-Content -Raw .\sql\shema.sql | mysql --user=root --password
```

The script creates `azani_isp` and its tables without dropping existing databases or records.

For an existing Azani database, back it up, then apply the additive migration before starting the updated application:

```powershell
Get-Content -Raw .\sql\migrate_existing.sql | mysql --user=root --password
```

The migration preserves existing records and adds billing-period and infrastructure storage. Historical PC and LAN counts cannot be recovered from old combined hardware payments; those amounts appear under **Legacy Hardware** in reports.

## 🔐 Database connection settings

Copy `.env.example` to `.env` and set your connection details, or define the same variables in your operating system environment:

```text
DB_URL=jdbc:mysql://localhost:3306/azani_isp
DB_USER=your_mysql_user
DB_PASSWORD=your_mysql_password
```

Environment variables take precedence over `.env`. Keep `.env` private and do not put production credentials in source code. For a hosted MySQL server, use its JDBC URL and required TLS options in `DB_URL`.

## ▶️ Build and run

From the project root, compile the application and create a runnable JAR with its dependencies:

```powershell
powershell -ExecutionPolicy Bypass -File build.ps1
```

The script prints the generated JAR path under `build\release\app-input-*`. Run it after configuring the database:

```powershell
java -jar "build\release\app-input-<build-id>\AzaniBilling.jar"
```

To also create a Windows installer:

```powershell
powershell -ExecutionPolicy Bypass -File build.ps1 -Package
```

Installer output is written to a uniquely named directory under `build`. The script compiles in a temporary directory and leaves checked-in dependencies and resources untouched.

## 🧭 Main navigation and reports

- **Dashboard:** active institution count, current monthly revenue, lifetime collected revenue, overdue and disconnected counts, and active clients.
- **Registration:** institution/contact details, category, bandwidth, readiness, PC count, and LAN node count. Recalculate the bill after changing any registration details.
- **Payments & Billing:** review monthly, overdue, and reconnection charges. Only the complete balance is accepted. Active clients can use the upgrade calculator to select a higher tier.
- **Reports:**
  - Defaulters and their monthly charge and fine.
  - Disconnected clients and their complete balance.
  - Institution readiness, PC/LAN counts, item costs, installation charge, and total infrastructure cost.
  - Category totals for monthly charges, overdue fines, reconnection fees, and total due.
  - Registered institutions with contact and subscription details.
  - Per-institution service amounts, payments received, and current charges.

## 🗂️ Project layout

```text
src/com/azani/dao/        Database access and billing/report queries
src/com/azani/model/     Institution, subscription, payment, infrastructure data
src/com/azani/service/   Fee calculations and input validation
src/com/azani/ui/        Swing dashboard and panels
sql/shema.sql            Safe initial database setup
sql/migrate_existing.sql Additive update for existing databases
lib/                     MySQL Connector/J and FlatLaf dependencies
build.ps1                Compile, runnable JAR, optional Windows installer
error.md                 Static diagnosis and requirements comparison
final.md                 Implemented fixes and verification summary
```

## 🛠️ Troubleshooting

- **Database connection error:** check that MySQL is running, the schema or migration has been applied, and `DB_URL`, `DB_USER`, and `DB_PASSWORD` are correct.
- **Build cannot find Java:** install a JDK and set `JAVA_HOME` or add its `bin` directory to `PATH`.
- **Registration reports a duplicate:** institution names and contact emails must be unique.
- **Payment is rejected:** reselect the institution to refresh its preview, then process the complete current balance. Partial and extra payments are rejected.

---

<div align="center">

**Built with ☕ Java, 🐬 MySQL, and a focus on reliable ISP operations.**

</div>
