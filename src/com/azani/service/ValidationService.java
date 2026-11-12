package com.azani.service;

public final class ValidationService {
    private ValidationService() {}

    public static boolean isFieldEmpty(String text) {
        return text == null || text.trim().isEmpty();
    }

    public static boolean isValidPhoneNumber(String phone) {
        return phone != null && phone.matches("^(07|01)\\d{8}$");
    }

    public static boolean isValidEmail(String email) {
        return email != null && email.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    }

    public static boolean isNonNegativeInteger(String value) {
        if (isFieldEmpty(value) || !value.trim().matches("\\d+")) return false;
        try {
            return Integer.parseInt(value.trim()) >= 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static boolean isValidLanNodeCount(String value) {
        if (!isNonNegativeInteger(value)) return false;
        int count = Integer.parseInt(value.trim());
        return count == 0 || (count >= 2 && count <= 100);
    }

    public static boolean isNumeric(String value) {
        if (isFieldEmpty(value)) return false;
        try {
            return Double.isFinite(Double.parseDouble(value.trim()));
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
