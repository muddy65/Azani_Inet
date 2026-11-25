-- Azani ISP database schema. This script is safe to rerun and does not drop data.
CREATE DATABASE IF NOT EXISTS azani_isp
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;
USE azani_isp;

CREATE TABLE IF NOT EXISTS institutions (
    institution_id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(150) NOT NULL UNIQUE,
    category VARCHAR(50) NOT NULL,
    contact_name VARCHAR(100) NOT NULL,
    contact_phone VARCHAR(20) NOT NULL,
    contact_email VARCHAR(100) NOT NULL UNIQUE,
    registration_date DATE NOT NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS subscriptions (
    subscription_id INT AUTO_INCREMENT PRIMARY KEY,
    institution_id INT NOT NULL UNIQUE,
    bandwidth_mbps INT NOT NULL,
    monthly_cost DECIMAL(10, 2) NOT NULL,
    fine_amount DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    reconnection_fee DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    connection_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    billing_period DATE NOT NULL,
    overdue_since DATE NULL,
    CONSTRAINT fk_subscription_institution
        FOREIGN KEY (institution_id) REFERENCES institutions(institution_id) ON DELETE CASCADE
) ENGINE=InnoDB;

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

CREATE TABLE IF NOT EXISTS payments (
    payment_id INT AUTO_INCREMENT PRIMARY KEY,
    institution_id INT NOT NULL,
    payment_type VARCHAR(50) NOT NULL,
    amount DECIMAL(10, 2) NOT NULL,
    payment_date DATE NOT NULL,
    billing_period DATE NULL,
    CONSTRAINT fk_payment_institution
        FOREIGN KEY (institution_id) REFERENCES institutions(institution_id) ON DELETE CASCADE,
    INDEX idx_payments_institution_type (institution_id, payment_type),
    INDEX idx_payments_billing_period (billing_period)
) ENGINE=InnoDB;
