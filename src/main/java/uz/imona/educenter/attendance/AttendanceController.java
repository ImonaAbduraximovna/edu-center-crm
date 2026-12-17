package uz.imona.educenter.attendance;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.imona.educenter.attendance.AttendanceService.LessonSheet;
import uz.imona.educenter.attendance.AttendanceService.MonthSheet;
import uz.imona.educenter.auth.CurrentUser;

@RestController
@RequestMapping("/api/groups/{groupId}/attendance")
public class AttendanceController {

    private final AttendanceService service;

    public AttendanceController(AttendanceService service) {
        this.service = service;
    }

    @PutMapping
    public LessonSheet mark(@PathVariable Long groupId,
                            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                            @Valid @RequestBody @NotEmpty List<@Valid Mark> marks,
                            @AuthenticationPrincipal Jwt jwt) {
        Map<Long, Boolean> presence = new LinkedHashMap<>();
        marks.forEach(m -> presence.put(m.studentId(), m.present()));
        return service.mark(groupId, date, presence, CurrentUser.from(jwt));
    }

    @GetMapping
    public MonthSheet month(@PathVariable Long groupId,
                            @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
                            @AuthenticationPrincipal Jwt jwt) {
        return service.month(groupId, month, CurrentUser.from(jwt));
    }

    public record Mark(@NotNull Long studentId, @NotNull Boolean present) {
    }
}
