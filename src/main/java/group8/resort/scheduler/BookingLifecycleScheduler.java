package group8.resort.scheduler;

import group8.resort.ResortApplication;
import group8.resort.service.BookingService;
import java.time.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "resort.jobs.enabled", havingValue = "true")
public class BookingLifecycleScheduler {
    private final BookingService bookings;
    private final Clock clock;

    public BookingLifecycleScheduler(BookingService bookings, Clock clock) {
        this.bookings = bookings;
        this.clock = clock;
    }

    @Scheduled(fixedDelay = 30_000)
    public void runLifecycleTasks() {
        Instant now = clock.instant();
        bookings.expireDueHolds(now);
        bookings.completeDueBookings(LocalDate.ofInstant(now, ResortApplication.BUSINESS_ZONE));
    }
}
