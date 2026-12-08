package com.azani.service;

/** Checks the formats and ranges of values entered in the forms. */
public final class ValidationService {
    // Stores the constructor inputs in this new ValidationService object.
    private ValidationService() {}

    // Returns whether text is missing or contains only whitespace.
    public static boolean isFieldEmpty(String text) {
        return text == null || text.trim().isEmpty();
    }

    // Checks that a phone number matches the supported Kenyan mobile format.
    public static boolean isValidPhoneNumber(String phone) {
        return phone != null && phone.matches("^(07|01)\\d{8}$");
    }

    // Checks that an email address matches the application email format.
    public static boolean isValidEmail(String email) {
        return email != null && email.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    }

    // Checks that text contains a whole number of zero or greater.
    public static boolean isNonNegativeInteger(String value) {
        if (isFieldEmpty(value) || !value.trim().matches("\\d+")) return false;
        try {
            return Integer.parseInt(value.trim()) >= 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    // Checks that the LAN count is zero or between two and one hundred.
    public static boolean isValidLanNodeCount(String value) {
        if (!isNonNegativeInteger(value)) return false;
        int count = Integer.parseInt(value.trim());
        return count == 0 || (count >= 2 && count <= 100);
    }

    // Checks that text can be read as a finite numeric value.
    public static boolean isNumeric(String value) {
        if (isFieldEmpty(value)) return false;
        try {
            return Double.isFinite(Double.parseDouble(value.trim()));
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
