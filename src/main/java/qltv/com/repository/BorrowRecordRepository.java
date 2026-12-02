package qltv.com.repository;
import qltv.com.entity.BorrowRecord;
import java.util.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface BorrowRecordRepository extends JpaRepository<BorrowRecord,Long> {
    @EntityGraph(attributePaths={"details","details.book","details.book.category","reader","reader.user","confirmedBy"})
    @Query("select distinct r from BorrowRecord r order by r.createdAt desc") List<BorrowRecord> findAllWithDetails();
    @EntityGraph(attributePaths={"details","details.book","reader","reader.user","confirmedBy"})
    @Query("select distinct r from BorrowRecord r where r.reader.id=:id order by r.createdAt desc") List<BorrowRecord> findByReaderId(@Param("id") Long id);
    @EntityGraph(attributePaths={"details","details.book","reader","reader.user","confirmedBy"})
    @Query("select r from BorrowRecord r where r.id=:id") Optional<BorrowRecord> findDetailed(@Param("id") Long id);
    @Query("select r.reader.user.id from BorrowRecord r where r.id=:id") Optional<Long> findReaderUserId(@Param("id") Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select r from BorrowRecord r where r.id=:id") Optional<BorrowRecord> lockById(@Param("id") Long id);
}
