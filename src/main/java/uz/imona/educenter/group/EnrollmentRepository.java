package uz.imona.educenter.group;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Enrollment e join fetch e.group g join fetch g.course where e.id = :id")
    Optional<Enrollment> lockById(@Param("id") Long id);

    @Query("""
            select count(e) from Enrollment e
            where e.group.id = :groupId and e.status = :status
            """)
    long countInGroup(@Param("groupId") Long groupId, @Param("status") Enrollment.Status status);

    default long countActiveInGroup(Long groupId) {
        return countInGroup(groupId, Enrollment.Status.ACTIVE);
    }

    @Query("""
            select count(e) from Enrollment e
            where e.group.id = :groupId and e.student.id = :studentId and e.status = :status
            """)
    long countForStudent(@Param("groupId") Long groupId, @Param("studentId") Long studentId,
                         @Param("status") Enrollment.Status status);

    default long countActive(Long groupId, Long studentId) {
        return countForStudent(groupId, studentId, Enrollment.Status.ACTIVE);
    }

    @Query("""
            select e from Enrollment e join fetch e.student s
            where e.group.id = :groupId
            order by s.fullName
            """)
    List<Enrollment> findByGroupWithStudents(@Param("groupId") Long groupId);

    @Query("""
            select e from Enrollment e join fetch e.group g join fetch g.course join fetch e.student
            where e.student.id = :studentId
            order by e.joinedOn
            """)
    List<Enrollment> findByStudentWithGroups(@Param("studentId") Long studentId);

    @Query("""
            select e from Enrollment e join fetch e.group g join fetch g.course join fetch g.teacher
            join fetch e.student
            """)
    List<Enrollment> findAllWithDetails();
}
