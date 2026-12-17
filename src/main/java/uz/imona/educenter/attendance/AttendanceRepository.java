package uz.imona.educenter.attendance;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    @Query("""
            select a from Attendance a join fetch a.student
            where a.group.id = :groupId and a.lessonDate >= :from and a.lessonDate <= :to
            """)
    List<Attendance> findForGroup(@Param("groupId") Long groupId, @Param("from") LocalDate from,
                                  @Param("to") LocalDate to);
}
