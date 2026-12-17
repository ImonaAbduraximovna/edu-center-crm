package uz.imona.educenter.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.imona.educenter.catalog.TeacherRepository;
import uz.imona.educenter.common.BusinessRuleException;
import uz.imona.educenter.common.ConflictException;
import uz.imona.educenter.common.NotFoundException;

@RestController
public class AuthController {

    private final AppUserRepository users;
    private final TeacherRepository teachers;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokens;

    public AuthController(AppUserRepository users, TeacherRepository teachers,
                          PasswordEncoder passwordEncoder, TokenService tokens) {
        this.users = users;
        this.teachers = teachers;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
    }

    @PostMapping("/api/auth/login")
    public TokenService.TokenResponse login(@Valid @RequestBody LoginRequest request) {
        AppUser user = users.findByUsername(request.username())
                .filter(found -> passwordEncoder.matches(request.password(), found.getPasswordHash()))
                .orElseThrow(() -> new BadCredentialsException("bad credentials"));
        return tokens.issue(user);
    }

    @PostMapping("/api/users")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public UserResponse createUser(@Valid @RequestBody CreateUserRequest request) {
        if (users.existsByUsername(request.username())) {
            throw new ConflictException("Username " + request.username() + " is taken");
        }
        if (request.role() == Role.TEACHER) {
            if (request.teacherId() == null) {
                throw new BusinessRuleException("A TEACHER account must be linked to a teacher");
            }
            if (!teachers.existsById(request.teacherId())) {
                throw new NotFoundException("Teacher", request.teacherId());
            }
        } else if (request.teacherId() != null) {
            throw new BusinessRuleException("Only TEACHER accounts can be linked to a teacher");
        }
        AppUser saved = users.save(new AppUser(request.username(),
                passwordEncoder.encode(request.password()), request.role(), request.teacherId()));
        return new UserResponse(saved.getId(), saved.getUsername(), saved.getRole(), saved.getTeacherId());
    }

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {
    }

    public record CreateUserRequest(
            @NotBlank @Size(min = 3, max = 50) String username,
            @NotBlank @Size(min = 8, max = 72) String password,
            @NotNull Role role,
            Long teacherId) {
    }

    public record UserResponse(Long id, String username, Role role, Long teacherId) {
    }
}
