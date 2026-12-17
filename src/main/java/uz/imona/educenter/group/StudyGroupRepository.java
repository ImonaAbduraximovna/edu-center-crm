package uz.imona.educenter.group;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudyGroupRepository extends JpaRepository<StudyGroup, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from StudyGroup g where g.id = :id")
    Optional<StudyGroup> lockById(@Param("id") Long id);

    /** Active groups that share the room or the teacher: the only ones that can clash. */
    @Query("""
            select g from StudyGroup g
            where g.status = :status
              and (g.room.id = :roomId or g.teacher.id = :teacherId)
            """)
    List<StudyGroup> findSharingRoomOrTeacher(@Param("roomId") Long roomId, @Param("teacherId") Long teacherId,
                                              @Param("status") StudyGroup.Status status);

    default List<StudyGroup> findActiveSharingRoomOrTeacher(Long roomId, Long teacherId) {
        return findSharingRoomOrTeacher(roomId, teacherId, StudyGroup.Status.ACTIVE);
    }

    @Query("""
            select g from StudyGroup g join fetch g.course join fetch g.teacher join fetch g.room
            order by g.name
            """)
    List<StudyGroup> findAllWithDetails();

    @Query("""
            select g from StudyGroup g join fetch g.course join fetch g.teacher t join fetch g.room
            where t.id = :teacherId
            order by g.name
            """)
    List<StudyGroup> findAllForTeacher(@Param("teacherId") Long teacherId);
}
