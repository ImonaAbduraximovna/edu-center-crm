package uz.imona.educenter.payment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    @Query("""
            select coalesce(sum(p.amount), 0) from Payment p
            where p.enrollment.id = :enrollmentId and p.billingMonth = :month
            """)
    BigDecimal paidFor(@Param("enrollmentId") Long enrollmentId, @Param("month") LocalDate month);

    @Query("select p from Payment p where p.enrollment.id in :ids")
    List<Payment> findByEnrollments(@Param("ids") Collection<Long> enrollmentIds);

    @Query("""
            select p from Payment p join fetch p.enrollment e join fetch e.group g join fetch g.teacher
            where p.billingMonth = :month
            """)
    List<Payment> findForMonth(@Param("month") LocalDate month);
}
