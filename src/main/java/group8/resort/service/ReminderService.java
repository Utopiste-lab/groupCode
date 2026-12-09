package group8.resort.service;

import group8.resort.ResortApplication;
import group8.resort.domain.*;
import group8.resort.integration.mail.*;
import group8.resort.repository.*;
import java.time.*;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ReminderService {
    private static final Logger LOG = LoggerFactory.getLogger(ReminderService.class);
    private final BookingRepository bookings;
    private final ReminderRepository reminders;
    private final PaymentRepository payments;
    private final MailSender mail;
    private final Clock clock;
    private final String contact;

    public ReminderService(BookingRepository bookings, ReminderRepository reminders, PaymentRepository payments, MailSender mail,
                           Clock clock, @Value("${resort.mail.contact}") String contact) {
        this.bookings = bookings;
        this.reminders = reminders;
        this.payments = payments;
        this.mail = mail;
        this.clock = clock;
        this.contact = contact;
    }

    public void runDueChecks(Instant now) {
        for (ReminderLog expired : reminders.findExpiredLeases(now)) {
            if (reminders.expireAmbiguousLease(expired.bookingId(), expired.leaseToken(), now)) {
                LOG.warn("Expired reminder lease for booking {}. SMTP outcome unknown.", expired.bookingId());
            }
        }
        for (ReminderLog retry : reminders.findDueRetries(now)) {
            bookings.findById(retry.bookingId()).ifPresent(this::dispatch);
        }
        for (Booking booking : bookings.findConfirmedCheckingInTomorrow(tomorrow(now))) {
            dispatch(booking);
        }
    }

    public void catchUpCheck(int bookingId) {
        LocalDate today = clock.instant().atZone(ResortApplication.BUSINESS_ZONE).toLocalDate();
        bookings.findById(bookingId)
            .filter(booking -> booking.status() == BookingStatus.CONFIRMED && eligibleForCatchUp(booking, today))
            .ifPresent(this::dispatch);
    }

    private boolean eligibleForCatchUp(Booking booking, LocalDate today) {
        LocalDate arrival = booking.dates().checkIn();
        if (arrival.equals(today.plusDays(1))) {
            return true;
        }
        // The post-commit worker may start just after business midnight.
        return arrival.equals(today) && payments.findSuccess(booking.id())
            .filter(payment -> arrival.equals(tomorrow(payment.paidAt())))
            .isPresent();
    }

    private void dispatch(Booking booking) {
        Instant claimAt = clock.instant();
        String token = UUID.randomUUID().toString();
        int id = booking.id();
        var claim = reminders.createIfAbsentAndClaim(id, token, claimAt.plusSeconds(120), claimAt);
        if (claim.isEmpty()) {
            return;
        }
        String body = "Booking %d, room %s%nCheck-in %s%nCheck-out %s%n%s".formatted(
            id, booking.roomNumber(), booking.dates().checkIn(), booking.dates().checkOut(), contact);
        try {
            mail.send(new ReminderMessage(id, booking.contactEmail(), "Resort arrival reminder", body));
        } catch (RuntimeException failure) {
            boolean definite = failure instanceof MailFailure outcome && outcome.definite();
            String error = definite ? "SMTP dispatch rejected." : "SMTP outcome unknown. Review required.";
            if (definite && claim.get().getAttemptCount() < 4) {
                reminders.recordFailureAndScheduleRetry(id, token, error, clock.instant().plusSeconds(600));
            } else if (definite) {
                reminders.markFailed(id, token, error);
            } else {
                reminders.markDeliveryUnknown(id, token, error);
            }
            LOG.warn("Reminder attempt {} for booking {}. {}", claim.get().getAttemptCount(), id, error);
            return;
        }
        reminders.markSent(id, token, clock.instant());
    }

    private LocalDate tomorrow(Instant now) {
        return now.atZone(ResortApplication.BUSINESS_ZONE).toLocalDate().plusDays(1);
    }
}
