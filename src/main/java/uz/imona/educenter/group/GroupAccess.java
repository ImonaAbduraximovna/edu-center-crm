package uz.imona.educenter.group;

import org.springframework.security.access.AccessDeniedException;
import uz.imona.educenter.auth.CurrentUser;

/** Teachers may work only with their own groups; staff roles see all of them. */
public final class GroupAccess {

    private GroupAccess() {
    }

    public static void checkTeacher(StudyGroup group, CurrentUser user) {
        if (user.isTeacher() && !group.getTeacher().getId().equals(user.teacherId())) {
            throw new AccessDeniedException("This group belongs to another teacher");
        }
    }
}
