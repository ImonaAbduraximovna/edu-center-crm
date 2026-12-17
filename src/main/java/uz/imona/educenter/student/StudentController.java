package uz.imona.educenter.student;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDateTime;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.imona.educenter.common.ConflictException;
import uz.imona.educenter.common.NotFoundException;
import uz.imona.educenter.common.PageResponse;
import uz.imona.educenter.payment.PaymentService;
import uz.imona.educenter.payment.PaymentService.StudentBalance;

@RestController
@RequestMapping("/api/students")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
public class StudentController {

    private static final String PHONE = "\\+?[0-9]{9,15}";

    private final StudentRepository students;
    private final PaymentService payments;

    public StudentController(StudentRepository students, PaymentService payments) {
        this.students = students;
        this.payments = payments;
    }

    @GetMapping
    public PageResponse<StudentResponse> search(@RequestParam(defaultValue = "") String q,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by("fullName"));
        return PageResponse.of(students.search(q.trim(), pageRequest), StudentResponse::of);
    }

    @GetMapping("/{id}")
    public StudentResponse get(@PathVariable Long id) {
        return StudentResponse.of(students.findById(id).orElseThrow(() -> new NotFoundException("Student", id)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public StudentResponse register(@Valid @RequestBody StudentRequest request) {
        if (students.existsByPhone(request.phone())) {
            throw new ConflictException("A student with phone " + request.phone() + " is already registered");
        }
        return StudentResponse.of(students.save(
                new Student(request.fullName(), request.phone(), request.parentPhone())));
    }

    /** What the student owes, month by month, across all their groups. */
    @GetMapping("/{id}/balance")
    public StudentBalance balance(@PathVariable Long id) {
        return payments.balance(id);
    }

    public record StudentRequest(
            @NotBlank String fullName,
            @NotBlank @Pattern(regexp = PHONE) String phone,
            @Pattern(regexp = PHONE) String parentPhone) {
    }

    public record StudentResponse(Long id, String fullName, String phone, String parentPhone,
                                  LocalDateTime createdAt) {
        static StudentResponse of(Student s) {
            return new StudentResponse(s.getId(), s.getFullName(), s.getPhone(), s.getParentPhone(), s.getCreatedAt());
        }
    }
}
