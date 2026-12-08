package com.azani.dao;

import com.azani.service.BillingManager;
import com.azani.model.PaymentRecord;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Retrieves current billing details and records payments and bandwidth upgrades. */
public class PaymentDAO {

    /** Returns status, monthly cost, fine, and reconnection fee for one institution. */
    // Loads the selected institution status and current balance details for the billing screen.
    public String[] getClientBillingDetails(int institutionId) {
        String sql = "SELECT connection_status, monthly_cost, fine_amount, reconnection_fee, " +
                "CASE WHEN billing_period < STR_TO_DATE(DATE_FORMAT(CURRENT_DATE, '%Y-%m-01'), '%Y-%m-%d') THEN 1 ELSE 0 END AS bill_due " +
                "FROM subscriptions WHERE institution_id = ?";
        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, institutionId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (!rs.next()) return null;
                return new String[]{rs.getString("connection_status"),
                        String.valueOf(rs.getDouble("monthly_cost")),
                        String.valueOf(rs.getDouble("fine_amount")),
                        String.valueOf(rs.getDouble("reconnection_fee")),
                        String.valueOf(rs.getBoolean("bill_due"))};
            }
        } catch (SQLException e) {
            System.err.println("Error fetching billing details: " + e.getMessage());
            return null;
        }
    }

    /** Records only a full payment for the balance currently due, then restores service. */
    // Checks the current amount due, records the payment, and updates the subscription in a transaction.
    public boolean processPayment(int institutionId, String paymentType, double amount) {
        if (!Double.isFinite(amount) || amount <= 0) return false;
        String lockSql = "SELECT CURRENT_DATE AS payment_date, connection_status, monthly_cost, fine_amount, reconnection_fee, " +
                "CASE WHEN billing_period < STR_TO_DATE(DATE_FORMAT(CURRENT_DATE, '%Y-%m-01'), '%Y-%m-%d') THEN 1 ELSE 0 END AS bill_due " +
                "FROM subscriptions WHERE institution_id = ? FOR UPDATE";
        String insertSql = "INSERT INTO payments (institution_id, payment_type, amount, payment_date, billing_period) " +
                "VALUES (?, ?, ?, ?, STR_TO_DATE(DATE_FORMAT(CURRENT_DATE, '%Y-%m-01'), '%Y-%m-%d'))";
        String updateSql = "UPDATE subscriptions SET connection_status='ACTIVE', fine_amount=0.00, " +
                "reconnection_fee=0.00, overdue_since=NULL, " +
                "billing_period=STR_TO_DATE(DATE_FORMAT(CURRENT_DATE, '%Y-%m-01'), '%Y-%m-%d') " +
                "WHERE institution_id=?";

        try (Connection conn = DatabaseHelper.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String status;
                double monthlyCost;
                double fine;
                double reconnection;
                boolean billDue;
                java.sql.Date paymentDate;
                try (PreparedStatement lockStmt = conn.prepareStatement(lockSql)) {
                    lockStmt.setInt(1, institutionId);
                    try (ResultSet rs = lockStmt.executeQuery()) {
                        if (!rs.next()) throw new SQLException("Subscription was not found.");
                        status = rs.getString("connection_status");
                        monthlyCost = rs.getDouble("monthly_cost");
                        fine = rs.getDouble("fine_amount");
                        reconnection = rs.getDouble("reconnection_fee");
                        billDue = rs.getBoolean("bill_due");
                        paymentDate = rs.getDate("payment_date");
                    }
                }

                String requiredType = "ACTIVE".equals(status) ? "Monthly Bill" : "Overdue/Reconnection";
                if (!requiredType.equals(paymentType)) throw new SQLException("Payment type does not match the subscription status.");
                if ("ACTIVE".equals(status) && !billDue) {
                    throw new SQLException("This institution has already paid the current billing month.");
                }
                double expected = BillingManager.roundMoney(monthlyCost + fine + reconnection);
                if (Math.abs(BillingManager.roundMoney(amount) - expected) > 0.009) {
                    throw new SQLException("Payment must equal the full amount due: KSh " + String.format("%,.2f", expected));
                }

                PaymentRecord paymentRecord = new PaymentRecord(institutionId, paymentType, expected, paymentDate.toString());
                try (PreparedStatement insertStmt = conn.prepareStatement(insertSql)) {
                    insertStmt.setInt(1, paymentRecord.getInstitutionId());
                    insertStmt.setString(2, paymentRecord.getPaymentType());
                    insertStmt.setDouble(3, paymentRecord.getAmount());
                    insertStmt.setDate(4, java.sql.Date.valueOf(paymentRecord.getDate()));
                    insertStmt.executeUpdate();
                }
                try (PreparedStatement updateStmt = conn.prepareStatement(updateSql)) {
                    updateStmt.setInt(1, institutionId);
                    if (updateStmt.executeUpdate() != 1) throw new SQLException("Subscription status was not updated.");
                }
                conn.commit();
                return true;
            } catch (Exception e) {
                conn.rollback();
                System.err.println("Payment was not recorded: " + e.getMessage());
                return false;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            System.err.println("Error processing payment: " + e.getMessage());
            return false;
        }
    }

    /** Applies a higher bandwidth tier only to an active subscription and records its discounted monthly charge. */
    // Checks the requested tier and records the subscription change and payment in a transaction.
    public boolean upgradeBandwidth(int institutionId, int newBandwidth, double discountedMonthlyCost, double paymentAmount) {
        double expectedCost;
        try {
            expectedCost = BillingManager.calculateUpgradeCost(newBandwidth);
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (Math.abs(BillingManager.roundMoney(discountedMonthlyCost) - expectedCost) > 0.009
                || Math.abs(BillingManager.roundMoney(paymentAmount) - expectedCost) > 0.009) return false;

        String lockSql = "SELECT bandwidth_mbps, connection_status FROM subscriptions WHERE institution_id=? FOR UPDATE";
        String insertSql = "INSERT INTO payments (institution_id, payment_type, amount, payment_date, billing_period) " +
                "VALUES (?, 'Bandwidth Upgrade', ?, CURRENT_DATE, STR_TO_DATE(DATE_FORMAT(CURRENT_DATE, '%Y-%m-01'), '%Y-%m-%d'))";
        String updateSql = "UPDATE subscriptions SET bandwidth_mbps=?, monthly_cost=?, " +
                "billing_period=STR_TO_DATE(DATE_FORMAT(CURRENT_DATE, '%Y-%m-01'), '%Y-%m-%d') " +
                "WHERE institution_id=? AND connection_status='ACTIVE'";

        try (Connection conn = DatabaseHelper.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement lockStmt = conn.prepareStatement(lockSql)) {
                    lockStmt.setInt(1, institutionId);
                    try (ResultSet rs = lockStmt.executeQuery()) {
                        if (!rs.next() || !"ACTIVE".equals(rs.getString("connection_status"))
                                || newBandwidth <= rs.getInt("bandwidth_mbps")) {
                            throw new SQLException("Only active clients can upgrade to a higher bandwidth tier.");
                        }
                    }
                }
                try (PreparedStatement updateStmt = conn.prepareStatement(updateSql)) {
                    updateStmt.setInt(1, newBandwidth);
                    updateStmt.setDouble(2, expectedCost);
                    updateStmt.setInt(3, institutionId);
                    if (updateStmt.executeUpdate() != 1) throw new SQLException("Subscription was not updated.");
                }
                try (PreparedStatement insertStmt = conn.prepareStatement(insertSql)) {
                    insertStmt.setInt(1, institutionId);
                    insertStmt.setDouble(2, expectedCost);
                    insertStmt.executeUpdate();
                }
                conn.commit();
                return true;
            } catch (Exception e) {
                conn.rollback();
                System.err.println("Bandwidth upgrade was not recorded: " + e.getMessage());
                return false;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            System.err.println("Error processing bandwidth upgrade: " + e.getMessage());
            return false;
        }
    }

    // Adds payment amounts that match the requested payment type.
    public double getTotalRevenueByType(String paymentType) {
        String sql = "SELECT COALESCE(SUM(amount), 0) AS total FROM payments WHERE payment_type = ?";
        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, paymentType);
            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next() ? rs.getDouble("total") : 0.0;
            }
        } catch (SQLException e) {
            System.err.println("Error calculating revenue by type: " + e.getMessage());
            return 0.0;
        }
    }
}
