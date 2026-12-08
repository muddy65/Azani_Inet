package com.azani.model;

/** Stores the speed, monthly price, and status of one subscription. */
public class ServicePackage {
    private int subscriptionId;
    private int institutionId;
    private int bandwidthMbps;
    private double monthlyCost;
    private String connectionStatus;

    // Stores the constructor inputs in this new ServicePackage object.
    public ServicePackage(int subscriptionId, int institutionId, int bandwidthMbps, double monthlyCost, String connectionStatus) {
        this.subscriptionId = subscriptionId;
        this.institutionId = institutionId;
        this.bandwidthMbps = bandwidthMbps;
        this.monthlyCost = monthlyCost;
        this.connectionStatus = connectionStatus;
    }

    // Returns the subscription database ID.
    public int getSubscriptionId() { return subscriptionId; }
    // Returns the ID of the institution that owns this subscription.
    public int getInstitutionId() { return institutionId; }
    // Returns the subscription internet speed in Mbps.
    public int getBandwidthMbps() { return bandwidthMbps; }
    // Returns the subscription monthly charge.
    public double getMonthlyCost() { return monthlyCost; }
    // Returns whether this subscription is active, overdue, or disconnected.
    public String getConnectionStatus() { return connectionStatus; }
}
