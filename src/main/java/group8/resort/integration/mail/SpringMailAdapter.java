package group8.resort.integration.mail;

import group8.resort.domain.ReminderMessage;
import org.eclipse.angus.mail.smtp.SMTPAddressFailedException;
import org.eclipse.angus.mail.smtp.SMTPSendFailedException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "resort.mail.mode", havingValue = "smtp")
public class SpringMailAdapter implements MailSender {
    private final JavaMailSender transport;
    private final String from;

    public SpringMailAdapter(JavaMailSender transport, @Value("${spring.mail.username}") String from) {
        if (from.isBlank()) {
            throw new IllegalStateException("Set the SMTP username when using SMTP mode.");
        }
        this.transport = transport;
        this.from = from;
    }

    @Override
    public void send(ReminderMessage reminder) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(reminder.to());
        message.setSubject(reminder.subject());
        message.setText(reminder.body());
        try {
            transport.send(message);
        } catch (MailException failure) {
            boolean rejected = failure instanceof MailAuthenticationException || failure instanceof MailParseException;
            if (failure instanceof MailSendException sendFailure) {
                Exception[] outcomes = sendFailure.getMessageExceptions();
                rejected = outcomes.length == 0 ? rejected(sendFailure.getCause())
                    : java.util.Arrays.stream(outcomes).allMatch(SpringMailAdapter::rejected);
            }
            throw new MailFailure(rejected);
        }
    }

    private static boolean rejected(Throwable failure) {
        while (failure != null) {
            if (failure instanceof java.net.ConnectException) {
                return true;
            }
            if (failure instanceof SMTPAddressFailedException address) {
                return address.getReturnCode() >= 400 && address.getReturnCode() < 600;
            }
            if (failure instanceof SMTPSendFailedException send) {
                return send.getReturnCode() >= 400 && send.getReturnCode() < 600;
            }
            failure = failure.getCause();
        }
        return false;
    }
}
