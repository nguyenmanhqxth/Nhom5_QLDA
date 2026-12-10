package qltv.com.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import qltv.com.entity.Reader;
import java.util.Optional;

public interface ReaderRepository extends JpaRepository<Reader, Long> {
    @Override
    @EntityGraph(attributePaths = "user")
    Page<Reader> findAll(Pageable pageable);

    @EntityGraph(attributePaths = "user")
    @Query("""
        SELECT r FROM Reader r JOIN r.user u
        WHERE LOWER(r.readerCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
           OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
           OR LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%'))
           OR LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%'))
           OR LOWER(u.phone) LIKE LOWER(CONCAT('%', :keyword, '%'))
        """)
    Page<Reader> searchReaders(@Param("keyword") String keyword, Pageable pageable);

    Optional<Reader> findByUserId(Long userId);
    Optional<Reader> findByReaderCode(String readerCode);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Reader r WHERE r.user.id=:userId")
    Optional<Reader> lockByUserId(@Param("userId") Long userId);
    Optional<Reader> findByReaderCodeIgnoreCase(String readerCode);

}
