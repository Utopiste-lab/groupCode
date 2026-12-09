package group8.resort.scheduler;

import group8.resort.service.PaymentService.BookingConfirmed;
import group8.resort.service.ReminderService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.Async;
import org.springframework.transaction.event.TransactionalEventListener;

@Configuration
@EnableScheduling
@EnableAsync
@ConditionalOnProperty(name = "resort.jobs.enabled", havingValue = "true")
public class JobConfiguration {
    private final ReminderService reminders;

    public JobConfiguration(ReminderService reminders) {
        this.reminders = reminders;
    }

    @Async
    @TransactionalEventListener
    public void afterPayment(BookingConfirmed confirmation) {
        try {
            reminders.catchUpCheck(confirmation.bookingId());
        } catch (RuntimeException error) {
            org.slf4j.LoggerFactory.getLogger(getClass()).warn(
                "Catch-up could not persist reminder outcome for booking {}", confirmation.bookingId());
        }
    }
}
