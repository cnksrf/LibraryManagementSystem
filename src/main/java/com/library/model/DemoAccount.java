package com.library.model;

// Shared by the installer, sign-in menu and integration check. No credentials or access grants.
public enum DemoAccount {
    ADMIN("admin@example.com", "Admin", "Administrator", Administrator.class),
    OPERATOR("operator@example.com", "Operator", "Operator", Operator.class),
    READER("reader@example.com", "Reader", "Reader", Reader.class);

    private final String email;
    private final String displayName;
    private final String role;
    private final Class<? extends User> type;

    DemoAccount(String email, String displayName, String role, Class<? extends User> type) {
        this.email = email;
        this.displayName = displayName;
        this.role = role;
        this.type = type;
    }

    public String email() { return email; }
    public String displayName() { return displayName; }
    public String role() { return role; }
    public Class<? extends User> type() { return type; }
}
