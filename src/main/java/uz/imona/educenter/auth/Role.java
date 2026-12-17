package uz.imona.educenter.auth;

public enum Role {
    /** Owner or director: courses, rooms, teachers, staff accounts, reports. */
    ADMIN,
    /** Front desk: students, enrollments and tuition payments. */
    MANAGER,
    /** Sees only their own groups and marks attendance there. */
    TEACHER
}
