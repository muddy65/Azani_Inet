-- Synthetic demo records for the Azani ISP overdue and disconnected reports.
-- These institution and contact identities are fictional and are not statements about real schools or people.
-- Safe to rerun: demo institutions are inserted once; their demo subscription/infrastructure rows are refreshed.
USE azani_isp;

CREATE TEMPORARY TABLE seed_demo_accounts (
    name VARCHAR(150) PRIMARY KEY,
    category VARCHAR(50) NOT NULL,
    contact_name VARCHAR(100) NOT NULL,
    contact_phone VARCHAR(20) NOT NULL,
    contact_email VARCHAR(100) NOT NULL,
    registration_date DATE NOT NULL,
    bandwidth_mbps INT NOT NULL,
    monthly_cost DECIMAL(10,2) NOT NULL,
    fine_amount DECIMAL(10,2) NOT NULL,
    reconnection_fee DECIMAL(10,2) NOT NULL,
    connection_status VARCHAR(20) NOT NULL,
    billing_period DATE NOT NULL,
    overdue_since DATE NOT NULL
);

INSERT INTO seed_demo_accounts VALUES
('DEMO - Kisiwa Ridge Academy', 'Primary School', 'Amani Sample', '0700000001', 'amani.sample@example.test', '2025-02-10', 4, 1200.00, 180.00, 0.00, 'OVERDUE', '2026-10-01', '2026-12-01'),
('DEMO - Mwangaza Valley School', 'Secondary School', 'Baraka Example', '0700000002', 'baraka.example@example.test', '2025-03-14', 10, 2000.00, 300.00, 0.00, 'OVERDUE', '2026-10-01', '2026-12-01'),
('DEMO - Acacia Plains Academy', 'Primary School', 'Neema Placeholder', '0700000003', 'neema.placeholder@example.test', '2025-04-18', 20, 3500.00, 525.00, 0.00, 'OVERDUE', '2026-10-01', '2026-12-01'),
('DEMO - Tana Crest School', 'Secondary School', 'Jabari Sample', '0700000004', 'jabari.sample@example.test', '2025-05-22', 25, 4000.00, 600.00, 0.00, 'OVERDUE', '2026-10-01', '2026-12-01'),
('DEMO - Pwani Grove Academy', 'Primary School', 'Zuri Example', '0700000005', 'zuri.example@example.test', '2025-06-26', 50, 7000.00, 1050.00, 0.00, 'OVERDUE', '2026-10-01', '2026-12-01'),
('DEMO - Mount Cedar School', 'Secondary School', 'Taji Placeholder', '0700000006', 'taji.placeholder@example.test', '2025-07-09', 4, 1200.00, 180.00, 1000.00, 'DISCONNECTED', '2026-08-01', '2026-09-01'),
('DEMO - Savannah Path Academy', 'Primary School', 'Imani Sample', '0700000007', 'imani.sample@example.test', '2025-08-13', 10, 2000.00, 300.00, 1000.00, 'DISCONNECTED', '2026-08-01', '2026-09-01'),
('DEMO - Lakeview Horizon School', 'Secondary School', 'Kito Example', '0700000008', 'kito.example@example.test', '2025-09-17', 20, 3500.00, 525.00, 1000.00, 'DISCONNECTED', '2026-08-01', '2026-09-01'),
('DEMO - Green Acacia Academy', 'Primary School', 'Sifa Placeholder', '0700000009', 'sifa.placeholder@example.test', '2025-10-21', 25, 4000.00, 600.00, 1000.00, 'DISCONNECTED', '2026-08-01', '2026-09-01'),
('DEMO - Highland Springs School', 'Secondary School', 'Pendo Sample', '0700000010', 'pendo.sample@example.test', '2025-11-25', 50, 7000.00, 1050.00, 1000.00, 'DISCONNECTED', '2026-08-01', '2026-09-01');

START TRANSACTION;

INSERT IGNORE INTO institutions (name, category, contact_name, contact_phone, contact_email, registration_date)
SELECT name, category, contact_name, contact_phone, contact_email, registration_date
FROM seed_demo_accounts;

INSERT INTO subscriptions (
    institution_id, bandwidth_mbps, monthly_cost, fine_amount, reconnection_fee,
    connection_status, billing_period, overdue_since
)
SELECT i.institution_id, d.bandwidth_mbps, d.monthly_cost, d.fine_amount, d.reconnection_fee,
       d.connection_status, d.billing_period, d.overdue_since
FROM seed_demo_accounts d
JOIN institutions i ON i.name = d.name
ON DUPLICATE KEY UPDATE
    bandwidth_mbps = VALUES(bandwidth_mbps),
    monthly_cost = VALUES(monthly_cost),
    fine_amount = VALUES(fine_amount),
    reconnection_fee = VALUES(reconnection_fee),
    connection_status = VALUES(connection_status),
    billing_period = VALUES(billing_period),
    overdue_since = VALUES(overdue_since);

INSERT INTO infrastructure (institution_id, is_ready, pcs_required, lan_nodes_required)
SELECT i.institution_id, TRUE, 0, 0
FROM seed_demo_accounts d
JOIN institutions i ON i.name = d.name
ON DUPLICATE KEY UPDATE is_ready = VALUES(is_ready), pcs_required = 0, lan_nodes_required = 0;

COMMIT;

SELECT connection_status, COUNT(*) AS demo_count
FROM institutions i
JOIN subscriptions s ON s.institution_id = i.institution_id
WHERE i.name LIKE 'DEMO - %'
GROUP BY connection_status
ORDER BY connection_status;

DROP TEMPORARY TABLE seed_demo_accounts;
