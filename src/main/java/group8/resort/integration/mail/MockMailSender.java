package group8.resort.integration.mail;

import group8.resort.domain.ReminderMessage;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "resort.mail.mode", havingValue = "mock")
public class MockMailSender implements MailSender {
    @Override
    public void send(ReminderMessage message) {
        LoggerFactory.getLogger(getClass()).info("Mock SMTP accepted reminder for booking {}", message.bookingId());
    }
}
