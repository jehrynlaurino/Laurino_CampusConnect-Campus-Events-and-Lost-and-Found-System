package com.campusconnect.auth;

import com.campusconnect.common.ApiException;
import com.campusconnect.user.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Locale;

@Service
public class AccountService {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final PasswordResetTokenRepository resetTokens;
    private final SessionInvalidationService sessions;
    private final String allowedDomain;

    public AccountService(UserRepository users, PasswordEncoder passwords, PasswordResetTokenRepository resetTokens,
                          SessionInvalidationService sessions,
                          @Value("${app.allowed-email-domain:}") String allowedDomain) {
        this.users = users;
        this.passwords = passwords;
        this.resetTokens = resetTokens;
        this.sessions = sessions;
        this.allowedDomain = allowedDomain.strip().toLowerCase(Locale.ROOT).replaceFirst("^@", "");
    }

    @Transactional
    public UserResponse register(AuthDtos.RegisterRequest req) {
        if (!req.password().equals(req.confirmPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password confirmation does not match.");
        }
        String email = req.email().strip().toLowerCase(Locale.ROOT);
        if (!allowedDomain.isBlank() && !email.endsWith("@" + allowedDomain)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Use your approved campus email address.");
        }
        if (users.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "This email address is already registered.");
        }
        AppUser user = users.save(new AppUser(AuthDtos.validName(req.fullName()), email,
            passwords.encode(AuthDtos.encodablePassword(req.password())), Role.MEMBER));
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public AppUser requireUser(String email) {
        AppUser user = users.findByEmail(email).orElseThrow(() ->
            new ApiException(HttpStatus.UNAUTHORIZED, "Please log in."));
        if (!user.isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Your account has been deactivated.");
        }
        return user;
    }

    private AppUser lockedActiveUser(String email) {
        return users.findLockedByEmail(email).filter(AppUser::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in again."));
    }

    @Transactional
    public UserResponse updateProfile(String email, AuthDtos.ProfileRequest req) {
        AppUser user = lockedActiveUser(email);
        user.setFullName(AuthDtos.validName(req.fullName()));
        return UserResponse.from(users.save(user));
    }

    @Transactional
    public void changePassword(String email, AuthDtos.PasswordRequest req) {
        AppUser user = lockedActiveUser(email);
        if (!req.newPassword().equals(req.confirmNewPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "New password confirmation does not match.");
        }
        if (!passwords.matches(req.currentPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }
        if (req.currentPassword().equals(req.newPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Use a different new password.");
        }
        user.setPasswordHash(passwords.encode(AuthDtos.encodablePassword(req.newPassword())));
        user.bumpCredentialVersion();
        users.save(user);
        resetTokens.invalidateActiveByUserId(user.getId(), java.time.Instant.now());
        sessions.invalidateUserSessions(user.getEmail());
    }
}
