package com.example.militaryassetmanagementsystem.domain;

public enum Role {
    /** Full access to all data and operations. */
    ADMIN,
    /** All modules, but only for their assigned base. */
    BASE_COMMANDER,
    /** Purchases and transfers only, for their assigned base. */
    LOGISTICS_OFFICER;

    public String authority() {
        return "ROLE_" + name();
    }
}
