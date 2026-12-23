package com.library.repository;

import com.library.model.Desk.*;
import com.library.model.User;
import java.sql.SQLException;
import java.util.List;

public interface DeskDao {
    List<Row> list(User actor, Page page) throws SQLException;
    void change(User actor, Action action, int target) throws SQLException;
    void register(String first, String last, String email, String hash) throws SQLException;
    void add(User actor, Edition book) throws SQLException;
}
