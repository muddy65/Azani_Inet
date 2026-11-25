-- Run once against an existing azani_isp database before starting the updated app.
-- This migration preserves current records. It cannot reconstruct historical PC/LAN counts.
USE azani_isp;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'subscriptions' AND COLUMN_NAME = 'billing_period') = 0,
    'ALTER TABLE subscriptions ADD COLUMN billing_period DATE NULL',
    'SELECT 1'
);
PREPARE migration_stmt FROM @ddl;
EXECUTE migration_stmt;
DEALLOCATE PREPARE migration_stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'subscriptions' AND COLUMN_NAME = 'overdue_since') = 0,
    'ALTER TABLE subscriptions ADD COLUMN overdue_since DATE NULL',
    'SELECT 1'
);
PREPARE migration_stmt FROM @ddl;
EXECUTE migration_stmt;
DEALLOCATE PREPARE migration_stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'payments' AND COLUMN_NAME = 'billing_period') = 0,
    'ALTER TABLE payments ADD COLUMN billing_period DATE NULL',
    'SELECT 1'
);
PREPARE migration_stmt FROM @ddl;
EXECUTE migration_stmt;
DEALLOCATE PREPARE migration_stmt;

CREATE TABLE IF NOT EXISTS infrastructure (
    institution_id INT PRIMARY KEY,
    is_ready BOOLEAN NOT NULL,
    pcs_required INT NOT NULL DEFAULT 0,
    lan_nodes_required INT NOT NULL DEFAULT 0,
    pc_cost DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    lan_cost DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    legacy_hardware_cost DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    installation_fee DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    CONSTRAINT fk_infrastructure_institution
        FOREIGN KEY (institution_id) REFERENCES institutions(institution_id) ON DELETE CASCADE
) ENGINE=InnoDB;

UPDATE subscriptions s
JOIN institutions i ON i.institution_id = s.institution_id
LEFT JOIN (
    SELECT institution_id, MAX(payment_date) AS last_paid
    FROM payments
    WHERE payment_type IN ('Monthly Bill', 'Overdue/Reconnection')
    GROUP BY institution_id
) p ON p.institution_id = s.institution_id
SET s.billing_period = STR_TO_DATE(DATE_FORMAT(COALESCE(p.last_paid, i.registration_date), '%Y-%m-01'), '%Y-%m-%d')
WHERE s.billing_period IS NULL;

UPDATE subscriptions
SET overdue_since = DATE_ADD(LAST_DAY(billing_period), INTERVAL 1 DAY)
WHERE connection_status = 'OVERDUE' AND overdue_since IS NULL;

UPDATE subscriptions
SET reconnection_fee = 1000.00
WHERE connection_status = 'DISCONNECTED' AND reconnection_fee = 0.00;

UPDATE payments
SET billing_period = STR_TO_DATE(DATE_FORMAT(payment_date, '%Y-%m-01'), '%Y-%m-%d')
WHERE billing_period IS NULL AND payment_type IN ('Monthly Bill', 'Overdue/Reconnection');

INSERT IGNORE INTO infrastructure
    (institution_id, is_ready, pcs_required, lan_nodes_required, pc_cost, lan_cost, legacy_hardware_cost, installation_fee)
SELECT i.institution_id,
       CASE WHEN COALESCE(SUM(CASE WHEN p.payment_type = 'Hardware & LAN Fee' THEN p.amount ELSE 0 END), 0) = 0 THEN 1 ELSE 0 END,
       0,
       0,
       0.00,
       0.00,
       COALESCE(SUM(CASE WHEN p.payment_type = 'Hardware & LAN Fee' THEN p.amount ELSE 0 END), 0),
       COALESCE(SUM(CASE WHEN p.payment_type = 'Installation Fee' THEN p.amount ELSE 0 END), 0)
FROM institutions i
LEFT JOIN payments p ON p.institution_id = i.institution_id
GROUP BY i.institution_id;

ALTER TABLE subscriptions MODIFY billing_period DATE NOT NULL;
