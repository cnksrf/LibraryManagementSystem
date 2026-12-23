package com.library.repository;

import com.library.model.Desk.*;
import com.library.model.Operator;
import com.library.model.Reader;
import com.library.service.DeskService;
import java.lang.reflect.Proxy;
import java.sql.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class DeskRepositoryTest {
    private final List<String> events = new ArrayList<>();
    private final Map<Integer,Object> binds = new HashMap<>();
    private final Operator user = new Operator(5,"Staff","s@example.org");
    private String sql;
    private boolean conflict;
    private boolean auto = true;
    private boolean row = true;
    private final Set<String> fail = new HashSet<>();

    private <T> T stub(Class<T> type) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy,m,args) -> {
            String name = m.getName();
            events.add(name);
            if (fail.contains(name)) throw new SQLException(name);
            return switch (name) {
                case "getAutoCommit" -> auto;
                case "setAutoCommit" -> { auto=(boolean)args[0]; yield null; }
                case "prepareCall" -> { sql = (String) args[0]; yield stub(CallableStatement.class); }
                case "setString","setInt","registerOutParameter" -> { binds.put((int)args[0],args[1]); yield null; }
                case "commit","rollback","close" -> null;
                case "execute" -> {
                    if (conflict) {
                        conflict=false;
                        throw new SQLException("Refresh and retry","72000",20509);
                    }
                    yield true;
                }
                case "getObject" -> stub(ResultSet.class);
                case "next" -> { boolean r=row; row=false; yield r; }
                case "getInt" -> (int)args[0]==5 ? 2 : 42;
                case "getString" -> List.of("","REQUESTED","The Trial","ROOM").get((int)args[0]-1);
                default -> throw new AssertionError(name);
            };
        }));
    }
    private final DeskRepository repo = new DeskRepository(stub(Connection.class));

    @Test void bindsActorAndTargetAndCommitsOnlyOnce() throws SQLException {
        repo.change(user,Action.ISSUE,34);
        assertEquals(Map.of(1,5,2,"s@example.org",3,"ISSUE",4,34),binds);
        assertEquals(1,Collections.frequency(events,"commit"));
        assertFalse(events.contains("rollback"));
        assertTrue(auto);
    }
    @Test void rollsBackWhenDatabaseRejectsCommand() {
        fail.add("execute");
        assertThrows(SQLException.class,() -> repo.change(user,Action.ISSUE,19));
        assertTrue(events.contains("rollback"));
        assertFalse(events.contains("commit"));
        assertTrue(auto);
    }
    @Test void unresolvedRollbackNeverEnablesAutoCommit() {
        fail.addAll(List.of("commit","rollback"));
        SQLException ex=assertThrows(SQLException.class,()->repo.change(user,Action.ISSUE,19));
        assertEquals("commit",ex.getMessage());
        assertEquals(1,ex.getSuppressed().length);
        assertEquals("close",events.getLast());
        assertFalse(auto);
    }
    @Test void neverCommitsAnExistingTransaction() {
        auto=false;
        assertThrows(SQLException.class,()->repo.register("Ada","K","ada@example.org","hash"));
        assertEquals(List.of("getAutoCommit"),events);
    }
    @Test void separatesDataFromSql() throws SQLException {
        repo.add(user,new Edition("A-01","Reader's diary","A","B","Memoir",2002));
        assertFalse(sql.contains("Reader's diary"));
        assertEquals("Reader's diary",binds.get(4));
        assertEquals(2002,binds.get(8));
    }
    @Test void readsPersonalCursorAndClosesBothResources() throws SQLException {
        var reader = new Reader(2,"Ada","ada@example.org");
        var list=repo.list(reader,Page.MY_LOANS);
        assertEquals(new Row(42,"REQUESTED","The Trial","ROOM",2),list.getFirst());
        assertEquals("MY_LOANS",binds.get(3));
        assertEquals(2,Collections.frequency(events,"close"));
        assertFalse(events.contains("commit"));
    }

    @Test void contentionRollsBackBeforeNextReservationAndCommitsOnlyOnce() throws SQLException {
        conflict=true;
        new DeskService(repo).request(new Reader(8,"Reader","r@example.org"),Action.TAKEOUT,11);
        assertEquals(List.of("execute","rollback","execute","commit"),
                events.stream().filter(Set.of("execute","rollback","commit")::contains).toList());
        assertEquals(Map.of(1,8,2,"r@example.org",3,"TAKEOUT",4,11),binds);
        assertTrue(auto);
    }

    @Test void uncertainRollbackPreventsAnyFurtherReservationOnTheConnection() {
        conflict=true;
        fail.add("rollback");
        var service = new DeskService(repo);
        assertThrows(SQLException.class,() -> service.request(new Reader(8,"Reader","r@example.org"),Action.ROOM,11));
        assertEquals(1,Collections.frequency(events,"execute"));
        assertEquals("close",events.getLast());
        assertFalse(auto);
    }
}
