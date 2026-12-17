package uz.imona.educenter.catalog;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TeacherRepository extends JpaRepository<Teacher, Long> {

    /** Row lock that serialises scheduling decisions for one teacher. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select x from Teacher x where x.id = :id")
    Optional<Teacher> lockById(@Param("id") Long id);
}
