package group8.resort.domain;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;

public record Customer(long id, String name, String email, String passwordHash) {}
