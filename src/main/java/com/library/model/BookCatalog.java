package com.library.model;

import java.util.List;

// All counts come from the same catalog query, even when the display is filtered.
public record BookCatalog(List<CatalogBook> books) {
    public BookCatalog {
        books = List.copyOf(books);
    }

    public int totalCopies() {
        return books.stream().mapToInt(CatalogBook::totalCopies).sum();
    }

    public int availableCopies() {
        return books.stream().mapToInt(CatalogBook::availableCopies).sum();
    }

    public long availableTitles() {
        return books.stream().filter(CatalogBook::isAvailable).count();
    }
}
