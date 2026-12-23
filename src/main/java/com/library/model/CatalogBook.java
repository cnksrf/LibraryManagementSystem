package com.library.model;

import java.util.List;

// One catalog entry per book, even when the library holds multiple copies.
public record CatalogBook(int bookId, String title, int totalCopies, int availableCopies,
                          List<String> authors, List<String> categories, int takeoutCopies) {
    public CatalogBook {
        authors = List.copyOf(authors);
        categories = List.copyOf(categories);
    }

    public CatalogBook(int bookId, String title, int totalCopies, int availableCopies,
                       List<String> authors, List<String> categories) {
        this(bookId, title, totalCopies, availableCopies, authors, categories, availableCopies);
    }

    public CatalogBook(int bookId, String title, int totalCopies, int availableCopies) {
        this(bookId, title, totalCopies, availableCopies, List.of(), List.of());
    }

    public boolean isAvailable() {
        return availableCopies > 0;
    }
}
