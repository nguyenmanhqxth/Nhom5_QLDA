package qltv.com.repository;
import qltv.com.entity.BorrowDetail;
import org.springframework.data.jpa.repository.JpaRepository;
public interface BorrowDetailRepository extends JpaRepository<BorrowDetail,Long> {
    boolean existsByBookId(Long id);
}
