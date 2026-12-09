package group8.resort.domain;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;

public record BookingDetails(Booking booking, Receipt receipt, SpecialRequest request, boolean payable) {}
