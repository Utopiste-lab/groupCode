package group8.resort.domain;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;

public record BookingFilter(Integer bookingId, String customer, LocalDate date, BookingStatus status) {}
