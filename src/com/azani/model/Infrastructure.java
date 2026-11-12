package com.azani.model;

public final class Infrastructure {
    private final int institutionId;
    private final boolean ready;
    private final int pcsRequired;
    private final int lanNodesRequired;
    private final double pcCost;
    private final double lanCost;
    private final double installationFee;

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

    public int getInstitutionId() { return institutionId; }
    public boolean isReady() { return ready; }
    public int getPcsRequired() { return pcsRequired; }
    public int getLanNodesRequired() { return lanNodesRequired; }
    public double getPcCost() { return pcCost; }
    public double getLanCost() { return lanCost; }
    public double getInstallationFee() { return installationFee; }
}
