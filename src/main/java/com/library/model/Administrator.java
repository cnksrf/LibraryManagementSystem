package com.library.model;

// Represents a library administrator.
public class Administrator extends User {

    public Administrator(int id, String name, String email) {
        super(id, name, email, "Administrator");
    }
}