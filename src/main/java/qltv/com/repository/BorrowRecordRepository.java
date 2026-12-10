package qltv.com.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import qltv.com.entity.BorrowRecord;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BorrowRecordRepository extends JpaRepository<BorrowRecord, Long> {
    List<BorrowRecord> findByReaderId(Long readerId);

    @Override
    @EntityGraph(attributePaths = {"book", "reader.user", "staff"})
    Page<BorrowRecord> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"book", "reader.user", "staff"})
    Page<BorrowRecord> findByReaderId(Long readerId, Pageable pageable);

    @EntityGraph(attributePaths = {"book", "reader.user", "staff"})
    Page<BorrowRecord> findByStatus(BorrowRecord.BorrowStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"book", "reader.user", "staff"})
    @Query("SELECT b FROM BorrowRecord b WHERE b.id = :id")
    Optional<BorrowRecord> findDetailedById(@Param("id") Long id);

    long countByStatus(BorrowRecord.BorrowStatus status);
    long countByReaderId(Long readerId);
    long countByReaderIdAndStatus(Long readerId, BorrowRecord.BorrowStatus status);
    boolean existsByReaderId(Long readerId);
    boolean existsByBookId(Long bookId);

    @Query("""
        SELECT COUNT(b) > 0 FROM BorrowRecord b
        WHERE b.book.id = :bookId AND b.status IN :statuses
        """)
    boolean existsByBookIdAndStatusIn(@Param("bookId") Long bookId,
                                      @Param("statuses") Collection<BorrowRecord.BorrowStatus> statuses);

    @Query("""
        SELECT COUNT(b) > 0 FROM BorrowRecord b
        WHERE b.reader.id = :readerId
          AND b.book.id = :bookId
          AND b.status IN :statuses
        """)
    boolean existsByReaderIdAndBookIdAndStatusIn(@Param("readerId") Long readerId,
                                                 @Param("bookId") Long bookId,
                                                 @Param("statuses") Collection<BorrowRecord.BorrowStatus> statuses);

    @Query("""
        SELECT COUNT(b) FROM BorrowRecord b
        WHERE b.reader.id = :readerId AND b.status IN :statuses
        """)
    long countByReaderIdAndStatusIn(@Param("readerId") Long readerId,
                                    @Param("statuses") Collection<BorrowRecord.BorrowStatus> statuses);

    interface ReaderBorrowCount {
        Long getReaderId();
        long getTotal();
    }

    interface StatusCount {
        BorrowRecord.BorrowStatus getStatus();
        long getTotal();
    }

    interface MonthCount {
        Integer getYear();
        Integer getMonth();
        long getTotal();
    }

    interface TopBookCount {
        Long getBookId();
        String getTitle();
        long getTotal();
    }

    @Query("""
        SELECT b.reader.id AS readerId, COUNT(b) AS total FROM BorrowRecord b
        WHERE b.reader.id IN :readerIds AND b.status IN :statuses GROUP BY b.reader.id
        """)
    List<ReaderBorrowCount> countForReadersByStatuses(@Param("readerIds") Collection<Long> readerIds,
                                                      @Param("statuses") Collection<BorrowRecord.BorrowStatus> statuses);

    List<BorrowRecord> findByStatus(BorrowRecord.BorrowStatus status);

    @Query("""
        SELECT COUNT(b) FROM BorrowRecord b
        WHERE b.status = 'BORROWED' AND b.dueDate < :today
        """)
    long countOverdue(@Param("today") LocalDate today);

    @Query("SELECT b.reader.user.id FROM BorrowRecord b WHERE b.id = :id")
    Optional<Long> findReaderUserId(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM BorrowRecord b WHERE b.id = :id")
    Optional<BorrowRecord> lockById(@Param("id") Long id);

    @Query("""
        SELECT COUNT(b) FROM BorrowRecord b
        WHERE b.reader.id = :readerId
          AND b.status = 'BORROWED'
          AND b.dueDate < :today
        """)
    long countOverdueForReader(@Param("readerId") Long readerId, @Param("today") LocalDate today);

    @EntityGraph(attributePaths = {"book"})
    @Query("""
        SELECT b FROM BorrowRecord b
        WHERE b.reader.id = :readerId
          AND b.status = 'BORROWED'
          AND b.dueDate <= :through
        ORDER BY b.dueDate ASC, b.id ASC
        """)
    List<BorrowRecord> findDueAlerts(@Param("readerId") Long readerId, @Param("through") LocalDate through);

    @EntityGraph(attributePaths = {"book", "reader.user", "staff"})
    @Query("""
        SELECT b FROM BorrowRecord b
        WHERE (:status IS NULL OR b.status = :status)
          AND (
              LOWER(COALESCE(b.receiptCode, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR LOWER(COALESCE(b.reader.user.phone, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR LOWER(COALESCE(b.reader.user.fullName, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR LOWER(COALESCE(b.reader.readerCode, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR LOWER(b.book.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
          )
        """)
    Page<BorrowRecord> searchPage(@Param("status") BorrowRecord.BorrowStatus status,
                                  @Param("keyword") String keyword,
                                  Pageable pageable);

    @Query("""
        SELECT COUNT(b) FROM BorrowRecord b
        WHERE (:from IS NULL OR b.createdAt >= :from)
          AND (:until IS NULL OR b.createdAt < :until)
        """)
    long countInPeriod(@Param("from") LocalDateTime from, @Param("until") LocalDateTime until);

    @Query("""
        SELECT COUNT(b) FROM BorrowRecord b
        WHERE b.status IN ('BORROWED', 'RETURNED')
          AND b.borrowDate IS NOT NULL
          AND (:fromDate IS NULL OR b.borrowDate >= :fromDate)
          AND (:toDate IS NULL OR b.borrowDate <= :toDate)
        """)
    long countDeliveredInPeriod(@Param("fromDate") LocalDate fromDate, @Param("toDate") LocalDate toDate);

    @Query("""
        SELECT COUNT(b) FROM BorrowRecord b
        WHERE b.status = 'RETURNED'
          AND b.returnDate IS NOT NULL
          AND (:fromDate IS NULL OR b.returnDate >= :fromDate)
          AND (:toDate IS NULL OR b.returnDate <= :toDate)
        """)
    long countReturnedInPeriod(@Param("fromDate") LocalDate fromDate, @Param("toDate") LocalDate toDate);

    @Query("""
        SELECT b.status AS status, COUNT(b) AS total FROM BorrowRecord b
        WHERE (:from IS NULL OR b.createdAt >= :from)
          AND (:until IS NULL OR b.createdAt < :until)
        GROUP BY b.status
        """)
    List<StatusCount> countStatusesInPeriod(@Param("from") LocalDateTime from,
                                            @Param("until") LocalDateTime until);

    @Query("""
        SELECT YEAR(b.borrowDate) AS year, MONTH(b.borrowDate) AS month, COUNT(b) AS total
        FROM BorrowRecord b
        WHERE b.status IN ('BORROWED', 'RETURNED')
          AND b.borrowDate IS NOT NULL
          AND (:fromDate IS NULL OR b.borrowDate >= :fromDate)
          AND (:toDate IS NULL OR b.borrowDate <= :toDate)
        GROUP BY YEAR(b.borrowDate), MONTH(b.borrowDate)
        ORDER BY YEAR(b.borrowDate), MONTH(b.borrowDate)
        """)
    List<MonthCount> countDeliveredMonthsInPeriod(@Param("fromDate") LocalDate fromDate,
                                                  @Param("toDate") LocalDate toDate);

    @Query("""
        SELECT YEAR(b.returnDate) AS year, MONTH(b.returnDate) AS month, COUNT(b) AS total
        FROM BorrowRecord b
        WHERE b.status = 'RETURNED'
          AND b.returnDate IS NOT NULL
          AND (:fromDate IS NULL OR b.returnDate >= :fromDate)
          AND (:toDate IS NULL OR b.returnDate <= :toDate)
        GROUP BY YEAR(b.returnDate), MONTH(b.returnDate)
        ORDER BY YEAR(b.returnDate), MONTH(b.returnDate)
        """)
    List<MonthCount> countReturnedMonthsInPeriod(@Param("fromDate") LocalDate fromDate,
                                                 @Param("toDate") LocalDate toDate);

    @Query("""
        SELECT b.book.id AS bookId, b.book.title AS title, COUNT(b) AS total
        FROM BorrowRecord b
        WHERE b.status IN ('BORROWED', 'RETURNED')
          AND b.borrowDate IS NOT NULL
          AND (:fromDate IS NULL OR b.borrowDate >= :fromDate)
          AND (:toDate IS NULL OR b.borrowDate <= :toDate)
        GROUP BY b.book.id, b.book.title
        ORDER BY COUNT(b) DESC, b.book.title ASC
        """)
    List<TopBookCount> topDeliveredBooksInPeriod(@Param("fromDate") LocalDate fromDate,
                                                 @Param("toDate") LocalDate toDate,
                                                 Pageable pageable);

    @Query("""
        SELECT COALESCE(SUM(b.borrowFee), 0) FROM BorrowRecord b
        WHERE b.status IN ('BORROWED', 'RETURNED')
          AND b.borrowDate IS NOT NULL
          AND (:fromDate IS NULL OR b.borrowDate >= :fromDate)
          AND (:toDate IS NULL OR b.borrowDate <= :toDate)
        """)
    BigDecimal sumCollectedBorrowFeesInPeriod(@Param("fromDate") LocalDate fromDate,
                                              @Param("toDate") LocalDate toDate);

    @Query("""
        SELECT COALESCE(SUM(b.fineAmount), 0) FROM BorrowRecord b
        WHERE b.status = 'RETURNED'
          AND b.returnDate IS NOT NULL
          AND (:fromDate IS NULL OR b.returnDate >= :fromDate)
          AND (:toDate IS NULL OR b.returnDate <= :toDate)
        """)
    BigDecimal sumCollectedFinesInPeriod(@Param("fromDate") LocalDate fromDate,
                                         @Param("toDate") LocalDate toDate);
}
