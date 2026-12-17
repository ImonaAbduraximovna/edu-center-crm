package uz.imona.educenter.auth;

import java.util.List;
import org.springframework.security.oauth2.jwt.Jwt;

/** What a request is allowed to see, read from the caller's token. */
public record CurrentUser(String username, Role role, Long teacherId) {

    public static CurrentUser from(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        Role role = Role.valueOf(roles.get(0));
        Object teacherClaim = jwt.getClaims().get("teacherId");
        Long teacherId = teacherClaim instanceof Number number ? number.longValue() : null;
        return new CurrentUser(jwt.getSubject(), role, teacherId);
    }

    public boolean isTeacher() {
        return role == Role.TEACHER;
    }
}
