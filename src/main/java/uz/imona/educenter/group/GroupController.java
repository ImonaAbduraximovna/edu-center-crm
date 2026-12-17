package uz.imona.educenter.group;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.imona.educenter.auth.CurrentUser;
import uz.imona.educenter.group.GroupService.GroupDetails;
import uz.imona.educenter.group.GroupService.GroupView;

@RestController
public class GroupController {

    private final GroupService service;

    public GroupController(GroupService service) {
        this.service = service;
    }

    @PostMapping("/api/groups")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public GroupView create(@Valid @RequestBody GroupRequest r) {
        return service.create(r.name(), r.courseId(), r.teacherId(), r.roomId(), r.days(), r.start(), r.end(),
                r.startDate());
    }

    /** Teachers get only their own groups. */
    @GetMapping("/api/groups")
    public List<GroupView> list(@AuthenticationPrincipal Jwt jwt) {
        return service.list(CurrentUser.from(jwt));
    }

    @GetMapping("/api/groups/{id}")
    public GroupDetails details(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.details(id, CurrentUser.from(jwt));
    }

    @PostMapping("/api/groups/{id}/finish")
    @PreAuthorize("hasRole('ADMIN')")
    public GroupView finish(@PathVariable Long id) {
        return service.finish(id);
    }

    @PostMapping("/api/groups/{id}/enrollments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public GroupDetails.Member enroll(@PathVariable Long id, @Valid @RequestBody EnrollRequest r) {
        return service.enroll(id, r.studentId(), r.joinedOn(), r.discountPercent());
    }

    @PostMapping("/api/enrollments/{id}/leave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public void leave(@PathVariable Long id, @Valid @RequestBody LeaveRequest r) {
        service.leave(id, r.leftOn());
    }

    public record GroupRequest(
            @NotBlank String name,
            @NotNull Long courseId,
            @NotNull Long teacherId,
            @NotNull Long roomId,
            @NotEmpty Set<DayOfWeek> days,
            @NotNull LocalTime start,
            @NotNull LocalTime end,
            @NotNull LocalDate startDate) {
    }

    public record EnrollRequest(@NotNull Long studentId, @NotNull LocalDate joinedOn,
                                @Min(0) @Max(100) int discountPercent) {
    }

    public record LeaveRequest(@NotNull LocalDate leftOn) {
    }
}
