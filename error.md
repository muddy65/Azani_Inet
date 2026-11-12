# Azani ISP Information System — Diagnosis

**Review date:** 12 November 2026  
**Scope:** Source, SQL schema, build/configuration, and the supplied project specification text file. This is a static review; the application and database were not run, and no application code was changed.

> This records the pre-fix diagnosis. Fixes made from this checklist are summarized in `final.md`.

## Executive summary

The reported payment issue has a concrete status-automation cause: overdue/disconnected payments are saved as `Overdue/Reconnection`, while the billing engine only looks for payments whose type is `Monthly Bill`. After payment marks the client `ACTIVE`, the next dashboard refresh can classify the same client as overdue again based on the older monthly-bill date, then disconnect them again on/after the 10th. The home panel also refreshes indirectly, which can leave the table stale until it is shown again. Separately, payment status is activated and fines are cleared for any amount passed to the DAO; the backend does not verify that the full displayed amount was collected.

There are also high-impact defects in reconnection charges and monthly status automation, plus database transaction, resource-cleanup, configuration, and input-validation risks. Findings below identify the affected files and relevant code locations.

## Findings

### 1. Paid defaulters can be marked overdue/disconnected again on dashboard refresh

**Severity: Critical — reported behavior**

For an overdue/disconnected client, `BillingPanel` sets `currentPaymentType` to `Overdue/Reconnection`. `PaymentDAO.processPayment()` stores that payment type and sets the subscription to `ACTIVE`. On the next dashboard load, `InstitutionDAO.runAutomatedBillingEngine()` computes `last_pay` using only rows with payment type `Monthly Bill`; it therefore ignores the just-recorded overdue/reconnection payment. If the previous monthly bill predates this month, the automation sets the client back to `OVERDUE`, and its day-of-month rule may immediately set it to `DISCONNECTED`. The dashboard's active-only table then excludes the client. The Billing panel also does not explicitly refresh the Home panel after success, so an already-open dashboard can appear stale until shown/refreshed.

**Affected files:**

- `src/com/azani/ui/Panels/BillingPanel.java` — selects `Overdue/Reconnection` for overdue/disconnected records (around lines 263–275); success handler (around lines 295–312)
- `src/com/azani/dao/PaymentDAO.java` — payment type insert and status update (around lines 43–65)
- `src/com/azani/dao/InstitutionDAO.java` — automated engine filters `Monthly Bill` only (around lines 271–300); active-only query (around lines 172–185)
- `src/com/azani/ui/Panels/HomePanel.java` — dashboard reload invokes billing engine (around lines 229–245)

### 2. Payment DAO reactivates and clears penalties without checking the amount due

**Severity: Medium — financial and service-state correctness**

`processPayment()` accepts an amount and does not compare it with the amount due. It inserts that amount, then unconditionally sets the subscription to `ACTIVE` and clears `fine_amount` and `reconnection_fee`. The current Swing amount field is read-only and populated from the previewed total, so an ordinary user cannot type a partial amount through this screen. However, the DAO has no full-payment guard; any other caller or a future editable payment flow could reactivate a defaulter/disconnected client and erase balances after an insufficient payment. The preview itself can also understate the total because of finding 3.

**Affected files:**

- `src/com/azani/dao/PaymentDAO.java` — `processPayment()` (around lines 43–68)
- `src/com/azani/ui/Panels/BillingPanel.java` — displayed amount and payment invocation (around lines 263–306)

### 3. Reconnection fee is not actually populated when a client is disconnected

**Severity: Critical — reconnection requirement not implemented end-to-end**

The schema has a `reconnection_fee` column and `BillingManager` defines a KSh 1,000 fee, but the automated disconnection SQL only changes `connection_status`. It never writes the fee into `reconnection_fee`. The billing preview adds the database value, which will normally remain zero, so the UI can omit the reconnection charge. The unconditional payment behavior in finding 2 also clears this column without enforcing collection.

**Affected files:**

- `src/com/azani/dao/InstitutionDAO.java` — `runAutomatedBillingEngine()` disconnection SQL (around lines 271–300)
- `src/com/azani/service/BillingManager.java` — `RECONNECTION_FEE` constant (around line 8)
- `src/com/azani/dao/PaymentDAO.java` — status/fee clearing and billing detail query (around lines 16–31, 48–50)
- `src/com/azani/ui/Panels/BillingPanel.java` — total calculation from database fields (around lines 263–285)
- `sql/shema.sql` — `reconnection_fee` column (around lines 27–30)

### 4. Disconnection timing does not enforce “10th day of the subsequent month”

**Severity: High — status automation**

The disconnection update applies to every `OVERDUE` subscription whenever `DAY(CURRENT_DATE) >= 10`. An account first marked overdue on or after the 10th can be disconnected immediately, without waiting until the 10th of the subsequent month. The SQL stores no billing-period/deadline date to distinguish which month’s bill is overdue.

**Affected files:**

- `src/com/azani/dao/InstitutionDAO.java` — `runAutomatedBillingEngine()` (around lines 271–300)

### 5. Registration can leave partial records after a database failure

**Severity: High — data integrity**

Institution, subscription, and initial payment rows are inserted using one connection but without a transaction. If a later insert fails, earlier inserts may remain even though the method reports failure. The registration UI can then be retried against an already-created institution, producing confusing duplicate/partial state.

**Affected files:**

- `src/com/azani/dao/InstitutionDAO.java` — `registerInstitution()` (around lines 60–115)
- `sql/shema.sql` — related institution, subscription, and payment tables (around lines 10–34)

### 6. Payment and bandwidth-upgrade writes are not atomic

**Severity: High — data integrity**

Payment insertion and subscription updates are separate statements with auto-commit behavior and no rollback. A payment row can be saved while status clearing fails. Similarly, an upgrade payment can be recorded even if the subscription update affects no rows; the upgrade method does not check the update count and can still return success.

**Affected files:**

- `src/com/azani/dao/PaymentDAO.java` — `processPayment()` and `upgradeBandwidth()` (around lines 43–106)

### 7. Database connection settings disagree with the checked-in environment configuration and documentation

**Severity: High — startup/deployment and credential handling**

`DatabaseHelper` uses hardcoded localhost database settings, while the root `.env` contains a cloud database URL and the README says the packaged application connects to Aiven. The Java code shown does not load `.env`, so changing that file will not change the connection. Database credentials are also present in project configuration/source; treat them as exposed and rotate them before any shared or production use.

**Affected files:**

- `src/com/azani/dao/DatabaseHelper.java` — hardcoded JDBC URL/user/password (around lines 14–16)
- `.env` — cloud connection values
- `README.md` — cloud-hosting and standalone-application claims (around lines 8–17, 52–61)
- `.gitignore` — malformed combined `*.jar# Ignore environment variables` line means `.env` is not listed as ignored (around line 8)

### 8. Dashboard query leaves JDBC resources open

**Severity: Medium — resource leak and long-running stability**

`InstitutionDAO.getRecentRegistrations()` opens a connection and prepared statement, returns only the `ResultSet`, and provides no way for the caller to close the statement or connection. `HomePanel` closes the result set but not the other resources. Repeated dashboard refreshes can accumulate open database resources.

**Affected files:**

- `src/com/azani/dao/InstitutionDAO.java` — `getRecentRegistrations()` (around lines 172–187)
- `src/com/azani/ui/Panels/HomePanel.java` — consumption of returned result set (around lines 251–268)

### 9. Input validation allows unsupported or invalid numeric values

**Severity: Medium — incorrect charges and runtime errors**

`ValidationService.isNumeric()` accepts any parseable double, including negative values and values that are inappropriate for integer bandwidth/PC/LAN counts. `BillingManager.getMonthlyBandwidthCost()` returns `0.00` for unsupported bandwidth. If these inputs reach registration or upgrade logic, the program can create a zero-cost subscription or fail while parsing a value. The service's phone validator exists, but its use across the registration flow should be confirmed.

**Affected files:**

- `src/com/azani/service/ValidationService.java` — generic numeric validation (around lines 13–21)
- `src/com/azani/service/BillingManager.java` — unsupported bandwidth fallback and hardware tier ranges (around lines 15–46)
- `src/com/azani/ui/Panels/RegisterPanel.java` — registration input handling (around lines 260–295, 380–395)
- `src/com/azani/ui/Panels/BillingPanel.java` — selected tier/payment parsing (around lines 295–306, 337–361)

### 10. Build script depends on a machine-specific JDK installation

**Severity: Medium — build portability**

`build.ps1` invokes `javac`, `jar`, and `jpackage` from a fixed JDK 27 installation path. It will fail on machines with a different JDK version or installation path, even if Java tools are otherwise available.

**Affected files:**

- `build.ps1` — hardcoded tool paths (around lines 20, 25, 28, 39, 47)

### 11. Infrastructure requirements are calculated but not saved as institution data

**Severity: High — specification gap and reporting limitation**

The `Infrastructure` model contains readiness, PC count, and LAN node count, but the registration flow does not persist those fields. `RegisterPanel` passes only calculated installation/hardware charges to `InstitutionDAO.registerInstitution()`. In the SQL schema, `infrastructure` is dropped but never created. The infrastructure report reconstructs paid amounts from payment rows, so it cannot report what equipment an institution needed or its readiness state.

**Affected files:**

- `src/com/azani/model/Infrastructure.java`
- `src/com/azani/ui/Panels/RegisterPanel.java` — computes counts/costs but submits only fees
- `src/com/azani/dao/InstitutionDAO.java` — registration and infrastructure report
- `sql/shema.sql` — drops `infrastructure` without creating it
- `src/com/azani/ui/Panels/ReportsPanel.java` — infrastructure report shows spend totals only

### 12. Required institution-level and category-level financial reports are missing

**Severity: High — required calculations/reports absent**

The category revenue query sums historical payment amounts by category. It does not compute each category's current monthly charges, outstanding overdue fines, and reconnection fees as separate amounts. There is also no report that aggregates each service by institution and sorts those amounts by institution. The infrastructure report groups fee spending by institution but has no combined total installation cost and does not retain PC/LAN item quantities or individual costs. The disconnected report's total due is monthly cost plus fine and omits reconnection fee.

**Affected files:**

- `src/com/azani/dao/InstitutionDAO.java` — category revenue, infrastructure, and disconnected report queries
- `src/com/azani/ui/Panels/ReportsPanel.java` — available report tables and displayed fields
- `src/com/azani/model/Infrastructure.java` and `sql/shema.sql` — no persisted per-institution service quantities/charges

### 13. The registered-institutions report is only a partial contact directory

**Severity: Medium — required report incomplete**

The contacts directory query returns name and contact-person fields, while the dashboard table includes category, bandwidth, and status only for active subscriptions. Neither provides a full registered-institutions report combining registration/contact details with service and status information as a single report.

**Affected files:**

- `src/com/azani/dao/InstitutionDAO.java` — contacts directory and active-only query
- `src/com/azani/ui/Panels/ReportsPanel.java` — contacts table columns
- `src/com/azani/ui/Panels/HomePanel.java` — active-only dashboard table

## Requirements qualification checklist

Compared against `AZANI INTERNET SERVICE PROVIDER INFORMATION SYSTEM.txt` supplied by the user. “Meets” means the requested behavior is represented in the reviewed code; “Partly meets” means a related feature exists but is incomplete or fails an important condition; “Does not meet” means the required output/behavior is absent or materially wrong.

| Spec requirement | Result | Evidence and remaining gap | Affected files |
|---|---|---|---|
| Register institutions and contact-person details | **Meets, with data-integrity risk** | Registration stores institution name/category and contact name, phone, email. Multi-row registration writes are not transactional (finding 5). | `src/com/azani/ui/Panels/RegisterPanel.java`, `src/com/azani/dao/InstitutionDAO.java`, `sql/shema.sql` |
| Capture registration fees | **Meets, with data-integrity risk** | KSh 8,500 is defined and inserted as a payment during registration; partial registration failures can leave inconsistent records (finding 5). | `src/com/azani/service/BillingManager.java`, `src/com/azani/dao/InstitutionDAO.java`, `sql/shema.sql` |
| Capture installation fees | **Partly meets** | Ready institutions can have the KSh 10,000 fee calculated and recorded. There is no separate fee field or reliable report of each institution's total installation cost; transaction risk also applies (findings 5, 12). | `src/com/azani/ui/Panels/RegisterPanel.java`, `src/com/azani/dao/InstitutionDAO.java`, `src/com/azani/dao/InstitutionDAO.java` (`getInfrastructureReport()`), `sql/shema.sql` |
| Capture monthly payments | **Partly meets** | Monthly/overdue payment entries are recorded, but overdue/reconnection payment type is ignored by the monthly-billing automation (finding 1). DAO writes are not atomic and do not independently enforce full payment (findings 2, 6). | `src/com/azani/ui/Panels/BillingPanel.java`, `src/com/azani/dao/PaymentDAO.java`, `src/com/azani/dao/InstitutionDAO.java` |
| Generate a list of registered institutions | **Partly meets** | The contacts directory lists all institutions but only name/contact fields; dashboard table lists active institutions only. There is no full registered-institutions report with all requested service/status details. | `src/com/azani/dao/InstitutionDAO.java` (`getContactsDirectory()`, `getRecentRegistrations()`), `src/com/azani/ui/Panels/ReportsPanel.java`, `src/com/azani/ui/Panels/HomePanel.java` |
| Generate a list of defaulters | **Meets, with status-automation defect** | An overdue report exists. The billing engine can misclassify paid clients because it only considers `Monthly Bill` payment types (finding 1). | `src/com/azani/dao/InstitutionDAO.java`, `src/com/azani/ui/Panels/ReportsPanel.java`, `src/com/azani/dao/PaymentDAO.java`, `src/com/azani/ui/Panels/BillingPanel.java` |
| Generate a list of institutions with disconnection issues | **Meets, with status/amount defects** | A disconnected report exists, but clients may be disconnected too early (finding 4), and its displayed total due omits the reconnection fee because that fee is not set (finding 3). | `src/com/azani/dao/InstitutionDAO.java`, `src/com/azani/ui/Panels/ReportsPanel.java`, `src/com/azani/dao/PaymentDAO.java` |
| Generate infrastructure requirements for each institution | **Does not meet** | `getInfrastructureReport()` infers hardware/installation spending from payment types. It does not store or report PC count, LAN node count, readiness, or each requirement per institution. The schema drops an `infrastructure` table but never creates it. | `src/com/azani/dao/InstitutionDAO.java`, `src/com/azani/model/Infrastructure.java`, `sql/shema.sql`, `src/com/azani/ui/Panels/ReportsPanel.java`, `src/com/azani/ui/Panels/RegisterPanel.java` |
| Compute total installation cost for each institution | **Partly meets** | Registration computes installation/hardware charges, and infrastructure report shows installation and hardware spending in separate columns. It does not provide a combined total installation cost for each institution. | `src/com/azani/ui/Panels/RegisterPanel.java`, `src/com/azani/dao/InstitutionDAO.java` (`getInfrastructureReport()`), `src/com/azani/ui/Panels/ReportsPanel.java` |
| Compute PC and LAN costs for institutions buying multiple services | **Partly meets** | PC unit cost and LAN node price tiers are calculated. The resulting hardware/LAN amount is recorded as one combined payment, so counts and separate service costs are not retained for later reporting. | `src/com/azani/service/BillingManager.java`, `src/com/azani/ui/Panels/RegisterPanel.java`, `src/com/azani/dao/InstitutionDAO.java`, `sql/shema.sql` |
| Compute monthly charges for upgraded bandwidth | **Partly meets** | The 10% discount is calculated and the upgraded monthly price is stored on the subscription. There is no dedicated report showing the upgraded monthly charge per institution, and DAO updates are not atomic (finding 6). | `src/com/azani/service/BillingManager.java`, `src/com/azani/ui/Panels/BillingPanel.java`, `src/com/azani/dao/PaymentDAO.java`, `src/com/azani/dao/InstitutionDAO.java`, `src/com/azani/ui/Panels/ReportsPanel.java` |
| Compute monthly charge, overdue fine, and reconnection fee by institution category | **Does not meet** | Category revenue report sums recorded payments by category; it does not calculate current monthly charges, outstanding fines, and reconnection fees as separate category totals. Reconnection fees are also not populated on disconnect (finding 3). | `src/com/azani/dao/InstitutionDAO.java` (`getCategoryRevenueReport()`), `src/com/azani/ui/Panels/ReportsPanel.java`, `src/com/azani/dao/InstitutionDAO.java` (`runAutomatedBillingEngine()`), `sql/shema.sql` |
| Aggregate each service amount, grouped/sorted by institution | **Does not meet** | Existing reports aggregate revenue by category or infrastructure payment type, not each service amount grouped and sorted per institution. | `src/com/azani/dao/InstitutionDAO.java`, `src/com/azani/ui/Panels/ReportsPanel.java`, `sql/shema.sql` |
| Generate appropriate reports | **Partly meets** | Defaulters, disconnected, infrastructure-spend, category-revenue, and contact-directory views exist. Several requested computations/details are absent as described above; dashboard result resources are also leaked (finding 8). | `src/com/azani/dao/InstitutionDAO.java`, `src/com/azani/ui/Panels/ReportsPanel.java`, `src/com/azani/ui/Panels/HomePanel.java` |

**Overall:** the project has working building blocks for registration, fee calculation, payment entry, status lists, and several reports. It does **not fully meet** the specification: infrastructure quantities are not persisted, key per-institution/category calculations are missing, and billing/reconnection automation has correctness gaps.

## Files reviewed

Application source under `src/com/azani/`, `sql/shema.sql`, `README.md`, `build.ps1`, `.env`, and `.gitignore` were reviewed. Dependency archives and generated/vendor contents under `lib/`, `com/`, `jar_contents/`, `out/`, `build/`, and `app_input/` were not audited as application source.

## Review limitations and working-tree note

- This is static diagnosis only; no code was changed and no tests or live database checks were run.
- The supplied `.txt` requirements were read and compared above; the earlier PDF copy was not used for this comparison.
- `src/com/azani/dao/DatabaseHelper.java` had a pre-existing working-tree modification when the review began. It was preserved.
