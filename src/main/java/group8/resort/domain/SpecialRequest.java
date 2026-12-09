package group8.resort.domain;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;

public record SpecialRequest(long id, int bookingId, String text, RequestStatus status) {}
