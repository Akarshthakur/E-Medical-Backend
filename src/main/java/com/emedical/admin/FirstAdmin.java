package com.emedical.admin;

import com.emedical.auth.Role;
import com.emedical.auth.UserEntity;
import com.emedical.auth.UserRepository;
import com.emedical.common.Checks;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the first admin from ADMIN_EMAIL and ADMIN_PASSWORD. It never changes an existing account. */
@Component
public class FirstAdmin implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(FirstAdmin.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public FirstAdmin(UserRepository users, PasswordEncoder passwordEncoder,
            @Value("${emedical.admin.email:}") String email,
            @Value("${emedical.admin.password:}") String password) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.email = email.trim().toLowerCase(Locale.ROOT);
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isEmpty() || password.isEmpty()) {
            return;
        }
        users.findByEmail(email).ifPresentOrElse(user -> {
            if (user.getRole() != Role.ADMIN) {
                LOG.warn("ADMIN_EMAIL belongs to an account that is not an admin. No admin was created.");
            }
        }, () -> {
            Checks.password(password);
            users.save(new UserEntity(email, passwordEncoder.encode(password), "Hospital Admin", "", Role.ADMIN));
            LOG.info("First admin account created.");
        });
    }
}
