package qltv.com.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;

import qltv.com.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    Optional<User> findByEmail(String email);
    boolean existsByUsername(String username);
    boolean existsByEmail(String email);
    long countByRole(User.Role role);
    long countByRoleAndEnabled(User.Role role, boolean enabled);
    List<User> findByRole(User.Role role);
    Page<User> findByRole(User.Role role, Pageable pageable);

    @Query("""
        SELECT u FROM User u
        WHERE u.role = :role
          AND (:enabled IS NULL OR u.enabled = :enabled)
          AND (:keyword IS NULL
               OR LOWER(COALESCE(u.fullName, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(COALESCE(u.phone, '')) LIKE LOWER(CONCAT('%', :keyword, '%')))
        """)
    Page<User> findByRoleWithFilters(@Param("role") User.Role role,
                                     @Param("keyword") String keyword,
                                     @Param("enabled") Boolean enabled,
                                     Pageable pageable);

    Optional<User> findByUsernameIgnoreCase(String username);
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByUsernameIgnoreCase(String username);
    boolean existsByEmailIgnoreCase(String email);
    interface AccountState { boolean getEnabled(); User.Role getRole(); }
    @Query("SELECT u.enabled AS enabled,u.role AS role FROM User u WHERE u.username=:username")
    Optional<AccountState> findAccountState(@Param("username") String username);

}
