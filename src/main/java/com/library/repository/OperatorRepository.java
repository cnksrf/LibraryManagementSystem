package com.library.repository;

import com.library.model.Administrator;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Types;

public final class OperatorRepository implements OperatorDao {
    private static final String REGISTER =
            "BEGIN LIBRARY_OWNER.REGISTER_OPERATOR(?, ?, ?, ?, ?, ?, ?); END;";

    @FunctionalInterface
    public interface ConnectionFactory {
        // Each call opens a separate, short-lived management connection.
        Connection open() throws SQLException;
    }

    private final ConnectionFactory connections;

    public OperatorRepository(ConnectionFactory connections) {
        this.connections = connections;
    }

    @Override
    public int insert(Administrator admin, String firstName, String lastName,
                      String email, String passwordHash) throws SQLException {
        try (Connection db = connections.open()) {
            db.setAutoCommit(false);
            try {
                int id;
                try (CallableStatement call = db.prepareCall(REGISTER)) {
                    call.setInt(1, admin.getId());
                    call.setString(2, admin.getEmail());
                    call.setString(3, firstName);
                    call.setString(4, lastName);
                    call.setString(5, email);
                    call.setString(6, passwordHash);
                    call.registerOutParameter(7, Types.NUMERIC);
                    call.execute();
                    id = call.getInt(7);
                    if (call.wasNull() || id <= 0) {
                        throw new SQLException("No operator ID returned.");
                    }
                }
                db.commit();
                return id;
            } catch (SQLException | RuntimeException error) {
                try {
                    db.rollback();
                } catch (SQLException rollbackError) {
                    error.addSuppressed(rollbackError);
                }
                throw error;
            }
        }
    }
}
