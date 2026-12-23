package com.emedical;

import com.emedical.auth.UserEntity;
import com.emedical.notification.EmailSender;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmailSenderTest {

    private final JavaMailSender mail = mock(JavaMailSender.class);

    private EmailSender sender(String host, String redirectTo, String... profiles) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(profiles);
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        beans.addBean("mail", mail);
        return new EmailSender(beans.getBeanProvider(JavaMailSender.class), host, "from@example.com",
                redirectTo, environment);
    }

    @Test
    void demoModeNeverWritesToTheMadeUpAddresses() {
        assertFalse(sender("", "").isReady());
        assertTrue(sender("smtp.example.com", "").isReady());
        assertFalse(sender("smtp.example.com", "", "demo").isReady());
        assertTrue(sender("smtp.example.com", "me@example.com", "demo").isReady());
    }

    @Test
    void redirectReplacesThePatientsAddress() {
        UserEntity user = mock(UserEntity.class);
        when(user.getEmail()).thenReturn("patient@example.com");
        assertArrayEquals(new String[] {"patient@example.com"}, sentTo(sender("smtp.example.com", ""), user, 1));
        assertArrayEquals(new String[] {"me@example.com"},
                sentTo(sender("smtp.example.com", "me@example.com"), user, 2));
    }

    private String[] sentTo(EmailSender sender, UserEntity user, int times) {
        sender.send(user, "Hello");
        ArgumentCaptor<SimpleMailMessage> email = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail, org.mockito.Mockito.times(times)).send(email.capture());
        return email.getValue().getTo();
    }
}
