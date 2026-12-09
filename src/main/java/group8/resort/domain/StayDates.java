package group8.resort.domain;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;

public record StayDates(LocalDate checkIn, LocalDate checkOut) {
    public long nights() { return java.time.temporal.ChronoUnit.DAYS.between(checkIn, checkOut); }
}
