package com.azani.model;

/** Stores infrastructure readiness, equipment requirements, and related charges. */
public final class Infrastructure {
    private final int institutionId;
    private final boolean ready;
    private final int pcsRequired;
    private final int lanNodesRequired;
    private final double pcCost;
    private final double lanCost;
    private final double installationFee;

    // Stores the constructor inputs in this new Infrastructure object.
    public Infrastructure(int institutionId, boolean ready, int pcsRequired, int lanNodesRequired,
                          double pcCost, double lanCost, double installationFee) {
        this.institutionId = institutionId;
        this.ready = ready;
        this.pcsRequired = pcsRequired;
        this.lanNodesRequired = lanNodesRequired;
        this.pcCost = pcCost;
        this.lanCost = lanCost;
        this.installationFee = installationFee;
    }

    // Returns the database ID of the institution that owns this infrastructure record.
    public int getInstitutionId() { return institutionId; }
    // Returns whether the institution is marked ready for installation.
    public boolean isReady() { return ready; }
    // Returns how many PCs the institution requires.
    public int getPcsRequired() { return pcsRequired; }
    // Returns how many LAN nodes the institution requires.
    public int getLanNodesRequired() { return lanNodesRequired; }
    // Returns the calculated PC charge.
    public double getPcCost() { return pcCost; }
    // Returns the calculated LAN charge.
    public double getLanCost() { return lanCost; }
    // Returns the installation charge for this institution.
    public double getInstallationFee() { return installationFee; }
}
