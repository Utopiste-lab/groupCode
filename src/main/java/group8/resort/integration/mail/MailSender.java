package group8.resort.integration.mail;

import group8.resort.domain.ReminderMessage;

public interface MailSender {
    void send(ReminderMessage message);
}
