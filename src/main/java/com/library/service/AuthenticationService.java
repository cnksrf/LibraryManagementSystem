package com.library.service;

import com.library.model.Administrator;
import com.library.model.Operator;
import com.library.model.Reader;
import com.library.model.User;
import com.library.repository.UserRepository;
import com.library.repository.UserRepository.LoginRow;
import com.library.util.PasswordUtil;

import java.sql.SQLException;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

public final class AuthenticationService {
    // Run password verification even for a missing or inactive account.
    private static final String DUMMY_HASH = PasswordUtil.hashPassword(UUID.randomUUID().toString());
    private final UserRepository repository;

    public AuthenticationService(UserRepository repository) {
        this.repository = repository;
    }

    // All rejected credentials have the same result. Database errors propagate.
    public Optional<User> login(String email, String password) throws SQLException {
        if (email == null || email.isBlank() || email.strip().length() > 150
                || password == null || password.isBlank()) {
            return Optional.empty();
        }

        Optional<LoginRow> result = repository.findForLogin(email.strip());
        String hash = result.map(LoginRow::passwordHash).orElse(DUMMY_HASH);
        boolean verified = PasswordUtil.verifyPassword(password, hash);
        if (!verified || result.isEmpty()) {
            return Optional.empty();
        }

        LoginRow row = result.get();
        String name = row.firstName() + " " + row.lastName();
        return switch (row.role().strip().toUpperCase(Locale.ROOT)) {
            case "READER" -> Optional.of(new Reader(row.id(), name, row.email()));
            case "OPERATOR" -> Optional.of(new Operator(row.id(), name, row.email()));
            case "ADMINISTRATOR" -> Optional.of(new Administrator(row.id(), name, row.email()));
            default -> Optional.empty();
        };
    }
}
