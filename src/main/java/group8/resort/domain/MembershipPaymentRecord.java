package group8.resort.domain;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;

public record MembershipPaymentRecord(long membershipId, BigDecimal amount, String method, Instant paidAt) {}
