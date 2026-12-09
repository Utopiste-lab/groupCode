package group8.resort.service;

import group8.resort.domain.StayDates;
import group8.resort.ResortApplication;
import java.math.*;
import java.time.*;
import java.util.Locale;
import java.util.regex.Pattern;

final class Rules {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@.]+(?:\\.[^\\s@.]+)+$");
    private static final BigDecimal MAX_MONEY = new BigDecimal("9999999999.99");

    private Rules() {}

    static LocalDate today(Clock clock) {
        return LocalDate.ofInstant(clock.instant(), ResortApplication.BUSINESS_ZONE);
    }

    static void dates(StayDates dates, Clock clock) {
        require(dates != null && dates.checkIn() != null && dates.checkOut() != null,
            "Enter check-in and check-out dates.");
        require(dates.checkIn().getYear() <= 9999 && dates.checkOut().getYear() <= 9999,
            "Enter dates within the supported calendar.");
        require(dates.checkIn().isAfter(today(clock)), "Check-in must be tomorrow or later.");
        require(dates.nights() >= 1 && dates.nights() <= 30,
            "Check-out must follow check-in by 1 to 30 nights.");
    }

    static String text(String text, int limit, String field) {
        require(text != null && !text.isBlank(), field + " is required.");
        String value = text.strip();
        require(value.codePointCount(0, value.length()) <= limit, field + " is too long.");
        return value;
    }

    static String email(String value) {
        String email = text(value, 254, "Email").toLowerCase(Locale.ROOT);
        require(EMAIL.matcher(email).matches(), "Enter a valid email address.");
        return email;
    }

    static BigDecimal charge(BigDecimal subtotal, boolean active) {
        return (active ? subtotal.multiply(new BigDecimal("0.90")) : subtotal).setScale(2, RoundingMode.HALF_UP);
    }

    static BigDecimal charge(BigDecimal subtotal, BigDecimal factor) {
        return subtotal.multiply(factor).setScale(2, RoundingMode.HALF_UP);
    }

    static BigDecimal money(BigDecimal amount) {
        require(amount != null && amount.scale() <= 2 && amount.signum() >= 0
            && amount.compareTo(MAX_MONEY) <= 0, "Enter a valid amount with at most two decimal places.");
        return amount.setScale(2);
    }

    static void require(boolean condition, String message) {
        if (!condition) {
            throw new RuleViolation(message);
        }
    }
}
