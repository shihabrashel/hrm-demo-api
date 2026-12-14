package com.example.hrm_demo_api.infrastructure.notification.email;

import com.example.hrm_demo_api.service.EmailService;
import jakarta.mail.MessagingException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

@Component
public class SmtpEmailService implements EmailService {

    private final JavaMailSender mailSender;
    private final String from;

    public SmtpEmailService(
            JavaMailSender mailSender,
            @Value("${app.mail.from}") String from
    ) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Override
    public boolean send(String recipient, String subject, String htmlBody) {
        try {
            var message = mailSender.createMimeMessage();

            try {
                var helper = new MimeMessageHelper(message, "UTF-8");
                helper.setFrom(from);
                helper.setTo(recipient);
                helper.setSubject(subject);
                helper.setText(htmlBody, true);
            } catch (MessagingException ex) {
                throw new MailPreparationException("Could not prepare HTML email", ex);
            }

            mailSender.send(message);
            return true;
        }
        catch (Exception ex){
            return  false;
        }
    }
}