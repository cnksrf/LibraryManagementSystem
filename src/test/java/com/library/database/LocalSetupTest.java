package com.library.database;

import com.library.model.BookCatalog;
import com.library.model.CatalogBook;
import com.library.model.DemoAccount;
import com.library.model.Desk.Row;
import com.library.model.Operator;
import com.library.model.Reader;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

final class LocalSetupTest {
    private static BookCatalog seed(int size, int available) {
        return new BookCatalog(IntStream.rangeClosed(1, size)
                .mapToObj(id -> new CatalogBook(id, "Title " + id, 2, available,
                        List.of("Author"), List.of("Category")))
                .toList());
    }

    @Test void bothInstallationsOfferTheSameThreeIdentities() {
        assertEquals(3, DemoAccount.values().length);
        assertEquals("admin@example.com", DemoAccount.ADMIN.email());
        assertEquals("operator@example.com", DemoAccount.OPERATOR.email());
        assertEquals("reader@example.com", DemoAccount.READER.email());
        for (DemoAccount account : DemoAccount.values()) {
            assertEquals(account.type().getSimpleName(), account.role());
        }
    }

    @Test void freshCatalogHasFiveTitlesAndTenAvailableCopies() {
        assertDoesNotThrow(() -> OracleRoleCheck.verifySeed(seed(5, 2)));
        assertThrows(SQLException.class, () -> OracleRoleCheck.verifySeed(seed(4, 2)));
        assertThrows(SQLException.class, () -> OracleRoleCheck.verifySeed(seed(5, 1)));
    }

    @Test void freshCatalogNeedsAuthorAndCategoryLinks() {
        var books = IntStream.rangeClosed(1, 5)
                .mapToObj(id -> new CatalogBook(id, "Title " + id, 2, 2)).toList();
        assertThrows(SQLException.class, () -> OracleRoleCheck.verifySeed(new BookCatalog(books)));
    }

    @Test void existingReaderCanStayPausedButNewReaderMustBeSubscribed() {
        var readers = List.of(new Row(41, "SUBSCRIBED", "Other", "", 41),
                              new Row(63, "INACTIVE", "Demo", "", 63));
        assertDoesNotThrow(() -> OracleRoleCheck.verifyReader(readers, 63, false));
        assertThrows(SQLException.class, () -> OracleRoleCheck.verifyReader(readers, 63, true));
        assertDoesNotThrow(() -> OracleRoleCheck.verifyReader(readers, 41, true));
        assertThrows(SQLException.class, () -> OracleRoleCheck.verifyReader(readers, 70, false));
    }

    @Test void demoMembershipUsesTheGeneratedReaderAndOperatorIds() throws SQLException {
        var statement = new MembershipStatement(1);
        SetupDemoAccounts.insertMembership(statement.connection(), reader, operator);
        assertEquals(Map.of(1, 73, 2, 32), statement.parameters);
        assertTrue(statement.closed);
    }

    @Test void missingMembershipFailsTheSetupTransaction() {
        var statement = new MembershipStatement(0);
        assertThrows(SQLException.class,
                () -> SetupDemoAccounts.insertMembership(statement.connection(), reader, operator));
        assertTrue(statement.closed);
    }

    private final Reader reader = new Reader(73, "Reader", DemoAccount.READER.email());
    private final Operator operator = new Operator(32, "Operator", DemoAccount.OPERATOR.email());

    private static final class MembershipStatement {
        final Map<Integer, Integer> parameters = new HashMap<>();
        final int affected;
        boolean closed;

        MembershipStatement(int affected) { this.affected = affected; }

        Connection connection() {
            return (Connection) Proxy.newProxyInstance(getClass().getClassLoader(),
                    new Class<?>[]{Connection.class}, (proxy, method, args) -> {
                        assertEquals("prepareStatement", method.getName());
                        assertTrue(((String) args[0]).contains("INSERT INTO LIBRARY_OWNER.LIB_MEMBERS"));
                        return Proxy.newProxyInstance(getClass().getClassLoader(),
                                new Class<?>[]{PreparedStatement.class}, (p, call, values) -> switch (call.getName()) {
                                    case "setInt" -> {
                                        parameters.put((int) values[0], (int) values[1]);
                                        yield null;
                                    }
                                    case "executeUpdate" -> affected;
                                    case "close" -> { closed = true; yield null; }
                                    default -> throw new AssertionError(call.getName());
                                });
                    });
        }
    }
}
