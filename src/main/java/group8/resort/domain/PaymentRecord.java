package group8.resort.domain;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;

public record PaymentRecord(int paymentId, int bookingId, BigDecimal amount, String method, Instant paidAt) {
    public Receipt receipt() { return new Receipt(bookingId, amount, method, paidAt); }
}
