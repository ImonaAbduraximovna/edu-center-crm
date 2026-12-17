package uz.imona.educenter.catalog;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Reference data the director sets up once: rooms, teachers and courses. */
@RestController
@RequestMapping("/api")
public class CatalogController {

    private final RoomRepository rooms;
    private final TeacherRepository teachers;
    private final CourseRepository courses;

    public CatalogController(RoomRepository rooms, TeacherRepository teachers, CourseRepository courses) {
        this.rooms = rooms;
        this.teachers = teachers;
        this.courses = courses;
    }

    @GetMapping("/rooms")
    public List<RoomResponse> rooms() {
        return rooms.findAll(Sort.by("name")).stream().map(RoomResponse::of).toList();
    }

    @PostMapping("/rooms")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public RoomResponse createRoom(@Valid @RequestBody RoomRequest request) {
        return RoomResponse.of(rooms.saveAndFlush(new Room(request.name(), request.capacity())));
    }

    @GetMapping("/teachers")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public List<TeacherResponse> teachers() {
        return teachers.findAll(Sort.by("fullName")).stream().map(TeacherResponse::of).toList();
    }

    @PostMapping("/teachers")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public TeacherResponse createTeacher(@Valid @RequestBody TeacherRequest request) {
        return TeacherResponse.of(teachers.saveAndFlush(
                new Teacher(request.fullName(), request.phone(), request.sharePercent())));
    }

    @GetMapping("/courses")
    public List<CourseResponse> courses() {
        return courses.findAll(Sort.by("name")).stream().map(CourseResponse::of).toList();
    }

    @PostMapping("/courses")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public CourseResponse createCourse(@Valid @RequestBody CourseRequest request) {
        return CourseResponse.of(courses.saveAndFlush(
                new Course(request.name(), request.monthlyFee(), request.durationMonths())));
    }

    public record RoomRequest(@NotBlank String name, @Min(1) @Max(200) int capacity) {
    }

    public record RoomResponse(Long id, String name, int capacity) {
        static RoomResponse of(Room room) {
            return new RoomResponse(room.getId(), room.getName(), room.getCapacity());
        }
    }

    public record TeacherRequest(
            @NotBlank String fullName,
            @NotBlank @Pattern(regexp = "\\+?[0-9]{9,15}") String phone,
            @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal sharePercent) {
    }

    public record TeacherResponse(Long id, String fullName, String phone, BigDecimal sharePercent, boolean active) {
        static TeacherResponse of(Teacher t) {
            return new TeacherResponse(t.getId(), t.getFullName(), t.getPhone(), t.getSharePercent(), t.isActive());
        }
    }

    public record CourseRequest(
            @NotBlank String name,
            @NotNull @PositiveOrZero BigDecimal monthlyFee,
            @Min(1) @Max(36) int durationMonths) {
    }

    public record CourseResponse(Long id, String name, BigDecimal monthlyFee, int durationMonths) {
        static CourseResponse of(Course c) {
            return new CourseResponse(c.getId(), c.getName(), c.getMonthlyFee(), c.getDurationMonths());
        }
    }
}
