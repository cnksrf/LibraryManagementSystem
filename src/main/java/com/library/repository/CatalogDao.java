package com.library.repository;

import com.library.model.CatalogBook;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

// Reads the catalog, including availability for each title.
public interface CatalogDao {
    List<CatalogBook> findAll() throws SQLException;

    Optional<CatalogBook> findById(int bookId) throws SQLException;
}
