package com.azani.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Business calculations for Azani ISP fees and monthly billing. */
/** Defines the shared prices and calculations used by registration and billing. */
public final class BillingManager {
    public static final double REGISTRATION_FEE = 8500.00;
    public static final double INSTALLATION_FEE_READY = 10000.00;
    public static final double PC_COST = 40000.00;
    public static final double RECONNECTION_FEE = 1000.00;
    public static final double OVERDUE_FINE_RATE = 0.15;
    public static final double UPGRADE_DISCOUNT_RATE = 0.10;

    // Stores the constructor inputs in this new BillingManager object.
    private BillingManager() {}

    // Returns the standard monthly price for a supported bandwidth tier.
    public static double getMonthlyBandwidthCost(int bandwidthMbps) {
        return switch (bandwidthMbps) {
            case 4 -> 1200.00;
            case 10 -> 2000.00;
            case 20 -> 3500.00;
            case 25 -> 4000.00;
            case 50 -> 7000.00;
            default -> throw new IllegalArgumentException("Unsupported bandwidth tier: " + bandwidthMbps + " Mbps");
        };
    }

    // Checks PC and LAN counts, calculates their charges, and returns the combined hardware cost.
    public static double calculateHardwareCost(int pcCount, int lanNodes) {
        validateInfrastructureCounts(pcCount, lanNodes);
        return calculatePcCost(pcCount) + calculateLanCost(lanNodes);
    }

    // Calculates the PC charge from the number of required computers.
    public static double calculatePcCost(int pcCount) {
        if (pcCount < 0) throw new IllegalArgumentException("PC count cannot be negative.");
        return pcCount * PC_COST;
    }

    // Returns the LAN charge for the supplied node-count range.
    public static double calculateLanCost(int lanNodes) {
        if (lanNodes == 0) return 0.00;
        if (lanNodes >= 2 && lanNodes <= 10) return 10000.00;
        if (lanNodes <= 20 && lanNodes >= 11) return 20000.00;
        if (lanNodes <= 40 && lanNodes >= 21) return 30000.00;
        if (lanNodes <= 100 && lanNodes >= 41) return 40000.00;
        throw new IllegalArgumentException("LAN nodes must be 0 or between 2 and 100.");
    }

    // Applies the upgrade discount to a supported tier price.
    public static double calculateUpgradeCost(int newBandwidthMbps) {
        double standardCost = getMonthlyBandwidthCost(newBandwidthMbps);
        return roundMoney(standardCost * (1.0 - UPGRADE_DISCOUNT_RATE));
    }

    // Calculates the overdue fine as a percentage of the supplied amount.
    public static double calculateOverdueFine(double amountDue) {
        if (amountDue < 0) throw new IllegalArgumentException("Amount cannot be negative.");
        return roundMoney(amountDue * OVERDUE_FINE_RATE);
    }

    // Adds the monthly charge, overdue fine, and reconnection fee.
    public static double calculateReconnectionTotal(double monthlyCost, double fine) {
        if (monthlyCost < 0 || fine < 0) throw new IllegalArgumentException("Amounts cannot be negative.");
        return roundMoney(monthlyCost + fine + RECONNECTION_FEE);
    }

    // Adds the monthly charge, overdue fine, and reconnection fee.
    public static double calculateReconnectionTotal(double monthlyCost) {
        return calculateReconnectionTotal(monthlyCost, calculateOverdueFine(monthlyCost));
    }

    // Rounds the supplied amount to two decimal places using half-up rounding.
    public static double roundMoney(double amount) {
        return BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    // Rejects negative PC counts and LAN counts outside the supported range.
    private static void validateInfrastructureCounts(int pcCount, int lanNodes) {
        if (pcCount < 0) throw new IllegalArgumentException("PC count cannot be negative.");
        if (lanNodes != 0 && (lanNodes < 2 || lanNodes > 100)) {
            throw new IllegalArgumentException("LAN nodes must be 0 or between 2 and 100.");
        }
    }
}
