package com.library.repository;

import java.sql.SQLException;
import java.util.Optional;

@FunctionalInterface
public interface LoginDao {
    // An empty result represents an unknown, ambiguous or inactive account.
    Optional<LoginRow> findForLogin(String email) throws SQLException;

    // For password verification only. The signed-in User does not carry the hash.
    record LoginRow(int id, String firstName, String lastName,
                    String email, String role, String passwordHash) {
        @Override
        public String toString() {
            return "LoginRow[redacted]";
        }
    }
}
