package notification_service.service;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger log =
            LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;

    @Value("${fincore.email.enabled}")
    private boolean emailEnabled;

    @Value("${spring.mail.username}")
    private String fromAddress;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @PostConstruct
    public void init() {
        if (emailEnabled) {
            log.info("Email sending ENABLED, from address: {}", fromAddress);
        } else {
            log.info("Email sending DISABLED - messages will be logged only");
        }
    }

    public void send(String to, String subject, String body) {

        if (!emailEnabled) {
            log.info("[EMAIL SIMULATED] to={} subject={}", to, subject);
            log.info("[EMAIL BODY] {}", body);
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);

        mailSender.send(message);
        log.info("Email sent to {}", to);
    }
}