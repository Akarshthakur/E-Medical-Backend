package com.emedical.notification;

import com.emedical.auth.UserEntity;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class EmailSender implements NotificationSender {

    private final ObjectProvider<JavaMailSender> mail;
    private final String host;
    private final String from;
    private final String redirectTo;
    private final boolean demo;

    public EmailSender(ObjectProvider<JavaMailSender> mail,
            @Value("${spring.mail.host:}") String host,
            @Value("${emedical.reminders.from}") String from,
            @Value("${emedical.reminders.redirect-to:}") String redirectTo,
            Environment environment) {
        this.mail = mail;
        this.host = host;
        this.from = from;
        this.redirectTo = redirectTo;
        this.demo = environment.acceptsProfiles(Profiles.of("demo"));
    }

    /** The demo people have made-up addresses that may belong to a stranger, so demo mode needs a redirect. */
    @Override
    public boolean isReady() {
        return !host.isBlank() && (!demo || !redirectTo.isBlank());
    }

    @Override
    public void send(UserEntity user, String message) {
        SimpleMailMessage email = new SimpleMailMessage();
        email.setFrom(from);
        email.setTo(redirectTo.isBlank() ? user.getEmail() : redirectTo);
        email.setSubject("Your hospital visit");
        email.setText(message);
        mail.getObject().send(email);
    }
}
