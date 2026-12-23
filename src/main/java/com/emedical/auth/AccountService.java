package com.emedical.auth;

import com.emedical.auth.AuthDtos.SessionResponse;
import com.emedical.auth.AuthDtos.UserSummary;
import com.emedical.common.ApiException;
import com.emedical.common.AuditService;
import com.emedical.common.Checks;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Changes to an existing login. Both changes end the account's earlier logins. */
@Service
public class AccountService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService audit;

    public AccountService(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService,
            AuditService audit) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.audit = audit;
    }

    /** Returns a new token, so only the person who changed the password stays logged in. */
    @Transactional
    public SessionResponse changePassword(UserIdentity identity, String currentPassword, String newPassword) {
        UserEntity user = users.lockById(identity.userId()).orElseThrow(() -> ApiException.notFound("User"));
        if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            // 400 and not 401: the login itself is still good
            throw new ApiException(HttpStatus.BAD_REQUEST, "WRONG_PASSWORD", "Your current password is wrong.");
        }
        Checks.password(newPassword);
        if (newPassword.equals(currentPassword)) {
            throw ApiException.badRequest("Choose a password that is different from the current one.");
        }
        user.changePassword(passwordEncoder.encode(newPassword));
        audit.log(identity, "CHANGE_PASSWORD", "users", user.getId());
        return new SessionResponse(jwtService.createToken(user), UserSummary.from(user));
    }

    /** Staff and doctors only. A disabled person is logged out at their next click. */
    @Transactional
    public void setEnabled(UserIdentity admin, Long id, Boolean enabled) {
        if (enabled == null) {
            throw ApiException.badRequest("Choose enabled or disabled.");
        }
        if (admin.userId().equals(id)) {
            throw ApiException.conflict("OWN_ACCOUNT", "You cannot disable your own account.");
        }
        // Two admins who disable each other at the same moment must not both succeed
        boolean stillAdmin = users.lockAdmins().stream()
                .anyMatch(user -> user.getId().equals(admin.userId()) && user.isEnabled());
        if (!stillAdmin) {
            throw ApiException.forbidden();
        }
        UserEntity user = users.lockById(id).orElseThrow(() -> ApiException.notFound("User"));
        if (user.getRole() == Role.PATIENT) {
            throw ApiException.badRequest("Only staff and doctor accounts can be disabled.");
        }
        if (user.isEnabled() != enabled) {
            user.setEnabled(enabled);
            audit.log(admin, enabled ? "ENABLE" : "DISABLE", "users", id);
        }
    }
}
