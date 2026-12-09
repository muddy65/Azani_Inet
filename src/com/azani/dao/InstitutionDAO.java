package com.azani.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import com.azani.model.Institution;
import com.azani.model.Infrastructure;
import com.azani.model.ServicePackage;
import com.azani.service.BillingManager;
import java.util.List;
import java.util.ArrayList;

/** Reads and writes institution, subscription, dashboard, billing status, and report data in MySQL. */
public class InstitutionDAO {

    // Registration validation queries.

    /**
     * Checks if an institution name is already registered to prevent duplicates.
     */
    public boolean isNameTaken(String checkName) {
        String sql = "SELECT COUNT(*) AS count FROM institutions WHERE name = ?";
        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, checkName);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                return rs.getInt("count") > 0;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return false;
    }

    /**
     * Checks for duplicate email contact so that one person cannot register two institutions.
     */
    public boolean isEmailTaken(String checkEmail) {
        String sql = "SELECT COUNT(*) AS count FROM institutions WHERE contact_email = ?";
        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, checkEmail);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                return rs.getInt("count") > 0;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return false;
    }

    // Institution registration and deletion.

    /**
     * Saves an institution and its subscription, infrastructure, and initial charges atomically.
     */
    public boolean registerInstitution(String name, String category, String contactName, String phone, String email,
                                       int bandwidth, boolean infrastructureReady, int pcCount, int lanNodes) {
        if (name == null || category == null || contactName == null || phone == null || email == null) return false;
        if (!com.azani.service.ValidationService.isValidPhoneNumber(phone)
                || !com.azani.service.ValidationService.isValidEmail(email)) return false;

        double monthlyCost;
        double pcCost;
        double lanCost;
        double installFee = infrastructureReady ? BillingManager.INSTALLATION_FEE_READY : 0.00;
        try {
            monthlyCost = BillingManager.getMonthlyBandwidthCost(bandwidth);
            pcCost = infrastructureReady ? 0.00 : BillingManager.calculatePcCost(pcCount);
            lanCost = infrastructureReady ? 0.00 : BillingManager.calculateLanCost(lanNodes);
        } catch (IllegalArgumentException e) {
            return false;
        }

        String insertInst = "INSERT INTO institutions (name, category, contact_name, contact_phone, contact_email, registration_date) VALUES(?, ?, ?, ?, ?, CURRENT_DATE)";
        String insertSub = "INSERT INTO subscriptions (institution_id, bandwidth_mbps, monthly_cost, connection_status, billing_period) VALUES(?, ?, ?, 'ACTIVE', STR_TO_DATE(DATE_FORMAT(CURRENT_DATE, '%Y-%m-01'), '%Y-%m-%d'))";
        String insertInfra = "INSERT INTO infrastructure (institution_id, is_ready, pcs_required, lan_nodes_required, pc_cost, lan_cost, installation_fee) VALUES(?, ?, ?, ?, ?, ?, ?)";
        String insertPayment = "INSERT INTO payments (institution_id, payment_type, amount, payment_date, billing_period) " +
                "VALUES(?, ?, ?, CURRENT_DATE, IF(?, STR_TO_DATE(DATE_FORMAT(CURRENT_DATE, '%Y-%m-01'), '%Y-%m-%d'), NULL))";

        try (Connection conn = DatabaseHelper.getConnection()) {
            // Save the institution and its related records as one unit.
            conn.setAutoCommit(false);
            try (PreparedStatement institutionStmt = conn.prepareStatement(insertInst, java.sql.Statement.RETURN_GENERATED_KEYS)) {
                institutionStmt.setString(1, name.trim());
                institutionStmt.setString(2, category.trim());
                institutionStmt.setString(3, contactName.trim());
                institutionStmt.setString(4, phone.trim());
                institutionStmt.setString(5, email.trim().toLowerCase());
                institutionStmt.executeUpdate();

                int institutionId;
                try (ResultSet keys = institutionStmt.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("Database did not return the new institution ID.");
                    institutionId = keys.getInt(1);
                }

                Infrastructure infrastructure = new Infrastructure(institutionId, infrastructureReady,
                        infrastructureReady ? 0 : pcCount, infrastructureReady ? 0 : lanNodes, pcCost, lanCost, installFee);

                try (PreparedStatement subscriptionStmt = conn.prepareStatement(insertSub)) {
                    subscriptionStmt.setInt(1, institutionId);
                    subscriptionStmt.setInt(2, bandwidth);
                    subscriptionStmt.setDouble(3, monthlyCost);
                    subscriptionStmt.executeUpdate();
                }

                try (PreparedStatement infrastructureStmt = conn.prepareStatement(insertInfra)) {
                    infrastructureStmt.setInt(1, institutionId);
                    infrastructureStmt.setBoolean(2, infrastructure.isReady());
                    infrastructureStmt.setInt(3, infrastructure.getPcsRequired());
                    infrastructureStmt.setInt(4, infrastructure.getLanNodesRequired());
                    infrastructureStmt.setDouble(5, infrastructure.getPcCost());
                    infrastructureStmt.setDouble(6, infrastructure.getLanCost());
                    infrastructureStmt.setDouble(7, infrastructure.getInstallationFee());
                    infrastructureStmt.executeUpdate();
                }

                try (PreparedStatement paymentStmt = conn.prepareStatement(insertPayment)) {
                    insertPayment(paymentStmt, institutionId, "Registration Fee", BillingManager.REGISTRATION_FEE, false);
                    insertPayment(paymentStmt, institutionId, "Monthly Bill", monthlyCost, true);
                    if (installFee > 0) insertPayment(paymentStmt, institutionId, "Installation Fee", installFee, false);
                    if (pcCost > 0) insertPayment(paymentStmt, institutionId, "Computer Fee", pcCost, false);
                    if (lanCost > 0) insertPayment(paymentStmt, institutionId, "LAN Fee", lanCost, false);
                }

                conn.commit();
                return true;
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (Exception e) {
            System.err.println("Error registering institution: " + e.getMessage());
            return false;
        }
    }

    // Adds one initial charge to the payment ledger using the supplied prepared statement.
    private void insertPayment(PreparedStatement stmt, int institutionId, String type, double amount, boolean currentBillingPeriod) throws SQLException {
        stmt.setInt(1, institutionId);
        stmt.setString(2, type);
        stmt.setDouble(3, amount);
        stmt.setBoolean(4, currentBillingPeriod);
        stmt.executeUpdate();
    }

    /**
     * Deletes an institution permanently by name.
     */
    public boolean deleteInstitution(String institutionName) {
        String sql = "DELETE FROM institutions WHERE name = ?";
        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, institutionName);
            return pstmt.executeUpdate() > 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    // Institution search and dashboard retrieval.

    /**
     * Searches for a client by partial name and returns their full details.
     * Returns a string array: [0] = ID, [1] = Full Name, [2] = Bandwidth, [3] = Cost
     */
    public String[] searchInstitutionByName(String partialName) {
        String sql = "SELECT i.institution_id, i.name, s.bandwidth_mbps, s.monthly_cost " +
                     "FROM institutions i " +
                     "LEFT JOIN subscriptions s ON i.institution_id = s.institution_id " +
                     "WHERE i.name LIKE ? LIMIT 1";

        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
             
            pstmt.setString(1, "%" + partialName + "%");
            ResultSet rs = pstmt.executeQuery();

            if (rs.next()) {
                return new String[]{
                    String.valueOf(rs.getInt("institution_id")),
                    rs.getString("name"),
                    String.valueOf(rs.getInt("bandwidth_mbps")),
                    String.valueOf(rs.getDouble("monthly_cost"))
                };
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    /** Returns the 50t most recently registered active institutions for the dashboard. */
    // Loads recent active institutions for the dashboard list.
    public List<Object[]> getRecentRegistrations() {
        List<Object[]> rows = new ArrayList<>();
        String sql = "SELECT i.institution_id, i.name, i.category, s.bandwidth_mbps, s.connection_status " +
                     "FROM institutions i " +
                     "LEFT JOIN subscriptions s ON i.institution_id = s.institution_id " +
                     "WHERE s.connection_status = 'ACTIVE' " + 
                     "ORDER BY i.institution_id  LIMIT 50";
        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {
            while (rs.next()) {
                int bandwidth = rs.getInt("bandwidth_mbps");
                rows.add(new Object[]{rs.getInt("institution_id"), rs.getString("name"), rs.getString("category"),
                        bandwidth > 0 ? bandwidth + " MBPS" : "Pending Setup", rs.getString("connection_status")});
            }
        } catch (SQLException e) {
            System.err.println("Error fetching recent institutions: " + e.getMessage());
        }
        return rows;
    }

    // Dashboard totals and chart data.

    /**
     * Calculates the total lifetime revenue from all payments ever made.
     */
    public double getTotalLifetimeRevenue() {
        String sql = "SELECT SUM(amount) AS total FROM payments";
        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {
            if (rs.next()) {
                return rs.getDouble("total");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return 0.0;
    }

    // Counts the institution records in the database.
    public int getTotalInstitutions() {
        String sql = "SELECT COUNT(*) AS total FROM institutions";
        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {
            if (rs.next()) return rs.getInt("total");
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    // Adds monthly subscription charges for active accounts.
    public double getMonthlyRevenue() {
        String sql = "SELECT SUM(monthly_cost) AS revenue FROM subscriptions WHERE connection_status = 'ACTIVE'";
        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {
            if (rs.next()) return rs.getDouble("revenue");
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0.0;
    }

    /** Returns payment revenue grouped by month for the latest six months. */
    // Groups payment revenue by month for the dashboard chart.
    public List<Object[]> getMonthlyRevenueHistory() {
        List<Object[]> rows = new ArrayList<>();
        String sql = "SELECT DATE_FORMAT(payment_date, '%b %y') AS month_label, SUM(amount) AS revenue " +
                     "FROM payments WHERE payment_date >= DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 5 MONTH), '%Y-%m-01') " +
                     "GROUP BY YEAR(payment_date), MONTH(payment_date), DATE_FORMAT(payment_date, '%b %y') " +
                     "ORDER BY YEAR(payment_date), MONTH(payment_date)";
        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {
            while (rs.next()) rows.add(new Object[]{rs.getString("month_label"), rs.getDouble("revenue")});
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return rows;
    }

    // Counts subscriptions that have the requested connection status.
    public int getStatusCount(String status) {
        String sql = "SELECT COUNT(*) AS total FROM subscriptions WHERE connection_status = ?";
        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, status);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) return rs.getInt("total");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    // Subscription status transitions.

    /**
     * Use this method to change a client to 'OVERDUE' or 'DISCONNECTED'.
     */
    public boolean updateConnectionStatus(int institutionId, String newStatus) {
        String sql = "UPDATE subscriptions SET connection_status = ? WHERE institution_id = ?";
        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, newStatus);
            pstmt.setInt(2, institutionId);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /** Applies overdue fines and disconnects accounts according to their billing period. */
    // Applies overdue fines and disconnection fees to subscriptions that have reached the configured dates.
    public void runAutomatedBillingEngine() {
        // Move unpaid active accounts to overdue after their grace month and apply the fine once.
        String applyFinesSql = "UPDATE subscriptions " +
                "SET connection_status = 'OVERDUE', fine_amount = ROUND(monthly_cost * ?, 2), " +
                "overdue_since = DATE_ADD(LAST_DAY(DATE_ADD(billing_period, INTERVAL 1 MONTH)), INTERVAL 1 DAY), reconnection_fee = 0.00 " +
                "WHERE connection_status = 'ACTIVE' " +
                "AND CURRENT_DATE > LAST_DAY(DATE_ADD(billing_period, INTERVAL 1 MONTH))";
        String applyDisconnectsSql = "UPDATE subscriptions " +
                "SET connection_status = 'DISCONNECTED', reconnection_fee = ? " +
                "WHERE connection_status = 'OVERDUE' " +
                "AND CURRENT_DATE >= DATE_ADD(DATE_ADD(billing_period, INTERVAL 2 MONTH), INTERVAL 9 DAY)";

        try (Connection conn = DatabaseHelper.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement fineStmt = conn.prepareStatement(applyFinesSql);
                 PreparedStatement disconnectStmt = conn.prepareStatement(applyDisconnectsSql)) {
                fineStmt.setDouble(1, BillingManager.OVERDUE_FINE_RATE);
                fineStmt.executeUpdate();
                disconnectStmt.setDouble(1, BillingManager.RECONNECTION_FEE);
                disconnectStmt.executeUpdate();
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            System.err.println("Automated billing update failed: " + e.getMessage());
        }
    }
    // Report queries.

    // Loads the rows used by the defaulters report.
    public List<Object[]> getDefaultersReport() {
        List<Object[]> list = new ArrayList<>();
        String sql = "SELECT i.institution_id, i.name, i.category, s.monthly_cost, s.fine_amount " +
                     "FROM institutions i JOIN subscriptions s ON i.institution_id = s.institution_id WHERE s.connection_status = 'OVERDUE'";
        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {
            while (rs.next()) {
                list.add(new Object[]{rs.getString(1), rs.getString(2), rs.getString(3), rs.getDouble(4), rs.getDouble(5)});
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return list;
    }

    // Loads disconnected accounts and their current amounts due.
    public List<Object[]> getDisconnectedReport() {
        List<Object[]> list = new ArrayList<>();
        String sql = "SELECT i.institution_id, i.name, i.category, s.monthly_cost, s.fine_amount, s.reconnection_fee, " +
                     "(s.monthly_cost + s.fine_amount + s.reconnection_fee) as total_due " +
                     "FROM institutions i JOIN subscriptions s ON i.institution_id = s.institution_id WHERE s.connection_status = 'DISCONNECTED'";
        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {
            while (rs.next()) {
                list.add(new Object[]{rs.getInt("institution_id"), rs.getString("name"), rs.getString("category"),
                        rs.getDouble("monthly_cost"), rs.getDouble("fine_amount"), rs.getDouble("reconnection_fee"), rs.getDouble("total_due")});
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return list;
    }

    // Loads institution readiness, equipment counts, and infrastructure costs.
    public List<Object[]> getInfrastructureReport() {
        List<Object[]> list = new ArrayList<>();
        String sql = "SELECT i.institution_id, i.name, i.category, f.is_ready, f.pcs_required, f.lan_nodes_required, " +
                     "f.pc_cost, f.lan_cost, f.legacy_hardware_cost, f.installation_fee, " +
                     "(f.pc_cost + f.lan_cost + f.legacy_hardware_cost + f.installation_fee) AS total_installation_cost " +
                     "FROM institutions i JOIN infrastructure f ON i.institution_id = f.institution_id ORDER BY i.name";
        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {
            while (rs.next()) {
                list.add(new Object[]{rs.getInt("institution_id"), rs.getString("name"), rs.getString("category"),
                        rs.getBoolean("is_ready"), rs.getInt("pcs_required"), rs.getInt("lan_nodes_required"),
                        rs.getDouble("pc_cost"), rs.getDouble("lan_cost"), rs.getDouble("legacy_hardware_cost"),
                        rs.getDouble("installation_fee"), rs.getDouble("total_installation_cost")});
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return list;
    }

    // Groups current charges by institution category for the category report and chart.
    public List<Object[]> getCategoryRevenueReport() {
        List<Object[]> list = new ArrayList<>();
        String sql = "SELECT i.category, SUM(s.monthly_cost) AS monthly_charges, SUM(s.fine_amount) AS overdue_fines, " +
                     "SUM(s.reconnection_fee) AS reconnection_fees, " +
                     "SUM(s.monthly_cost + s.fine_amount + s.reconnection_fee) AS total_due " +
                     "FROM institutions i JOIN subscriptions s ON i.institution_id = s.institution_id " +
                     "GROUP BY i.category ORDER BY i.category";
        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {
            while (rs.next()) {
                list.add(new Object[]{rs.getString("category"), rs.getDouble("monthly_charges"),
                        rs.getDouble("overdue_fines"), rs.getDouble("reconnection_fees"), rs.getDouble("total_due")});
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return list;
    }

    // Loads institution contact and subscription information for the directory.
    public List<Institution> getContactsDirectory() {
        List<Institution> list = new ArrayList<>();
        String sql = "SELECT i.institution_id, i.name, i.category, i.contact_name, i.contact_phone, i.contact_email, " +
                     "i.registration_date, s.subscription_id, s.bandwidth_mbps, s.monthly_cost, s.connection_status " +
                     "FROM institutions i LEFT JOIN subscriptions s ON i.institution_id = s.institution_id ORDER BY i.name";
        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {
            while (rs.next()) {
                int institutionId = rs.getInt("institution_id");
                ServicePackage servicePackage = null;
                int subscriptionId = rs.getInt("subscription_id");
                if (!rs.wasNull()) {
                    servicePackage = new ServicePackage(subscriptionId, institutionId,
                            rs.getInt("bandwidth_mbps"), rs.getDouble("monthly_cost"),
                            rs.getString("connection_status"));
                }
                list.add(new Institution(institutionId, rs.getString("name"), rs.getString("category"),
                        rs.getString("contact_name"), rs.getString("contact_phone"),
                        rs.getString("contact_email"), rs.getDate("registration_date"), servicePackage));
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return list;
    }

    // Loads initial charges, payment totals, and current subscription balances by institution.
    public List<Object[]> getInstitutionChargesReport() {
        List<Object[]> list = new ArrayList<>();
        String sql = "SELECT i.institution_id, i.name, i.category, " +
                "COALESCE((SELECT SUM(p.amount) FROM payments p WHERE p.institution_id=i.institution_id AND p.payment_type='Registration Fee'),0) AS registration_fees, " +
                "COALESCE((SELECT SUM(p.amount) FROM payments p WHERE p.institution_id=i.institution_id AND p.payment_type='Installation Fee'),0) AS installation_fees, " +
                "COALESCE((SELECT SUM(p.amount) FROM payments p WHERE p.institution_id=i.institution_id AND p.payment_type='Computer Fee'),0) AS computer_fees, " +
                "COALESCE((SELECT SUM(p.amount) FROM payments p WHERE p.institution_id=i.institution_id AND p.payment_type='LAN Fee'),0) AS lan_fees, " +
                "COALESCE((SELECT SUM(p.amount) FROM payments p WHERE p.institution_id=i.institution_id AND p.payment_type='Monthly Bill'),0) AS monthly_payments_received, " +
                "COALESCE((SELECT SUM(p.amount) FROM payments p WHERE p.institution_id=i.institution_id AND p.payment_type='Overdue/Reconnection'),0) AS late_payments_received, " +
                "COALESCE((SELECT SUM(p.amount) FROM payments p WHERE p.institution_id=i.institution_id AND p.payment_type='Bandwidth Upgrade'),0) AS upgrade_payments_received, " +
                "s.monthly_cost, s.fine_amount, s.reconnection_fee, " +
                "(COALESCE((SELECT SUM(p.amount) FROM payments p WHERE p.institution_id=i.institution_id AND p.payment_type='Registration Fee'),0) + " +
                "COALESCE((SELECT SUM(p.amount) FROM payments p WHERE p.institution_id=i.institution_id AND p.payment_type='Installation Fee'),0) + " +
                "COALESCE((SELECT SUM(p.amount) FROM payments p WHERE p.institution_id=i.institution_id AND p.payment_type IN ('Computer Fee','LAN Fee','Hardware & LAN Fee')),0) + " +
                "s.monthly_cost + s.fine_amount + s.reconnection_fee) AS total_service_amount " +
                "FROM institutions i JOIN subscriptions s ON s.institution_id=i.institution_id ORDER BY i.name";
        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {
            while (rs.next()) {
                list.add(new Object[]{rs.getInt("institution_id"), rs.getString("name"), rs.getString("category"),
                        rs.getDouble("registration_fees"), rs.getDouble("installation_fees"), rs.getDouble("computer_fees"),
                        rs.getDouble("lan_fees"), rs.getDouble("monthly_payments_received"),
                        rs.getDouble("late_payments_received"), rs.getDouble("upgrade_payments_received"),
                        rs.getDouble("monthly_cost"), rs.getDouble("fine_amount"), rs.getDouble("reconnection_fee"),
                        rs.getDouble("total_service_amount")});
            }
        } catch (SQLException e) {
            System.err.println("Error generating institution charges report: " + e.getMessage());
        }
        return list;
    }

    /** Loads complete profile, subscription, infrastructure, and itemized payments for one institution. */
    public InstitutionDetails getInstitutionDetails(int institutionId) {
        String detailSql = "SELECT i.institution_id, i.name, i.category, i.contact_name, i.contact_phone, i.contact_email, i.registration_date, " +
                "s.subscription_id, s.bandwidth_mbps, s.monthly_cost, s.fine_amount, s.reconnection_fee, s.connection_status, s.billing_period, s.overdue_since, " +
                "f.institution_id AS infra_id, f.is_ready, f.pcs_required, f.lan_nodes_required, f.pc_cost, f.lan_cost, f.legacy_hardware_cost, f.installation_fee " +
                "FROM institutions i " +
                "LEFT JOIN subscriptions s ON s.institution_id = i.institution_id " +
                "LEFT JOIN infrastructure f ON f.institution_id = i.institution_id " +
                "WHERE i.institution_id = ?";
        String paymentsSql = "SELECT payment_id, payment_type, amount, payment_date, billing_period " +
                "FROM payments WHERE institution_id = ? ORDER BY payment_date DESC, payment_id DESC";

        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement detailStmt = conn.prepareStatement(detailSql)) {
            detailStmt.setInt(1, institutionId);
            try (ResultSet rs = detailStmt.executeQuery()) {
                if (!rs.next()) return null;

                boolean hasSubscription = rs.getObject("subscription_id") != null;
                boolean hasInfrastructure = rs.getObject("infra_id") != null;

                List<Object[]> payments = new ArrayList<>();
                double totalPaid = 0.0;
                try (PreparedStatement payStmt = conn.prepareStatement(paymentsSql)) {
                    payStmt.setInt(1, institutionId);
                    try (ResultSet payRs = payStmt.executeQuery()) {
                        while (payRs.next()) {
                            double amount = payRs.getDouble("amount");
                            totalPaid += amount;
                            payments.add(new Object[]{
                                payRs.getInt("payment_id"),
                                payRs.getString("payment_type"),
                                amount,
                                payRs.getDate("payment_date"),
                                payRs.getDate("billing_period")
                            });
                        }
                    }
                }

                return new InstitutionDetails(
                        rs.getInt("institution_id"),
                        rs.getString("name"),
                        rs.getString("category"),
                        rs.getString("contact_name"),
                        rs.getString("contact_phone"),
                        rs.getString("contact_email"),
                        rs.getDate("registration_date"),
                        hasSubscription,
                        rs.getInt("bandwidth_mbps"),
                        rs.getDouble("monthly_cost"),
                        rs.getDouble("fine_amount"),
                        rs.getDouble("reconnection_fee"),
                        rs.getString("connection_status"),
                        rs.getDate("billing_period"),
                        rs.getDate("overdue_since"),
                        hasInfrastructure,
                        rs.getBoolean("is_ready"),
                        rs.getInt("pcs_required"),
                        rs.getInt("lan_nodes_required"),
                        rs.getDouble("pc_cost"),
                        rs.getDouble("lan_cost"),
                        rs.getDouble("legacy_hardware_cost"),
                        rs.getDouble("installation_fee"),
                        totalPaid,
                        payments
                );
            }
        } catch (SQLException e) {
            System.err.println("Error loading institution details: " + e.getMessage());
            return null;
        }
    }

    /** Bundles an institution's full details and payment history for the detail dialog and PDF export. */
    public static final class InstitutionDetails {
        public final int id;
        public final String name;
        public final String category;
        public final String contactName;
        public final String contactPhone;
        public final String contactEmail;
        public final java.sql.Date registrationDate;
        public final boolean hasSubscription;
        public final int bandwidthMbps;
        public final double monthlyCost;
        public final double fineAmount;
        public final double reconnectionFee;
        public final String connectionStatus;
        public final java.sql.Date billingPeriod;
        public final java.sql.Date overdueSince;
        public final boolean hasInfrastructure;
        public final boolean infrastructureReady;
        public final int pcsRequired;
        public final int lanNodesRequired;
        public final double pcCost;
        public final double lanCost;
        public final double legacyHardwareCost;
        public final double installationFee;
        public final double totalPaid;
        public final List<Object[]> payments;

        public InstitutionDetails(int id, String name, String category, String contactName, String contactPhone,
                                  String contactEmail, java.sql.Date registrationDate, boolean hasSubscription,
                                  int bandwidthMbps, double monthlyCost, double fineAmount, double reconnectionFee,
                                  String connectionStatus, java.sql.Date billingPeriod, java.sql.Date overdueSince,
                                  boolean hasInfrastructure, boolean infrastructureReady, int pcsRequired,
                                  int lanNodesRequired, double pcCost, double lanCost, double legacyHardwareCost,
                                  double installationFee, double totalPaid, List<Object[]> payments) {
            this.id = id;
            this.name = name;
            this.category = category;
            this.contactName = contactName;
            this.contactPhone = contactPhone;
            this.contactEmail = contactEmail;
            this.registrationDate = registrationDate;
            this.hasSubscription = hasSubscription;
            this.bandwidthMbps = bandwidthMbps;
            this.monthlyCost = monthlyCost;
            this.fineAmount = fineAmount;
            this.reconnectionFee = reconnectionFee;
            this.connectionStatus = connectionStatus;
            this.billingPeriod = billingPeriod;
            this.overdueSince = overdueSince;
            this.hasInfrastructure = hasInfrastructure;
            this.infrastructureReady = infrastructureReady;
            this.pcsRequired = pcsRequired;
            this.lanNodesRequired = lanNodesRequired;
            this.pcCost = pcCost;
            this.lanCost = lanCost;
            this.legacyHardwareCost = legacyHardwareCost;
            this.installationFee = installationFee;
            this.totalPaid = totalPaid;
            this.payments = payments;
        }
    }

}
