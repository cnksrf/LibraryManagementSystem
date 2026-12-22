package com.library.database;

import java.io.Console;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;

public final class DatabaseConnection {

    // Local Oracle XE instance. XE is the SID shown in SQL Developer.
    private static final String URL = "jdbc:oracle:thin:@localhost:1521:XE";

    private DatabaseConnection() {
    }

    // The caller closes the connection using try-with-resources.
    public static Connection getConnection(String username, String password)
            throws SQLException {
        return DriverManager.getConnection(URL, username, password);
    }

    // Run this check separately from the JavaFX application.
    public static void main(String[] args) throws SQLException, ClassNotFoundException {
        Class.forName("oracle.jdbc.OracleDriver");

        Console console = System.console();
        if (console == null) {
            throw new IllegalStateException("Run the check in an interactive terminal.");
        }

        String username = console.readLine("Oracle username: ");
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Enter the database username from SQL Developer.");
        }

        char[] password = console.readPassword("Oracle password: ");
        if (password == null || password.length == 0) {
            throw new IllegalArgumentException("A database password is required.");
        }

        Connection connection;
        try {
            connection = getConnection(username.strip(), new String(password));
        } finally {
            Arrays.fill(password, '\0');
        }

        try (connection) {
            System.out.println("Oracle connection OK");
            System.out.println("Database: " + connection.getMetaData().getDatabaseProductVersion());
            printCatalogCounts(connection);
        }
    }

    private static void printCatalogCounts(Connection connection) throws SQLException {
        String sql = """
                SELECT (SELECT COUNT(*) FROM BOOKS) AS book_count,
                       (SELECT COUNT(*) FROM BOOK_COPIES) AS copy_count
                FROM DUAL
                """;

        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            if (!result.next()) {
                throw new SQLException("No catalog counts returned.");
            }
            System.out.println("BOOKS: " + result.getLong("book_count"));
            System.out.println("BOOK_COPIES: " + result.getLong("copy_count"));
        }
    }
}
