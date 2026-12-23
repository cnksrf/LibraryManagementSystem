package com.library.service;

import com.library.model.Administrator;
import com.library.model.Operator;
import com.library.model.User;
import com.library.repository.OperatorDao;
import com.library.util.PasswordUtil;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.sql.SQLException;

public final class OperatorService {
    private static final Logger LOG = LogManager.getLogger(OperatorService.class);
    private final OperatorDao operators;

    public OperatorService(OperatorDao operators) {
        this.operators = operators;
    }

    public Operator create(User actor, String firstName, String lastName, String email,
                           String password, String confirmation) throws SQLException {
        if (!(actor instanceof Administrator admin)) {
            throw new SecurityException("Administrator access required.");
        }
        Profile profile = Profile.validate(firstName, lastName, email, password, confirmation);
        String first = profile.first();
        String last = profile.last();
        String address = profile.email();
        int id = operators.insert(admin, first, last, address, PasswordUtil.hashPassword(password));
        LOG.info("Administrator {} created operator {}", admin.getId(), id);
        return new Operator(id, first + " " + last, address);
    }
}
