package com.klef.sdp.entity;

// Roles used for role-based authorization (stored in the JWT as "role" claim)
public enum Role {
    ADMIN,
    MANAGER,
    USER
}
