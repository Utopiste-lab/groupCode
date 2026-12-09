package group8.resort.integration.payment;

import group8.resort.repository.BookingRepository;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

@Component
public class RepositoryBookingAmountLookup implements BookingAmountLookup {
    private final BookingRepository bookings;

    public RepositoryBookingAmountLookup(BookingRepository bookings) {
        this.bookings = bookings;
    }

    @Override
    public BigDecimal findAmount(int id) {
        return bookings.findQuotedTotalById(id)
            .orElseThrow(() -> new IllegalArgumentException("Booking amount unavailable."));
    }
}
