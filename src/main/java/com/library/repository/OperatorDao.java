package com.library.repository;

import com.library.model.Administrator;

import java.sql.SQLException;

@FunctionalInterface
public interface OperatorDao {
    // The database assigns the ID and fixes the role to Operator.
    int insert(Administrator admin, String firstName, String lastName,
               String email, String passwordHash) throws SQLException;
}
