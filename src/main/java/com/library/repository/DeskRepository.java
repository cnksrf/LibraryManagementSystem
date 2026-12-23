package com.library.repository;

import com.library.model.Desk.*;
import com.library.model.User;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import oracle.jdbc.OracleTypes;

/** The portal serializes access on one worker. Connections stay open until logout. */
public final class DeskRepository implements DeskDao {
    private static final String API = "BEGIN LIBRARY_OWNER.LIB_DESK_V1.";
    private final Connection db;

    public DeskRepository(Connection db) { this.db = db; }

    @Override
    public List<Row> list(User actor, Page page) throws SQLException {
        var result = new ArrayList<Row>();
        try (var call = db.prepareCall(API + "list_rows(?,?,?,?); END;")) {
            identify(call, actor);
            call.setString(3, page.name());
            call.registerOutParameter(4, OracleTypes.CURSOR);
            call.execute();
            try (ResultSet rs = (ResultSet) call.getObject(4)) {
                while (rs.next()) {
                    result.add(new Row(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getInt(5)));
                }
            }
        }
        return List.copyOf(result);
    }

    @Override
    public void change(User actor, Action action, int target) throws SQLException {
        write("perform_action(?,?,?,?)", c -> {
            identify(c, actor);
            c.setString(3, action.name());
            c.setInt(4, target);
        });
    }

    @Override
    public void register(String first, String last, String email, String hash) throws SQLException {
        write("register_reader(?,?,?,?)", c -> {
            c.setString(1, first);
            c.setString(2, last);
            c.setString(3, email);
            c.setString(4, hash);
        });
    }

    @Override
    public void add(User actor, Edition book) throws SQLException {
        write("add_copy(?,?,?,?,?,?,?,?)", c -> {
            identify(c, actor);
            c.setString(3, book.inventory());
            c.setString(4, book.title());
            c.setString(5, book.first());
            c.setString(6, book.last());
            c.setString(7, book.genre());
            c.setInt(8, book.year());
        });
    }

    private static void identify(CallableStatement call, User actor) throws SQLException {
        call.setInt(1, actor.getId());
        call.setString(2, actor.getEmail());
    }

    @FunctionalInterface
    private interface Binder { void bind(CallableStatement call) throws SQLException; }

    private void write(String procedure, Binder args) throws SQLException {
        if (!db.getAutoCommit()) throw new SQLException("A transaction is already open.");
        db.setAutoCommit(false);
        try {
            try (var call = db.prepareCall(API + procedure + "; END;")) {
                args.bind(call);
                call.execute();
            }
            db.commit();
        } catch (SQLException | RuntimeException error) {
            try {
                db.rollback();
                db.setAutoCommit(true);
            } catch (SQLException cleanup) {
                error.addSuppressed(cleanup);
                // Never re-enable auto-commit on a connection with an unresolved rollback.
                try { db.close(); } catch (SQLException e) { error.addSuppressed(e); }
            }
            throw error;
        }
        db.setAutoCommit(true);
    }
}
