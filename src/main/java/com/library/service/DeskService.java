package com.library.service;

import com.library.model.Administrator;
import com.library.model.Operator;
import com.library.model.Reader;
import com.library.model.User;
import com.library.model.Desk.*;
import com.library.repository.DeskDao;
import com.library.util.PasswordUtil;
import java.sql.SQLException;
import java.time.Year;
import java.util.List;
import java.util.Locale;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class DeskService {
    private static final Logger LOG = LogManager.getLogger(DeskService.class);
    private final DeskDao dao;

    public DeskService(DeskDao dao) { this.dao = dao; }

    public List<Row> list(User actor, Page page) throws SQLException {
        if (page == null || (page == Page.MY_LOANS ? !(actor instanceof Reader)
                : !(actor instanceof Operator || actor instanceof Administrator))) {
            throw new SecurityException("This report is not available for your role.");
        }
        // Both reader reports use the same snapshot format provided by Oracle.
        return dao.list(actor, page == Page.RATINGS ? Page.READERS : page);
    }

    public void register(String first, String last, String email, String password, String repeat)
            throws SQLException {
        Profile profile = Profile.validate(first, last, email, password, repeat);
        dao.register(profile.first(), profile.last(), profile.email(), PasswordUtil.hashPassword(password));
        LOG.info("Reader application submitted");
    }

    public void request(User actor, Action mode, int bookId) throws SQLException {
        if (!(actor instanceof Reader)) throw new SecurityException("Reader account required.");
        if ((mode != Action.ROOM && mode != Action.TAKEOUT) || bookId <= 0) {
            throw new IllegalArgumentException("Select a title and borrowing mode.");
        }
        try {
            dao.change(actor, mode, bookId);
        } catch (SQLException conflict) {
            // Two readers may have picked the same minimum copy before Oracle locked it.
            // Only a rejected reservation can be replayed, never an uncertain commit.
            if (conflict.getErrorCode() != 20509 || conflict.getSuppressed().length != 0) throw conflict;
            dao.change(actor, mode, bookId);
        }
        LOG.info("Reader {} requested book {} for {}", actor.getId(), bookId, mode);
    }

    public void change(User actor, Page page, Action action, Row row) throws SQLException {
        requireOperator(actor);
        if (action == null || page == null || action.page != page || !action.accepts(row) || row.id() <= 0) {
            throw new IllegalArgumentException("Select an eligible record. Refresh if its status changed.");
        }
        dao.change(actor, action, row.id());
        LOG.info("Operator {} completed {} for record {}", actor.getId(), action, row.id());
    }

    public void add(User actor, Edition book) throws SQLException {
        requireOperator(actor);
        if (book == null || book.year() < 1 || book.year() > Year.now().getValue()) {
            throw new IllegalArgumentException("Enter a valid publication year.");
        }
        Edition clean = new Edition(field(book.inventory(), 50).toUpperCase(Locale.ROOT),
                field(book.title(), 200), field(book.first(), 100), field(book.last(), 100),
                field(book.genre(), 100), book.year());
        dao.add(actor, clean);
        LOG.info("Operator {} registered a copy", actor.getId());
    }

    private static void requireOperator(User actor) {
        if (!(actor instanceof Operator)) throw new SecurityException("Operator access required.");
    }

    private static String field(String raw, int limit) {
        if (raw == null || raw.isBlank() || raw.strip().length() > limit
                || raw.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Complete all fields and check their lengths.");
        }
        return raw.strip();
    }
}
