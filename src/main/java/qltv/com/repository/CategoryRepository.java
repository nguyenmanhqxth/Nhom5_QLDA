package qltv.com.repository;

import qltv.com.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    interface CategoryBookCount {
        String getName();
        long getTotal();
    }

    boolean existsByName(String name);
    boolean existsByNameIgnoreCase(String name);
    Optional<Category> findByNameIgnoreCase(String name);

    @Query("""
        SELECT c.name AS name, COUNT(b) AS total
        FROM Category c LEFT JOIN c.books b
        GROUP BY c.id, c.name
        ORDER BY c.name
        """)
    List<CategoryBookCount> countBooksByCategory();
}
