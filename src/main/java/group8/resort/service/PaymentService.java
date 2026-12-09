package group8.resort.service;

import group8.resort.domain.*;
import group8.resort.repository.*;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class PaymentService {
    public record BookingConfirmed(int bookingId) {}

    private final BookingRepository bookings;
    private final RoomRepository rooms;
    private final PaymentRepository payments;
    private final MembershipRepository memberships;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public PaymentService(BookingRepository bookings, RoomRepository rooms, PaymentRepository payments, Clock clock, ApplicationEventPublisher events, MembershipRepository memberships) {
        this.bookings = bookings;
        this.rooms = rooms;
        this.payments = payments;
        this.clock = clock;
        this.events = events;
        this.memberships = memberships;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void refreshQuote(long customerId, int bookingId) {
        long roomId = bookings.findRoomIdByBookingAndCustomer(bookingId, customerId).orElseThrow();
        rooms.lockRoom(roomId);
        Booking booking = bookings.lockOwnedBooking(bookingId, customerId).orElseThrow();
        reprice(customerId, booking);
    }

    private Booking reprice(long customerId, Booking booking) {
        if (booking.status() != BookingStatus.PENDING_PAYMENT || !booking.holdUntil().isAfter(clock.instant())) return booking;
        BigDecimal subtotal = booking.nightlyRate().multiply(BigDecimal.valueOf(booking.dates().nights()))
            .multiply(BigDecimal.valueOf(booking.roomQuantity()));
        BigDecimal current = Rules.charge(subtotal, memberships.details(customerId).discountFactor());
        return current.compareTo(booking.quotedTotal()) < 0 ? bookings.updatePendingQuote(booking.id(), current) : booking;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Receipt pay(long customerId, int bookingId, BigDecimal amount, String method) {
        long roomId = bookings.findRoomIdByBookingAndCustomer(bookingId, customerId).orElseThrow();
        Room room = rooms.lockRoom(roomId);
        Booking booking = bookings.lockOwnedBooking(bookingId, customerId).orElseThrow();
        var prior = payments.findSuccess(bookingId);
        if (prior.isPresent()) {
            return prior.get().receipt();
        }
        Instant now = clock.instant();
        Rules.require(booking.status() == BookingStatus.PENDING_PAYMENT && booking.holdUntil().isAfter(now),
            "The booking hold has expired.");
        // Recheck the current capacity against the held guest count before invoking the simulator.
        Rules.require(room.isBookable(booking.guestCount()) && bookings.recheckAvailability(bookingId, now),
            "The room is no longer available for this stay.");
        BigDecimal submitted = Rules.money(amount);
        BigDecimal priorQuote = booking.quotedTotal();
        booking = reprice(customerId, booking);
        Rules.require(submitted.compareTo(priorQuote) == 0 || submitted.compareTo(booking.quotedTotal()) == 0,
            "Amount must equal the booking total. Refresh the payment page.");
        Payment payment = new Payment(bookingId, bookingId, booking.quotedTotal().doubleValue(), method);
        Rules.require(payment.processPayment(), "The simulated payment failed. You can retry before the hold expires.");
        Instant paidAt = clock.instant();
        Rules.require(booking.holdUntil().isAfter(paidAt), "The booking hold has expired.");
        PaymentRecord record = payments.saveSuccess(bookingId, booking.quotedTotal(), method, paidAt);
        bookings.confirm(bookingId, paidAt);
        events.publishEvent(new BookingConfirmed(bookingId));
        return record.receipt();
    }
}
