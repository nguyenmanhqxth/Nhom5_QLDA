package qltv.com.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;

import qltv.com.entity.Book;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface BookRepository extends JpaRepository<Book, Long> {
    List<Book> findByTitleContainingIgnoreCase(String title);

    @EntityGraph(attributePaths = "category")
    Page<Book> findByTitleContainingIgnoreCase(String title, Pageable pageable);

    @EntityGraph(attributePaths = "category")
    @Query("""
        SELECT b FROM Book b LEFT JOIN b.category c
        WHERE (:keyword IS NULL OR LOWER(b.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
            OR LOWER(b.author) LIKE LOWER(CONCAT('%', :keyword, '%'))
            OR LOWER(b.isbn) LIKE LOWER(CONCAT('%', :keyword, '%')))
          AND (:categoryId IS NULL OR c.id = :categoryId)
        """)
    Page<Book> findAdminPage(@Param("keyword") String keyword,
                             @Param("categoryId") Long categoryId,
                             Pageable pageable);

    long countByCategoryId(Long categoryId);

    interface CategoryBookCount {
        Long getCategoryId();
        long getTotal();
    }

    @Query("""
        SELECT b.category.id AS categoryId, COUNT(b) AS total FROM Book b
        WHERE b.category IS NOT NULL GROUP BY b.category.id
        """)
    List<CategoryBookCount> countGroupedByCategory();

    @EntityGraph(attributePaths = "category")
    @Query("""
        SELECT b FROM Book b LEFT JOIN b.category c
        WHERE (:keyword IS NULL OR LOWER(b.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
            OR LOWER(b.author) LIKE LOWER(CONCAT('%', :keyword, '%')))
          AND (:categoryId IS NULL OR c.id = :categoryId)
          AND (:availableOnly = false OR (b.availableCopies > 0 AND (b.status IS NULL OR b.status <> 'DISCONTINUED')))
        """)
    Page<Book> findWithFilters(@Param("keyword") String keyword,
                              @Param("categoryId") Long categoryId,
                              @Param("availableOnly") boolean availableOnly,
                              Pageable pageable);
    List<Book> findByCategoryId(Long categoryId);
    List<Book> findByAvailableCopiesGreaterThan(int copies);

    @Query("SELECT b FROM Book b WHERE b.availableCopies > 0 ORDER BY b.id DESC")
    List<Book> findAvailableBooks();

    // 6 sách mới nhất cho trang chủ
    @EntityGraph(attributePaths = "category")
    List<Book> findTop6ByOrderByIdDesc();

    // Tìm kiếm kết hợp tên + tác giả
    @Query("SELECT b FROM Book b WHERE LOWER(b.title) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(b.author) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    List<Book> searchByTitleOrAuthor(@Param("keyword") String keyword);

    // Lọc theo thể loại + tìm kiếm
    @Query("SELECT b FROM Book b WHERE b.category.id = :categoryId AND (LOWER(b.title) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(b.author) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    List<Book> searchByCategoryAndKeyword(@Param("categoryId") Long categoryId, @Param("keyword") String keyword);

    // Sắp xếp A-Z
    @Query("SELECT b FROM Book b ORDER BY b.title ASC")
    List<Book> findAllOrderByTitleAsc();

    // Sắp xếp Z-A
    @Query("SELECT b FROM Book b ORDER BY b.title DESC")
    List<Book> findAllOrderByTitleDesc();

    // Chỉ sách còn hàng
    @Query("SELECT b FROM Book b WHERE b.availableCopies > 0 ORDER BY b.id DESC")
    List<Book> findAllAvailable();

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Book b WHERE b.id=:id")
    java.util.Optional<Book> lockById(@Param("id") Long id);
    interface StockLevelCount { String getStatus(); long getTotal(); }
    @Query("""
        SELECT CASE
            WHEN b.status = 'DISCONTINUED' THEN 'DISCONTINUED'
            WHEN b.availableCopies <= 0 THEN 'OUT_OF_STOCK'
            WHEN b.availableCopies = 1 THEN 'ONE_COPY_LEFT'
            ELSE 'AVAILABLE'
        END AS status, COUNT(b) AS total
        FROM Book b
        GROUP BY CASE
            WHEN b.status = 'DISCONTINUED' THEN 'DISCONTINUED'
            WHEN b.availableCopies <= 0 THEN 'OUT_OF_STOCK'
            WHEN b.availableCopies = 1 THEN 'ONE_COPY_LEFT'
            ELSE 'AVAILABLE'
        END
        """)
    List<StockLevelCount> countByStockLevel();

}
