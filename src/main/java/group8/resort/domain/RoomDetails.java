package group8.resort.domain;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;

public record RoomDetails(Room room, StayDates dates, String availability, BigDecimal memberRate) {}
