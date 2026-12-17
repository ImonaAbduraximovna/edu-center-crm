package uz.imona.educenter.student;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentRepository extends JpaRepository<Student, Long> {

    boolean existsByPhone(String phone);

    @Query("""
            select s from Student s
            where lower(s.fullName) like lower(concat('%', :q, '%'))
               or s.phone like concat('%', :q, '%')
               or s.parentPhone like concat('%', :q, '%')
            """)
    Page<Student> search(@Param("q") String query, Pageable pageable);
}
