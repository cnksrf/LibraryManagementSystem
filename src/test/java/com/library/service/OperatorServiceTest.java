package com.library.service;

import com.library.model.Administrator;
import com.library.model.Operator;
import com.library.model.Reader;
import com.library.repository.OperatorDao;
import com.library.util.PasswordUtil;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OperatorServiceTest {
    private final Administrator admin = new Administrator(7, "Demo Admin", "admin@example.invalid");
    private final String secret = UUID.randomUUID().toString();
    private final String email = "staff@example.invalid";
    private final OperatorService rejectWrites = new OperatorService((a, first, last, mail, hash) -> {
        throw new AssertionError("Rejected input must not reach Oracle.");
    });

    @Test
    void createsOperatorWithNormalizedEmailAndDatabaseId() throws SQLException {
        OperatorDao dao = (actor, first, last, address, hash) -> {
            assertSame(admin, actor);
            assertEquals("Ada", first);
            assertEquals("Kaya", last);
            assertEquals(email, address);
            assertFalse(secret.equals(hash));
            assertTrue(PasswordUtil.verifyPassword(secret, hash));
            return 42;
        };
        Operator created = new OperatorService(dao).create(
                admin, " Ada ", " Kaya ", " STAFF@example.INVALID ", secret, secret);
        assertEquals(42, created.getId());
        assertEquals("Ada Kaya", created.getName());
        assertEquals(email, created.getEmail());
        assertEquals("Operator", created.getRole());
    }

    @Test
    void deniesNonAdministratorsBeforeOpeningAConnection() {
        assertThrows(SecurityException.class, () -> rejectWrites.create(
                new Reader(1, "A Reader", "reader@example.invalid"), "A", "B", email, secret, secret));
        assertThrows(SecurityException.class, () -> rejectWrites.create(
                new Operator(2, "A Staff", email), "A", "B", email, secret, secret));
        assertThrows(SecurityException.class, () -> rejectWrites.create(
                null, "A", "B", email, secret, secret));
    }

    @Test
    void rejectsBlankNamesAndInvalidEmail() {
        assertThrows(IllegalArgumentException.class, () ->
                rejectWrites.create(admin, " ", "Kaya", email, secret, secret));
        assertThrows(IllegalArgumentException.class, () ->
                rejectWrites.create(admin, "Ada", null, email, secret, secret));
        assertThrows(IllegalArgumentException.class, () ->
                rejectWrites.create(admin, "Ada", "Kaya", "a@bad..test", secret, secret));
    }

    @Test
    void rejectsInvalidPasswordsBeforeWriting() {
        for (String invalid : new String[]{null, "x".repeat(14), " ".repeat(15), "x".repeat(129)}) {
            assertThrows(IllegalArgumentException.class, () ->
                    rejectWrites.create(admin, "Ada", "Kaya", email, invalid, invalid));
        }
        assertThrows(IllegalArgumentException.class, () ->
                rejectWrites.create(admin, "Ada", "Kaya", email, secret, secret + "x"));
    }

    @Test
    void doesNotReportSuccessOnDuplicateEmail() {
        SQLException duplicate = new SQLException("Duplicate", "72000", 20404);
        OperatorService service = new OperatorService((a, first, last, mail, hash) -> {
            throw duplicate;
        });
        SQLException result = assertThrows(SQLException.class,
                () -> service.create(admin, "Ada", "Kaya", email, secret, secret));
        assertSame(duplicate, result);
    }
}
