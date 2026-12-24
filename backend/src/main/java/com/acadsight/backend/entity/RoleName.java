package com.acadsight.backend.entity;

/**
 * The agreed roles. Rows with these names are seeded by Flyway migration V2;
 * the roles table itself is kept as the persistence model.
 */
public enum RoleName {
    ADMIN,
    TEACHER,
    STUDENT
}
