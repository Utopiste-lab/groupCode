package group8.resort.integration.payment;

import java.math.BigDecimal;
public interface BookingAmountLookup {
    BigDecimal findAmount(int bookingId);
}
