package com.emedical.notification;

import com.emedical.auth.UserEntity;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class EmailSender implements NotificationSender {

    private final ObjectProvider<JavaMailSender> mail;
    private final String host;
    private final String from;

    public EmailSender(ObjectProvider<JavaMailSender> mail,
            @Value("${spring.mail.host:}") String host,
            @Value("${emedical.reminders.from}") String from) {
        this.mail = mail;
        this.host = host;
        this.from = from;
    }

    @Override
    public boolean isReady() {
        return !host.isBlank();
    }

    @Override
    public void send(UserEntity user, String message) {
        SimpleMailMessage email = new SimpleMailMessage();
        email.setFrom(from);
        email.setTo(user.getEmail());
        email.setSubject("Your hospital visit");
        email.setText(message);
        mail.getObject().send(email);
    }
}
