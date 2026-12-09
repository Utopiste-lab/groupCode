package group8.resort.domain;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;

public record ReminderLog(int bookingId, ReminderState state, int attemptCount, String leaseToken) {
    public int getAttemptCount() { return attemptCount; }
}
