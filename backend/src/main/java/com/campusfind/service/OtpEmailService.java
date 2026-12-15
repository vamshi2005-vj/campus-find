package com.campusfind.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OtpEmailService {
    private static final Logger log = LoggerFactory.getLogger(OtpEmailService.class);
    private final ObjectProvider<JavaMailSender> mailSenders;
    private final String host;
    private final String from;

    public OtpEmailService(ObjectProvider<JavaMailSender> mailSenders,
                           @Value("${spring.mail.host:}") String host,
                           @Value("${campusfind.mail-from:}") String from) {
        this.mailSenders = mailSenders;
        this.host = host;
        this.from = from;
    }

    public void requireConfigured() {
        if (host.isBlank() || from.isBlank() || mailSenders.getIfAvailable() == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Email delivery is not configured. Configure SMTP settings and restart the backend.");
        }
    }

    public void sendOtp(String recipient, String name, String purpose, String otp) {
        requireConfigured();
        var message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(recipient);
        message.setSubject("CampusFind " + purpose + " code");
        message.setText("""
                Hello %s,

                Your CampusFind %s code is: %s

                This code expires in 10 minutes and can only be used once. If you did not request it,
                you can ignore this message.
                """.formatted(name, purpose.toLowerCase(), otp));
        try {
            mailSenders.getObject().send(message);
        } catch (MailException exception) {
            log.error("Failed to deliver CampusFind OTP email");
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Could not deliver the email code. Check SMTP configuration and try again.");
        }
    }
}
