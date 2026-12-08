package com.azani.model;

import java.sql.Date;

/** Stores the identity and contact details of an institution. */
public class Institution {
    private int id;
    private String name;
    private String category;
    private String contactName;
    private String contactPhone;
    private String contactEmail;
    private Date registrationDate;
    private ServicePackage servicePackage;

    // Stores the constructor inputs in this new Institution object.
    public Institution(int id, String name, String category, String contactName, String contactPhone,
                       String contactEmail, Date registrationDate, ServicePackage servicePackage) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.contactName = contactName;
        this.contactPhone = contactPhone;
        this.contactEmail = contactEmail;
        this.registrationDate = registrationDate;
        this.servicePackage = servicePackage;
    }

    // Returns the institution database ID.
    public int getId() { return id; }
    // Returns the institution name.
    public String getName() { return name; }
    // Returns the institution category.
    public String getCategory() { return category; }
    // Returns the main contact person name.
    public String getContactName() { return contactName; }
    // Returns the main contact phone number.
    public String getContactPhone() { return contactPhone; }
    // Returns the main contact email address.
    public String getContactEmail() { return contactEmail; }
    // Returns the date the institution was registered.
    public Date getRegistrationDate() { return registrationDate; }
    // Returns the institution's subscription, or null when it has none.
    public ServicePackage getServicePackage() { return servicePackage; }
}
