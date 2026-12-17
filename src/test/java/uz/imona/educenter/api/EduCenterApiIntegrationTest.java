package uz.imona.educenter.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * A month in the life of a training center, against a real PostgreSQL:
 * scheduling clashes, a full group, attendance by the teacher, tuition and reports.
 */
@Testcontainers
@SpringBootTest(properties = {
        "app.bootstrap.admin-username=admin",
        "app.bootstrap.admin-password=admin-test-pass"
})
@AutoConfigureMockMvc
class EduCenterApiIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    private static final ZoneId ZONE = ZoneId.of("Asia/Tashkent");
    private static final AtomicInteger PHONE = new AtomicInteger(930000000);
    private static final String EVERY_DAY =
            "[\"MONDAY\",\"TUESDAY\",\"WEDNESDAY\",\"THURSDAY\",\"FRIDAY\",\"SATURDAY\",\"SUNDAY\"]";

    @Autowired
    MockMvc mvc;

    @Test
    void unauthenticatedRequestsAreRejected() throws Exception {
        mvc.perform(get("/api/groups")).andExpect(status().isUnauthorized());
    }

    @Test
    void aMonthAtTheCenter() throws Exception {
        String admin = login("admin", "admin-test-pass");
        LocalDate today = LocalDate.now(ZONE);
        YearMonth thisMonth = YearMonth.from(today);
        LocalDate firstOfMonth = thisMonth.atDay(1);

        long roomA = id(call(admin, post("/api/rooms"), "{\"name\":\"Room A\",\"capacity\":2}").expect(status().isCreated()));
        long roomB = id(call(admin, post("/api/rooms"), "{\"name\":\"Room B\",\"capacity\":12}").expect(status().isCreated()));
        long aziz = createTeacher(admin, "Aziz Karimov", "40");
        long laylo = createTeacher(admin, "Laylo Saidova", "50");
        long english = id(call(admin, post("/api/courses"),
                "{\"name\":\"IELTS 6.5\",\"monthlyFee\":600000,\"durationMonths\":6}").expect(status().isCreated()));

        // Scheduling: the room and the teacher can each be in one place at a time.
        long ielts = createGroup(admin, "IELTS-1", english, aziz, roomA, EVERY_DAY, "14:00", "15:30", firstOfMonth)
                .expect(status().isCreated()).id();
        createGroup(admin, "Clash-room", english, laylo, roomA, "[\"MONDAY\"]", "15:00", "16:00", firstOfMonth)
                .expect(status().isConflict());
        createGroup(admin, "Clash-teacher", english, aziz, roomB, "[\"TUESDAY\"]", "15:00", "16:00", firstOfMonth)
                .expect(status().isConflict());
        long lailoGroup = createGroup(admin, "IELTS-2", english, laylo, roomB, EVERY_DAY, "15:30", "17:00",
                firstOfMonth).expect(status().isCreated()).id();

        // Enrollment: two seats in Room A.
        long ali = createStudent(admin, "Ali Valiyev");
        long sevara = createStudent(admin, "Sevara Olimova");
        long bobur = createStudent(admin, "Bobur Rahimov");
        long aliSeat = enroll(admin, ielts, ali, firstOfMonth, 0).expect(status().isCreated()).field("$.enrollmentId");
        long sevaraSeat = enroll(admin, ielts, sevara, firstOfMonth, 50).expect(status().isCreated())
                .field("$.enrollmentId");
        enroll(admin, ielts, ali, firstOfMonth, 0).expect(status().isConflict());
        enroll(admin, ielts, bobur, firstOfMonth, 0).expect(status().isUnprocessableEntity());

        // Attendance: the teacher marks only her own lessons that have already happened.
        call(admin, post("/api/users"), "{\"username\":\"aziz\",\"password\":\"teacher-pass-1\",\"role\":\"TEACHER\","
                + "\"teacherId\":" + aziz + "}").expect(status().isCreated());
        String teacher = login("aziz", "teacher-pass-1");
        String register = "[{\"studentId\":" + ali + ",\"present\":true},{\"studentId\":" + sevara + ",\"present\":false}]";
        call(teacher, put("/api/groups/" + ielts + "/attendance").param("date", today.toString()), register)
                .expect(status().isOk()).expect(jsonPath("$.present").value(1));
        call(teacher, put("/api/groups/" + ielts + "/attendance").param("date", today.plusDays(1).toString()), register)
                .expect(status().isUnprocessableEntity());
        call(teacher, put("/api/groups/" + ielts + "/attendance").param("date", today.toString()),
                "[{\"studentId\":" + bobur + ",\"present\":true}]").expect(status().isUnprocessableEntity());
        call(teacher, put("/api/groups/" + lailoGroup + "/attendance").param("date", today.toString()), register)
                .expect(status().isForbidden());
        String sheet = call(teacher, get("/api/groups/" + ielts + "/attendance").param("month", thisMonth.toString()), null)
                .expect(status().isOk()).body();
        List<Integer> attended = JsonPath.read(sheet, "$.students[?(@.studentId == " + ali + ")].attended");
        assertThat(attended).containsExactly(1);
        List<String> teacherGroups = JsonPath.read(
                call(teacher, get("/api/groups"), null).expect(status().isOk()).body(), "$[*].name");
        assertThat(teacherGroups).containsExactly("IELTS-1");

        // Tuition: full fee for Ali, half for Sevara (50% discount); no overpaying.
        pay(admin, aliSeat, thisMonth, "700000").expect(status().isUnprocessableEntity());
        String aliPaid = pay(admin, aliSeat, thisMonth, "600000").expect(status().isCreated()).body();
        assertThat(money(aliPaid, "$.left")).isEqualByComparingTo("0");
        pay(admin, sevaraSeat, thisMonth, "100000").expect(status().isCreated());

        String balance = call(admin, get("/api/students/" + sevara + "/balance"), null).expect(status().isOk()).body();
        assertThat(money(balance, "$.debt")).isEqualByComparingTo("200000");

        String debtors = call(admin, get("/api/reports/debtors"), null).expect(status().isOk()).body();
        List<Object> sevaraDebt = JsonPath.read(debtors, "$[?(@.studentId == " + sevara + ")].debt");
        List<Object> aliDebt = JsonPath.read(debtors, "$[?(@.studentId == " + ali + ")].debt");
        assertThat(sevaraDebt).hasSize(1);
        assertThat(new BigDecimal(sevaraDebt.get(0).toString())).isEqualByComparingTo("200000");
        assertThat(aliDebt).isEmpty();

        String monthly = call(admin, get("/api/reports/monthly").param("month", thisMonth.toString()), null)
                .expect(status().isOk()).body();
        List<Object> azizPayout = JsonPath.read(monthly, "$.teachers[?(@.teacherId == " + aziz + ")].payout");
        assertThat(new BigDecimal(azizPayout.get(0).toString())).isEqualByComparingTo("280000");

        // Teachers do not take payments.
        call(teacher, post("/api/payments"), "{\"enrollmentId\":" + aliSeat + ",\"month\":\"" + thisMonth
                + "\",\"amount\":1000,\"method\":\"CASH\"}").expect(status().isForbidden());
    }

    // ---- helpers ----

    private String login(String username, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private long createTeacher(String token, String name, String share) throws Exception {
        return id(call(token, post("/api/teachers"), "{\"fullName\":\"" + name + "\",\"phone\":\"+998"
                + PHONE.incrementAndGet() + "\",\"sharePercent\":" + share + "}").expect(status().isCreated()));
    }

    private long createStudent(String token, String name) throws Exception {
        return id(call(token, post("/api/students"), "{\"fullName\":\"" + name + "\",\"phone\":\"+998"
                + PHONE.incrementAndGet() + "\",\"parentPhone\":\"+998" + PHONE.incrementAndGet() + "\"}")
                .expect(status().isCreated()));
    }

    private Call createGroup(String token, String name, long course, long teacher, long room, String days,
                             String start, String end, LocalDate startDate) throws Exception {
        return call(token, post("/api/groups"), "{\"name\":\"" + name + "\",\"courseId\":" + course
                + ",\"teacherId\":" + teacher + ",\"roomId\":" + room + ",\"days\":" + days + ",\"start\":\"" + start
                + "\",\"end\":\"" + end + "\",\"startDate\":\"" + startDate + "\"}");
    }

    private Call enroll(String token, long group, long student, LocalDate joinedOn, int discount) throws Exception {
        return call(token, post("/api/groups/" + group + "/enrollments"), "{\"studentId\":" + student
                + ",\"joinedOn\":\"" + joinedOn + "\",\"discountPercent\":" + discount + "}");
    }

    private Call pay(String token, long enrollment, YearMonth month, String amount) throws Exception {
        return call(token, post("/api/payments"), "{\"enrollmentId\":" + enrollment + ",\"month\":\"" + month
                + "\",\"amount\":" + amount + ",\"method\":\"CASH\"}");
    }

    private Call call(String token, MockHttpServletRequestBuilder request, String json) throws Exception {
        request.header("Authorization", "Bearer " + token);
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return new Call(mvc.perform(request));
    }

    private static long id(Call call) throws Exception {
        return call.id();
    }

    private static BigDecimal money(String json, String path) {
        Object value = JsonPath.read(json, path);
        return new BigDecimal(value.toString());
    }

    private record Call(ResultActions actions) {

        Call expect(ResultMatcher matcher) throws Exception {
            actions.andExpect(matcher);
            return this;
        }

        String body() throws Exception {
            return actions.andReturn().getResponse().getContentAsString();
        }

        long id() throws Exception {
            return field("$.id");
        }

        long field(String path) throws Exception {
            Number value = JsonPath.read(body(), path);
            return value.longValue();
        }
    }
}
