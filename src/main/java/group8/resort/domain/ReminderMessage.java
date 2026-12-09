package group8.resort.domain;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;

public record ReminderMessage(int bookingId, String to, String subject, String body) {}
