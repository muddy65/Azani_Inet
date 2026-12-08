package com.azani.model;

/** Stores the details of one payment ledger entry. */
public class PaymentRecord {
    private int institutionId;
    private String paymentType;
    private double amount;
    private String date;

    // Stores the constructor inputs in this new PaymentRecord object.
    public PaymentRecord(int institutionId, String paymentType, double amount, String date) {
        this.institutionId = institutionId;
        this.paymentType = paymentType;
        this.amount = amount;
        this.date = date;
    }

    // Returns the ID of the institution that made this payment.
    public int getInstitutionId() { return institutionId; }
    // Returns the label describing what this payment was for.
    public String getPaymentType() { return paymentType; }
    // Returns the amount recorded for this payment.
    public double getAmount() { return amount; }
    // Returns the payment date stored in this object.
    public String getDate() { return date; }
}
