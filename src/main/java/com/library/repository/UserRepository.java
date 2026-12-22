package com.library.repository;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Optional;

// The caller owns the connection. Only one email is looked up at a time.
public final class UserRepository {
    private static final String LOOKUP =
            "BEGIN LIBRARY_OWNER.FIND_LOGIN_USER(?, ?, ?, ?, ?, ?, ?); END;";
    private final Connection connection;

    public UserRepository(Connection connection) {
        this.connection = connection;
    }

    // Keep this internal to login. Never use it as the signed-in user.
    public record LoginRow(int id, String firstName, String lastName,
                           String email, String role, String passwordHash) {
        @Override
        public String toString() {
            return "LoginRow[redacted]";
        }
    }

    public Optional<LoginRow> findForLogin(String email) throws SQLException {
        try (CallableStatement call = connection.prepareCall(LOOKUP)) {
            call.setString(1, email);
            call.registerOutParameter(2, Types.NUMERIC);
            for (int i = 3; i <= 7; i++) {
                call.registerOutParameter(i, Types.VARCHAR);
            }
            call.execute();
            int id = call.getInt(2);
            if (call.wasNull()) {
                return Optional.empty();
            }
            return Optional.of(new LoginRow(id, call.getString(3), call.getString(4),
                    call.getString(5), call.getString(6), call.getString(7)));
        }
    }
}
