package qltv.com;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.security.test.context.support.WithSecurityContextTestExecutionListener;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.jdbc.SqlScriptsTestExecutionListener;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.test.context.support.DirtiesContextBeforeModesTestExecutionListener;
import org.springframework.test.context.support.DirtiesContextTestExecutionListener;
import org.springframework.test.context.transaction.TransactionalTestExecutionListener;
import org.springframework.test.context.web.ServletTestExecutionListener;
import org.springframework.test.web.servlet.MockMvc;
import qltv.com.entity.Book;
import qltv.com.entity.BorrowRecord;
import qltv.com.entity.BorrowRecord.BorrowStatus;
import qltv.com.entity.Category;
import qltv.com.entity.Reader;
import qltv.com.entity.User;
import qltv.com.form.RegistrationForm;
import qltv.com.repository.BookRepository;
import qltv.com.repository.BorrowRecordRepository;
import qltv.com.repository.CategoryRepository;
import qltv.com.repository.ReaderRepository;
import qltv.com.repository.UserRepository;
import qltv.com.service.BookService;
import qltv.com.service.BorrowService;
import qltv.com.service.ReaderService;
import qltv.com.service.StatisticsService;
import qltv.com.service.UserService;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestExecutionListeners(
    listeners = {
        ServletTestExecutionListener.class,
        DirtiesContextBeforeModesTestExecutionListener.class,
        DependencyInjectionTestExecutionListener.class,
        DirtiesContextTestExecutionListener.class,
        TransactionalTestExecutionListener.class,
        SqlScriptsTestExecutionListener.class,
        WithSecurityContextTestExecutionListener.class
    },
    mergeMode = TestExecutionListeners.MergeMode.REPLACE_DEFAULTS
)
@Timeout(30)
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:qltv_us14_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
    "spring.thymeleaf.cache=false"
})
class Us14AcceptanceTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserService userService;
    @Autowired private ReaderService readerService;
    @Autowired private BookService bookService;
    @Autowired private BorrowService borrowService;
    @Autowired private StatisticsService statisticsService;
    @Autowired private UserRepository userRepository;
    @Autowired private ReaderRepository readerRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private BookRepository bookRepository;
    @Autowired private BorrowRecordRepository borrowRecordRepository;
    @Autowired private Clock clock;

    private User admin;
    private User readerUser;
    private Reader reader;
    private Category techCategory;

    @BeforeEach
    void setUp() {
        borrowRecordRepository.deleteAll();
        bookRepository.deleteAll();
        categoryRepository.deleteAll();
        readerRepository.deleteAll();
        userRepository.findAll().stream()
            .filter(u -> !"admin".equals(u.getUsername()))
            .forEach(userRepository::delete);

        admin = userRepository.findByUsername("admin").orElseGet(() -> {
            User u = new User();
            u.setUsername("admin");
            u.setEmail("admin@gmail.com");
            u.setPassword("admin123");
            u.setFullName("Admin Library");
            u.setRole(User.Role.ADMIN);
            u.setEnabled(true);
            return userService.saveUser(u);
        });

        RegistrationForm form = new RegistrationForm();
        form.setFullName("Nguyen Van Doc Gia");
        form.setUsername("docgia01");
        form.setEmail("docgia01@gmail.com");
        form.setPhone("0912345678");
        form.setAddress("Ha Noi");
        form.setPassword("123456");
        form.setConfirmPassword("123456");
        readerUser = userService.registerUser(form);
        reader = readerRepository.findByUserId(readerUser.getId()).orElseThrow();

        Category cat = new Category();
        cat.setName("Cong nghe thong tin");
        cat.setDescription("Sach CNTT");
        techCategory = categoryRepository.save(cat);
    }

    private Book createBook(String title, int copies, String fee) {
        Book b = new Book();
        b.setTitle(title);
        b.setAuthor("Robert Martin");
        b.setTotalCopies(copies);
        b.setAvailableCopies(copies);
        b.setBorrowFee(new BigDecimal(fee));
        b.setPrice(120000);
        return bookService.save(b, techCategory.getId());
    }

    @Test
    void us01_us02_us08_us09_registration_catalog_bookCrud_and_readerManagement() {
        // US-01: Default reader card maxBorrowAllowed = 5, duplicate username/email rejected
        assertThat(reader.getMaxBorrowAllowed()).isEqualTo(5);
        RegistrationForm dup = new RegistrationForm();
        dup.setFullName("Dup User");
        dup.setUsername("DOCGIA01");
        dup.setEmail("other@gmail.com");
        dup.setPhone("0988888888");
        dup.setPassword("123456");
        dup.setConfirmPassword("123456");
        assertThatThrownBy(() -> userService.registerUser(dup))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("tồn tại");

        // US-02 & US-08: Create books, filter by keyword/category/availableOnly
        Book b1 = createBook("Clean Code", 1, "18000.00");
        Book b2 = createBook("Out Of Stock Book", 0, "15000.00");
        assertThat(b2.getStatus()).isEqualTo(Book.BookStatus.OUT_OF_STOCK);

        Page<Book> searchResult = bookService.findWithFilters("clean", techCategory.getId(), "newest", true, 0);
        assertThat(searchResult.getContent()).extracting(Book::getId).containsExactly(b1.getId());

        // US-08: When 1 copy is borrowed, cannot reduce totalCopies below 1 or delete book
        BorrowRecord slip = borrowService.requestBorrow(b1.getId(), readerUser.getId());
        borrowService.approveBorrow(slip.getId(), admin.getId());
        borrowService.confirmPayment(slip.getId(), admin.getId());

        Book invalidReduce = bookRepository.findById(b1.getId()).orElseThrow();
        invalidReduce.setTotalCopies(0);
        assertThatThrownBy(() -> bookService.save(invalidReduce, techCategory.getId()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("đang lưu hành");
        assertThatThrownBy(() -> bookService.delete(b1.getId()))
            .isInstanceOf(RuntimeException.class);

        // US-09: Update reader card & lock/unlock account
        Reader updated = readerService.update(
            reader.getId(), "Nguyen Van A", "docgia01@gmail.com", "0912345678", "TP HCM",
            "DG00099", LocalDate.of(2026, 1, 15), 5);
        assertThat(updated.getReaderCode()).isEqualTo("DG00099");

        boolean enabledAfterLock = readerService.toggleAccountStatus(reader.getId());
        assertThat(enabledAfterLock).isFalse();
        boolean enabledAfterUnlock = readerService.toggleAccountStatus(reader.getId());
        assertThat(enabledAfterUnlock).isTrue();
    }

    @Test
    void us03_us04_us05_us10_us11_us12_borrowFlow_perBookFee_5BookLimit_overdue_and_return() {
        LocalDate today = LocalDate.now(clock);
        Book b1 = createBook("Clean Code", 2, "20000.00");
        Book b2 = createBook("Refactoring", 2, "25000.00");
        Book b3 = createBook("Design Patterns", 1, "30000.00");
        Book b4 = createBook("Domain Driven Design", 1, "18000.00");
        Book b5 = createBook("Effective Java", 1, "22000.00");
        Book b6 = createBook("Spring in Action", 1, "24000.00");

        // US-03: Request borrow creates PENDING, snapshots book fee, does NOT deduct stock yet
        BorrowRecord r1 = borrowService.requestBorrow(b1.getId(), readerUser.getId());
        assertThat(r1.getStatus()).isEqualTo(BorrowStatus.PENDING);
        assertThat(r1.getBorrowFee()).isEqualByComparingTo("20000.00");
        assertThat(bookRepository.findById(b1.getId()).orElseThrow().getAvailableCopies()).isEqualTo(2);

        // US-03: Block duplicate active request for same book
        assertThatThrownBy(() -> borrowService.requestBorrow(b1.getId(), readerUser.getId()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("đang hiệu lực");

        // Enforce 5-book limit across open slips
        borrowService.requestBorrow(b2.getId(), readerUser.getId());
        borrowService.requestBorrow(b3.getId(), readerUser.getId());
        borrowService.requestBorrow(b4.getId(), readerUser.getId());
        BorrowRecord r5 = borrowService.requestBorrow(b5.getId(), readerUser.getId());
        assertThatThrownBy(() -> borrowService.requestBorrow(b6.getId(), readerUser.getId()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Vượt quá giới hạn mượn");

        // US-10: Reject r5 with mandatory reason frees up 1 slot from the 5-book limit
        assertThatThrownBy(() -> borrowService.rejectBorrow(r5.getId(), admin.getId(), "   "))
            .isInstanceOf(IllegalArgumentException.class);
        borrowService.rejectBorrow(r5.getId(), admin.getId(), "Sách đang bảo trì bìa");
        assertThat(borrowRecordRepository.findById(r5.getId()).orElseThrow().getStatus())
            .isEqualTo(BorrowStatus.REJECTED);
        BorrowRecord r6 = borrowService.requestBorrow(b6.getId(), readerUser.getId());
        assertThat(r6.getBorrowFee()).isEqualByComparingTo("24000.00");

        // US-10 & US-11: Approve r1 -> CONFIRMED (still 2 copies), Confirm payment -> BORROWED (deducts 1 unit -> 1 copy)
        borrowService.approveBorrow(r1.getId(), admin.getId());
        assertThat(bookRepository.findById(b1.getId()).orElseThrow().getAvailableCopies()).isEqualTo(2);

        BorrowRecord delivered = borrowService.confirmPayment(r1.getId(), admin.getId());
        assertThat(delivered.getStatus()).isEqualTo(BorrowStatus.BORROWED);
        assertThat(delivered.getBorrowDate()).isEqualTo(today);
        assertThat(delivered.getDueDate()).isEqualTo(today.plusDays(14));
        assertThat(delivered.getStaff().getId()).isEqualTo(admin.getId());
        assertThat(bookRepository.findById(b1.getId()).orElseThrow().getAvailableCopies()).isEqualTo(1);

        // US-04: Renew once (+7 days), block 2nd renew
        BorrowRecord renewed = borrowService.renewBorrow(r1.getId(), readerUser.getId());
        assertThat(renewed.getDueDate()).isEqualTo(today.plusDays(21));
        assertThat(renewed.getRenewCount()).isEqualTo(1);
        assertThatThrownBy(() -> borrowService.renewBorrow(r1.getId(), readerUser.getId()))
            .isInstanceOf(IllegalArgumentException.class);

        // US-05 & US-12: Simulate r1 becoming 4 days overdue while status remains BORROWED in DB
        BorrowRecord toExpire = borrowRecordRepository.findById(r1.getId()).orElseThrow();
        toExpire.setBorrowDate(today.minusDays(25));
        toExpire.setDueDate(today.minusDays(4));
        borrowRecordRepository.saveAndFlush(toExpire);

        // Reader with an overdue BORROWED slip cannot request another book
        Book b7 = createBook("Extra Book", 2, "15000.00");
        reader.setMaxBorrowAllowed(10);
        readerRepository.save(reader);
        assertThatThrownBy(() -> borrowService.requestBorrow(b7.getId(), readerUser.getId()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("quá hạn");

        List<BorrowRecord> alerts = borrowService.findDueAlerts(reader.getId());
        assertThat(alerts).extracting(BorrowRecord::getId).contains(r1.getId());
        assertThat(toExpire.isOverdue(today)).isTrue();
        assertThat(toExpire.getOverdueDays(today)).isEqualTo(4);

        // US-12: Return overdue BORROWED slip -> RETURNED, +1 copy back to stock, fine = 4 * 2000 = 8000
        BorrowRecord returned = borrowService.returnBook(r1.getId(), admin.getId());
        assertThat(returned.getStatus()).isEqualTo(BorrowStatus.RETURNED);
        assertThat(returned.getFineAmount()).isEqualByComparingTo("8000.00");
        assertThat(returned.getReturnDate()).isEqualTo(today);
        assertThat(bookRepository.findById(b1.getId()).orElseThrow().getAvailableCopies()).isEqualTo(2);

        // Returned slip disappears from US-05 due alerts and cannot be returned twice
        assertThat(borrowService.findDueAlerts(reader.getId())).isEmpty();
        assertThatThrownBy(() -> borrowService.returnBook(r1.getId(), admin.getId()))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void us13_and_us14_statistics_filterByActualBorrowAndReturnDates() {
        Book book = createBook("Clean Architecture", 3, "15000.00");

        BorrowRecord rec = new BorrowRecord(
            book, reader,
            LocalDate.of(2026, 11, 10),
            LocalDate.of(2026, 11, 24),
            BorrowStatus.RETURNED
        );
        rec.setCreatedAt(LocalDate.of(2026, 11, 9).atTime(10, 0));
        rec.setBorrowFee(new BigDecimal("15000.00"));
        rec.setReturnDate(LocalDate.of(2026, 12, 2));
        rec.setFineAmount(new BigDecimal("16000.00"));
        rec.setReceiptCode("PM000999");
        borrowRecordRepository.saveAndFlush(rec);

        Map<String, Object> nov = statisticsService.summarize(
            LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));
        assertThat(nov.get("totalDeliveredBorrows")).isEqualTo(1L);
        assertThat(nov.get("totalReturnedBorrows")).isEqualTo(0L);
        assertThat((BigDecimal) nov.get("totalBorrowFeeRevenue")).isEqualByComparingTo("15000.00");
        assertThat((BigDecimal) nov.get("totalFineRevenue")).isEqualByComparingTo("0.00");
        @SuppressWarnings("unchecked")
        Map<String, Long> topNov = (Map<String, Long>) nov.get("topBooks");
        assertThat(topNov).containsEntry("Clean Architecture", 1L);

        Map<String, Object> dec = statisticsService.summarize(
            LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
        assertThat(dec.get("totalDeliveredBorrows")).isEqualTo(0L);
        assertThat(dec.get("totalReturnedBorrows")).isEqualTo(1L);
        assertThat((BigDecimal) dec.get("totalBorrowFeeRevenue")).isEqualByComparingTo("0.00");
        assertThat((BigDecimal) dec.get("totalFineRevenue")).isEqualByComparingTo("16000.00");
    }

    @Test
    void us06_us07_securityRedirects_views_and_removedSurplusEndpoints() throws Exception {
        Book book = createBook("Algorithms", 3, "18000.00");
        BorrowRecord slip = borrowService.requestBorrow(book.getId(), readerUser.getId());

        // US-06: Role redirects
        mockMvc.perform(get("/auth/redirect").with(user("admin").roles("ADMIN")))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/admin/books"));
        mockMvc.perform(get("/auth/redirect").with(user("docgia01").roles("USER")))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/user/home"));

        // US-06: USER cannot access /admin/**
        mockMvc.perform(get("/admin/books").with(user("docgia01").roles("USER")))
            .andExpect(status().isForbidden());

        // Reader pages render cleanly
        mockMvc.perform(get("/user/home").with(user("docgia01").roles("USER")))
            .andExpect(status().isOk());
        mockMvc.perform(get("/books/list").with(user("docgia01").roles("USER")))
            .andExpect(status().isOk());
        mockMvc.perform(get("/books/detail/" + book.getId()).with(user("docgia01").roles("USER")))
            .andExpect(status().isOk());
        mockMvc.perform(get("/user/my-borrows").with(user("docgia01").roles("USER")))
            .andExpect(status().isOk());
        mockMvc.perform(get("/user/profile").with(user("docgia01").roles("USER")))
            .andExpect(status().isOk());

        // Admin pages render cleanly
        mockMvc.perform(get("/admin/dashboard").with(user("admin").roles("ADMIN")))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/admin/books"));
        mockMvc.perform(get("/admin/books").with(user("admin").roles("ADMIN")))
            .andExpect(status().isOk());
        mockMvc.perform(get("/admin/categories").with(user("admin").roles("ADMIN")))
            .andExpect(status().isOk());
        mockMvc.perform(get("/admin/borrows").with(user("admin").roles("ADMIN")))
            .andExpect(status().isOk());
        mockMvc.perform(get("/admin/readers").with(user("admin").roles("ADMIN")))
            .andExpect(status().isOk());
        mockMvc.perform(get("/admin/readers/edit/" + reader.getId()).with(user("admin").roles("ADMIN")))
            .andExpect(status().isOk());
        mockMvc.perform(get("/admin/statistics").with(user("admin").roles("ADMIN")))
            .andExpect(status().isOk());

        // US-07: Logout invalidates session and redirects to /auth/login?logout=true
        mockMvc.perform(post("/auth/logout").with(csrf()).with(user("docgia01").roles("USER")))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/auth/login?logout=true"));

        // Removed surplus endpoints return 404
        mockMvc.perform(get("/user/borrow-cart").with(user("docgia01").roles("USER")))
            .andExpect(status().isNotFound());
        mockMvc.perform(post("/user/cancel/" + slip.getId()).with(csrf()).with(user("docgia01").roles("USER")))
            .andExpect(status().isNotFound());
        mockMvc.perform(get("/user/receipt/" + slip.getId()).with(user("docgia01").roles("USER")))
            .andExpect(status().isNotFound());
        mockMvc.perform(get("/admin/borrows/receipt/" + slip.getId()).with(user("admin").roles("ADMIN")))
            .andExpect(status().isNotFound());
        mockMvc.perform(post("/admin/readers/extend/" + reader.getId()).with(csrf()).with(user("admin").roles("ADMIN")))
            .andExpect(status().isNotFound());
        mockMvc.perform(post("/admin/readers/delete/" + reader.getId()).with(csrf()).with(user("admin").roles("ADMIN")))
            .andExpect(status().isNotFound());
    }
}
