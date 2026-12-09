package group8.resort.domain;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;

public record StaffAccount(long id, String email, String passwordHash) {
    public StaffRole role() { return StaffRole.STAFF; }
}
