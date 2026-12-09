package group8.resort.domain;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;

public record BookingList(List<BookingSummary> bookings) {}
