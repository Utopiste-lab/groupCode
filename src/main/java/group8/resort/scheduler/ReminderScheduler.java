package group8.resort.scheduler;

import group8.resort.service.ReminderService;
import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "resort.jobs.enabled", havingValue = "true")
public class ReminderScheduler {
    private final ReminderService reminders;
    private final Clock clock;

    public ReminderScheduler(ReminderService reminders, Clock clock) {
        this.reminders = reminders;
        this.clock = clock;
    }

    @Scheduled(fixedDelay = 30_000)
    public void runDueChecks() { reminders.runDueChecks(clock.instant()); }
}
