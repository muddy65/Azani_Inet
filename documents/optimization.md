# Application responsiveness optimization

## What changed

- Moved report loading, billing search and lookups, payment and upgrade writes, registration checks and writes, and disconnected client deletion into `SwingWorker` background tasks. Swing components are still updated on the event dispatch thread.
- Reports now load only the selected report, load the first time a report tab is opened, and reuse loaded results until refreshed or invalidated after a registration or payment change. Opening Reports no longer queries all six reports during panel construction and again on the first click.
- Added a short debounce to billing search and ignore stale results when a newer search or selection has started. Name search now uses a prefix match so the existing name index can help the database find matches.
- Replaced the Institution Services report's repeated per-institution payment subqueries with one grouped payment aggregation joined to institutions.
- Combined dashboard counts and revenue totals into one database query. Dashboard refreshes no longer repeat the automated billing update multiple times in one day or start overlapping refresh workers.
- Replaced dashboard and report table rows in a single model update to reduce repeated Swing table notifications and repaint work.
- Added the `(connection_status, billing_period)` subscription index to the new database schema and the existing-database migration. It supports status-filtered reports and billing lookups.
- Added temporary loading states and disabled the triggering action while its background database write or report refresh is running.

## Files touched

- `src/com/azani/ui/MainDashboard.java` — report navigation now triggers lazy loading; data changes invalidate cached reports.
- `src/com/azani/ui/Panels/ReportsPanel.java` — asynchronous, selected-tab report loads; batch table updates; asynchronous deletion.
- `src/com/azani/ui/Panels/BillingPanel.java` — debounced background search and background billing detail, payment, and upgrade operations.
- `src/com/azani/ui/Panels/RegisterPanel.java` — background duplicate checks and registration save.
- `src/com/azani/ui/Panels/HomePanel.java` — dashboard refresh overlap guard, daily billing-engine guard, combined totals, and batch table update.
- `src/com/azani/dao/InstitutionDAO.java` — combined dashboard summary query and grouped Institution Services payment aggregation; prefix search parameter.
- `sql/shema.sql` — index for newly created databases.
- `sql/migrate_existing.sql` — idempotent index creation for an existing database.

## Expected effect

Database connection and query waits no longer hold up Swing's event thread. The Reports click can switch pages and continue accepting input while its selected report loads. Billing typing no longer issues a synchronous query for every keystroke, and registration, payments, upgrades, and deletion no longer block the window while waiting for the hosted database. Lazy report loading and fewer repeated aggregates reduce database work, while combined dashboard totals reduce sequential round trips.

The visible layout, colors, fonts, sizing, and component arrangement were left as they were. The only UI changes are transient loading text and disabling an action while its request is running.

## Database update and verification

For an existing database, run `sql/migrate_existing.sql` once to add the new subscription index. New databases receive the index from `sql/shema.sql`.

Compiled all Java source files with `javac` successfully. No database queries were run against the configured hosted database, so actual query timing and index use were not measured here.
