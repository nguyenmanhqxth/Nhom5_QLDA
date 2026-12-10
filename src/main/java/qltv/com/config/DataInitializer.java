package qltv.com.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import qltv.com.entity.User;
import qltv.com.repository.UserRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Configuration
public class DataInitializer {
    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    @Bean
    public static BeanFactoryPostProcessor entityManagerFactoryDependsOnMigrator() {
        return beanFactory -> {
            if (beanFactory.containsBeanDefinition("entityManagerFactory")) {
                BeanDefinition bd = beanFactory.getBeanDefinition("entityManagerFactory");
                Set<String> deps = new LinkedHashSet<>();
                if (bd.getDependsOn() != null) {
                    deps.addAll(Arrays.asList(bd.getDependsOn()));
                }
                deps.add("schemaMigrator");
                bd.setDependsOn(deps.toArray(String[]::new));
            }
        };
    }

    @Bean("schemaMigrator")
    public Object schemaMigrator(DataSource dataSource, JdbcTemplate jdbc) {
        migrateLegacySchemaIfPresent(dataSource, jdbc);
        return new Object();
    }

    @Bean
    public CommandLineRunner initData(UserRepository userRepository,
                                      PasswordEncoder passwordEncoder) {
        return args -> {
            if (!userRepository.existsByUsername("admin")) {
                User admin = new User();
                admin.setUsername("admin");
                admin.setPassword(passwordEncoder.encode("admin123"));
                admin.setRole(User.Role.ADMIN);
                admin.setEmail("admin@gmail.com");
                admin.setEnabled(true);
                admin.setFullName("Administrator");
                userRepository.save(admin);
                log.info("Default admin account initialized.");
            }
        };
    }

    private void migrateLegacySchemaIfPresent(DataSource dataSource, JdbcTemplate jdbc) {
        try (Connection conn = dataSource.getConnection()) {
            DatabaseMetaData meta = conn.getMetaData();
            String product = meta.getDatabaseProductName() == null
                ? ""
                : meta.getDatabaseProductName().toLowerCase(Locale.ROOT);
            if (!product.contains("mysql")) {
                return;
            }
            String catalog = conn.getCatalog();

            if (hasTable(meta, catalog, "borrow_records")) {
                // 1. Normalize legacy OVERDUE status into BORROWED (5 standard US statuses)
                jdbc.execute("ALTER TABLE `borrow_records` MODIFY COLUMN `status` VARCHAR(32)");
                jdbc.execute("UPDATE `borrow_records` SET `status` = 'BORROWED' WHERE `status` = 'OVERDUE'");
                // Normalize any legacy self-cancelled records note if needed, keep status REJECTED
                jdbc.execute("""
                    ALTER TABLE `borrow_records`
                    MODIFY COLUMN `status` ENUM('BORROWED','CONFIRMED','PENDING','REJECTED','RETURNED')
                    """);

                // 2. Collapse legacy borrow_details back to single-book borrow_records.book_id
                if (hasTable(meta, catalog, "borrow_details")) {
                    log.info("Detected legacy borrow_details table; migrating to single-book borrow_records.book_id...");
                    if (!hasColumn(meta, catalog, "borrow_records", "book_id")) {
                        jdbc.execute("ALTER TABLE `borrow_records` ADD COLUMN `book_id` BIGINT NULL");
                    }
                    jdbc.execute("""
                        UPDATE `borrow_records` br
                        JOIN (
                            SELECT bd1.borrow_record_id, bd1.book_id, bd1.borrow_fee
                            FROM `borrow_details` bd1
                            JOIN (
                                SELECT borrow_record_id, MIN(id) AS min_id
                                FROM `borrow_details`
                                GROUP BY borrow_record_id
                            ) first_line ON first_line.min_id = bd1.id
                        ) picked ON picked.borrow_record_id = br.id
                        SET br.book_id = picked.book_id,
                            br.borrow_fee = COALESCE(picked.borrow_fee, br.borrow_fee, 0)
                        WHERE br.book_id IS NULL
                        """);
                    jdbc.execute("DELETE FROM `borrow_records` WHERE `book_id` IS NULL");
                    jdbc.execute("DROP TABLE IF EXISTS `borrow_details`");
                    jdbc.execute("ALTER TABLE `borrow_records` MODIFY COLUMN `book_id` BIGINT NOT NULL");

                    if (hasTable(meta, catalog, "books")) {
                        jdbc.execute("""
                            UPDATE `books` b
                            LEFT JOIN (
                                SELECT `book_id`, COUNT(*) AS borrowed_cnt
                                FROM `borrow_records`
                                WHERE `status` = 'BORROWED'
                                GROUP BY `book_id`
                            ) active ON active.book_id = b.id
                            SET b.available_copies = GREATEST(0, b.total_copies - COALESCE(active.borrowed_cnt, 0)),
                                b.status = CASE
                                    WHEN b.status = 'DISCONTINUED' THEN 'DISCONTINUED'
                                    WHEN GREATEST(0, b.total_copies - COALESCE(active.borrowed_cnt, 0)) > 0 THEN 'AVAILABLE'
                                    ELSE 'OUT_OF_STOCK'
                                END
                            """);
                    }
                    log.info("Completed migration from borrow_details to single-book borrow_records.");
                }

                // 3. Drop obsolete borrow_records.last_renew_date
                if (hasColumn(meta, catalog, "borrow_records", "last_renew_date")) {
                    jdbc.execute("ALTER TABLE `borrow_records` DROP COLUMN `last_renew_date`");
                }
            }

            // 4. Drop obsolete readers columns (current_borrowed, member_expiry)
            if (hasTable(meta, catalog, "readers")) {
                if (hasColumn(meta, catalog, "readers", "current_borrowed")) {
                    jdbc.execute("ALTER TABLE `readers` DROP COLUMN `current_borrowed`");
                }
                if (hasColumn(meta, catalog, "readers", "member_expiry")) {
                    jdbc.execute("ALTER TABLE `readers` DROP COLUMN `member_expiry`");
                }
            }

            // 5. Clean up legacy STAFF accounts and obsolete reviews table if present
            if (hasTable(meta, catalog, "reviews")) {
                jdbc.execute("DROP TABLE IF EXISTS `reviews`");
            }
            if (hasTable(meta, catalog, "users")) {
                Integer legacyStaffCount = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM `users` WHERE `role` NOT IN ('ADMIN', 'USER')", Integer.class);
                if (legacyStaffCount != null && legacyStaffCount > 0) {
                    if (hasTable(meta, catalog, "borrow_records")) {
                        jdbc.execute("""
                            UPDATE `borrow_records` SET `staff_id` = NULL
                            WHERE `staff_id` IN (SELECT `id` FROM (SELECT `id` FROM `users` WHERE `role` NOT IN ('ADMIN', 'USER')) t)
                            """);
                    }
                    jdbc.execute("DELETE FROM `users` WHERE `role` NOT IN ('ADMIN', 'USER')");
                }
                jdbc.execute("ALTER TABLE `users` MODIFY COLUMN `role` ENUM('ADMIN','USER') DEFAULT 'USER'");
            }
        } catch (Exception ex) {
            log.warn("Non-fatal schema compatibility check skipped: {}", ex.getMessage());
        }
    }

    private boolean hasTable(DatabaseMetaData meta, String catalog, String table) throws Exception {
        try (ResultSet rs = meta.getTables(catalog, null, table, new String[]{"TABLE"})) {
            return rs.next();
        }
    }

    private boolean hasColumn(DatabaseMetaData meta, String catalog, String table, String column) throws Exception {
        try (ResultSet rs = meta.getColumns(catalog, null, table, column)) {
            return rs.next();
        }
    }

    @SuppressWarnings("unused")
    private List<String> findForeignKeysForColumn(DatabaseMetaData meta, String catalog, String table, String column) throws Exception {
        List<String> names = new ArrayList<>();
        try (ResultSet rs = meta.getImportedKeys(catalog, null, table)) {
            while (rs.next()) {
                if (column.equalsIgnoreCase(rs.getString("FKCOLUMN_NAME"))) {
                    String fkName = rs.getString("FK_NAME");
                    if (fkName != null && !fkName.isBlank()) {
                        names.add(fkName);
                    }
                }
            }
        }
        return names;
    }
}
