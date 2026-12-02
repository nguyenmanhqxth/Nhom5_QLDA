package qltv.com;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import qltv.com.entity.*;
import qltv.com.entity.BorrowRecord.BorrowStatus;
import qltv.com.repository.*;
import qltv.com.service.*;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FullErdIntegrationTests {
    @Autowired UserService users;
    @Autowired ReaderService readerService;
    @Autowired BorrowService borrows;
    @Autowired BookService bookService;
    @Autowired StatisticsService statistics;
    @Autowired UserRepository userRepository;
    @Autowired ReaderRepository readers;
    @Autowired BookRepository books;
    @Autowired BorrowRecordRepository records;
    @Autowired CategoryRepository categories;
    @Autowired EntityManager em;
    @Autowired MockMvc mvc;
    User user;
    Book one,two;
    Long admin;

    User register(String username) {
        User u=new User(); u.setUsername(username); u.setPassword("Reader123456");
        u.setFullName("Reader Test"); u.setPhone("0900000001"); u.setEmail(username+"@example.test");
        return users.registerUser(u);
    }
    Book book(String title,int count,String fee) {
        Book b=new Book(); b.setTitle(title); b.setAuthor("Test Author"); b.setTotalCopies(count); b.setAvailableCopies(count);
        b.setStatus(Book.BookStatus.AVAILABLE); b.setPrice(new BigDecimal("100000.00")); b.setBorrowFee(new BigDecimal(fee));
        return books.saveAndFlush(b);
    }
    @BeforeEach void setup() {
        user=register("testreader"); admin=userRepository.findByUsername("admin").orElseThrow().getId();
        one=book("Java",4,"10000.00"); two=book("Database",3,"15000.00");
    }
    BorrowRecord requested() { return borrows.requestBorrow(Map.of(one.getId(),2,two.getId(),1),user.getId()); }
    BorrowRecord delivered() {
        BorrowRecord r=requested(); borrows.approveBorrow(r.getId(),admin); return borrows.confirmPayment(r.getId(),admin);
    }
    @Test void createsMultipleDetailsWithoutReducingStockAndSnapshotsUnitFees() {
        BorrowRecord r=requested(); em.flush(); em.clear();
        r=borrows.findById(r.getId()).orElseThrow();
        assertEquals(2,r.getDetails().size()); assertEquals(3,r.getTotalQuantity());
        assertEquals(0,new BigDecimal("35000.00").compareTo(r.getTotalFee()));
        assertEquals(4,books.findById(one.getId()).orElseThrow().getAvailableCopies());
        assertEquals(BorrowStatus.PENDING,r.getStatus()); assertNotNull(r.getReceiptCode());
        one=books.findById(one.getId()).orElseThrow(); one.setBorrowFee(new BigDecimal("999.00")); em.flush(); em.clear();
        assertEquals(0,new BigDecimal("35000.00").compareTo(borrows.findById(r.getId()).orElseThrow().getTotalFee()));
    }
    @Test void deliveryUpdatesEveryQuantityAndConfirmationExactlyOnce() {
        BorrowRecord r=delivered(); em.flush(); em.clear(); r=borrows.findById(r.getId()).orElseThrow();
        assertEquals(BorrowStatus.BORROWED,r.getStatus()); assertEquals(admin,r.getConfirmedBy().getId()); assertNotNull(r.getConfirmedAt());
        assertEquals(LocalDate.now().plusDays(14),r.getDueDate());
        assertEquals(2,books.findById(one.getId()).orElseThrow().getAvailableCopies());
        assertEquals(2,books.findById(two.getId()).orElseThrow().getAvailableCopies());
        assertEquals(3,readers.findByUserId(user.getId()).orElseThrow().getCurrentBorrowed());
        Long id=r.getId(); assertThrows(IllegalArgumentException.class,()->borrows.confirmPayment(id,admin));
        assertEquals(2,books.findById(one.getId()).orElseThrow().getAvailableCopies());
    }
    @Test void returnRestoresAllBooksAndCalculatesFinePerLateDay() {
        BorrowRecord r=delivered(); r.setDueDate(LocalDate.now().minusDays(3)); em.flush();
        borrows.returnBook(r.getId()); em.flush();
        assertEquals(BorrowStatus.RETURNED,r.getStatus()); assertEquals(LocalDate.now(),r.getReturnDate());
        assertEquals(0,new BigDecimal("6000.00").compareTo(r.getFineAmount()));
        assertEquals(4,books.findById(one.getId()).orElseThrow().getAvailableCopies());
        assertEquals(3,books.findById(two.getId()).orElseThrow().getAvailableCopies());
        assertEquals(0,readers.findByUserId(user.getId()).orElseThrow().getCurrentBorrowed());
        assertThrows(IllegalArgumentException.class,()->borrows.returnBook(r.getId()));
    }
    @Test void onTimeReturnHasNoFineAndNoWarnings() {
        BorrowRecord r=delivered(); borrows.returnBook(r.getId());
        assertEquals(0,BigDecimal.ZERO.compareTo(r.getFineAmount())); assertFalse(r.isOverdue()); assertFalse(r.isDueSoon());
    }
    @Test void renewalAddsSevenDaysOnceForWholeReceipt() {
        BorrowRecord r=delivered(); LocalDate due=r.getDueDate(); borrows.renewBorrow(r.getId(),user.getId());
        assertEquals(due.plusDays(7),r.getDueDate()); assertEquals(1,r.getRenewCount()); assertNotNull(r.getLastRenewDate());
        assertThrows(IllegalArgumentException.class,()->borrows.renewBorrow(r.getId(),user.getId()));
    }
    @Test void renewalRejectsOtherOwner() {
        BorrowRecord r=delivered(); User other=register("otherreader");
        assertThrows(IllegalArgumentException.class,()->borrows.renewBorrow(r.getId(),other.getId()));
    }
    @Test void renewalRejectsOverdue() {
        BorrowRecord r=delivered(); r.setDueDate(LocalDate.now().minusDays(1)); em.flush();
        assertThrows(IllegalArgumentException.class,()->borrows.renewBorrow(r.getId(),user.getId()));
    }
    @Test void duplicateBookRequestIsRejectedAcrossActiveReceipts() {
        requested(); assertThrows(IllegalArgumentException.class,()->borrows.requestBorrow(Map.of(one.getId(),1),user.getId()));
    }
    @Test void invalidQuantitiesAndCardLimitAreRejected() {
        assertThrows(IllegalArgumentException.class,()->borrows.requestBorrow(Map.of(one.getId(),0),user.getId()));
        assertThrows(IllegalArgumentException.class,()->borrows.requestBorrow(Map.of(one.getId(),4,two.getId(),2),user.getId()));
        assertThrows(IllegalArgumentException.class,()->borrows.requestBorrow(Map.of(),user.getId()));
    }
    @Test void insufficientStockOnOneLineCreatesNoReceipt() {
        long before=records.count(); assertThrows(IllegalArgumentException.class,()->borrows.requestBorrow(Map.of(one.getId(),1,two.getId(),4),user.getId()));
        assertEquals(before,records.count()); assertEquals(4,one.getAvailableCopies());
    }
    @Test void pendingDoesNotReserveAndSecondDeliveryChecksCurrentStock() {
        one.setTotalCopies(1); one.setAvailableCopies(1); em.flush();
        User other=register("otherreader");
        BorrowRecord a=borrows.requestBorrow(Map.of(one.getId(),1),user.getId());
        BorrowRecord b=borrows.requestBorrow(Map.of(one.getId(),1),other.getId());
        borrows.approveBorrow(a.getId(),admin); borrows.approveBorrow(b.getId(),admin); borrows.confirmPayment(a.getId(),admin);
        assertThrows(IllegalArgumentException.class,()->borrows.confirmPayment(b.getId(),admin));
        assertEquals(0,one.getAvailableCopies()); assertEquals(BorrowStatus.CONFIRMED,b.getStatus());
    }
    @Test void rejectionNeedsReasonAndNeverChangesStock() {
        BorrowRecord r=requested(); assertThrows(IllegalArgumentException.class,()->borrows.rejectBorrow(r.getId()," "));
        borrows.rejectBorrow(r.getId(),"Cần cập nhật hồ sơ"); assertEquals(BorrowStatus.REJECTED,r.getStatus());
        assertEquals("Cần cập nhật hồ sơ",r.getRejectionReason()); assertEquals(4,one.getAvailableCopies());
        assertThrows(IllegalArgumentException.class,()->borrows.approveBorrow(r.getId(),admin));
    }
    @Test void deliveryRequiresApprovalAndAdmin() {
        BorrowRecord r=requested(); assertThrows(IllegalArgumentException.class,()->borrows.confirmPayment(r.getId(),admin));
        assertThrows(IllegalArgumentException.class,()->borrows.approveBorrow(r.getId(),user.getId()));
    }
    @Test void overdueReaderCannotBorrowAnotherBook() {
        BorrowRecord r=borrows.requestBorrow(Map.of(one.getId(),1),user.getId());
        borrows.approveBorrow(r.getId(),admin); borrows.confirmPayment(r.getId(),admin);
        r.setDueDate(LocalDate.now().minusDays(1)); em.flush();
        assertThrows(IllegalArgumentException.class,()->borrows.requestBorrow(Map.of(two.getId(),1),user.getId()));
    }
    @Test void warningsCoverThreeDayBoundaryAndExcludeReturned() {
        BorrowRecord r=delivered(); r.setDueDate(LocalDate.now().plusDays(3)); assertTrue(r.isDueSoon());
        r.setDueDate(LocalDate.now().plusDays(4)); assertFalse(r.isDueSoon());
        r.setDueDate(LocalDate.now().minusDays(1)); assertTrue(r.isOverdue()); assertEquals("OVERDUE",r.getDisplayStatus());
        r.setStatus(BorrowStatus.RETURNED); assertFalse(r.isOverdue()); assertFalse(r.isDueSoon());
    }
    @Test void accountLockExpiresExistingSessionsAndPreventsRequests() throws Exception {
        Reader card=readers.findByUserId(user.getId()).orElseThrow(); readerService.setEnabled(card.getId(),false); em.flush();
        mvc.perform(get("/user/home").with(user("testreader").roles("USER"))).andExpect(status().is3xxRedirection());
        assertThrows(IllegalArgumentException.class,()->borrows.requestBorrow(Map.of(one.getId(),1),user.getId()));
    }
    @Test void profileUpdateAndUnlockPersist() {
        Reader card=readers.findByUserId(user.getId()).orElseThrow();
        readerService.update(card.getId(),"Updated","updated@example.test","0912345678","Address","DG-TEST",LocalDate.now().plusYears(2),4);
        readerService.setEnabled(card.getId(),false); readerService.setEnabled(card.getId(),true); em.flush(); em.clear();
        card=readers.findById(card.getId()).orElseThrow(); assertEquals("DG-TEST",card.getReaderCode()); assertTrue(card.getUser().isEnabled());
        assertEquals("Updated",card.getUser().getFullName());
    }
    @Test void registrationCreatesCardAndRejectsInvalidEmailAndDuplicates() {
        assertTrue(readers.findByUserId(user.getId()).isPresent()); assertNotEquals("Reader123456",user.getPassword());
        assertThrows(IllegalArgumentException.class,()->register("testreader"));
        User invalid=new User(); invalid.setUsername("validname"); invalid.setFullName("Test"); invalid.setPhone("09"); invalid.setPassword("123456"); invalid.setEmail("bad-email");
        assertThrows(IllegalArgumentException.class,()->users.registerUser(invalid));
    }
    @Test void inventoryEditPreservesCheckedOutQuantitiesAndProtectsHistory() {
        delivered(); Book edited=new Book(); edited.setId(one.getId()); edited.setTitle("Java edited"); edited.setTotalCopies(5);
        edited.setPrice(new BigDecimal("120000.00")); edited.setBorrowFee(new BigDecimal("20000.00"));
        bookService.save(edited,null); assertEquals(3,one.getAvailableCopies());
        edited.setTotalCopies(1); assertThrows(IllegalArgumentException.class,()->bookService.save(edited,null));
        assertThrows(IllegalArgumentException.class,()->bookService.delete(one.getId()));
    }
    @Test void statisticsCountQuantitiesAndInclusiveDateRange() {
        BorrowRecord r=delivered(); em.flush();
        var summary=statistics.summarize(LocalDate.now(),LocalDate.now());
        assertEquals(1,summary.get("totalBorrows")); assertEquals(0,new BigDecimal("35000.00").compareTo((BigDecimal)summary.get("fees")));
        List<?> top=(List<?>)summary.get("topBooks"); assertEquals(2,top.size());
        assertEquals(0,statistics.summarize(LocalDate.now().plusDays(1),null).get("totalBorrows"));
        assertThrows(IllegalArgumentException.class,()->statistics.summarize(LocalDate.now(),LocalDate.now().minusDays(1)));
    }
    @Test void everyScreenRendersWithPopulatedMultiBookReceipts() throws Exception {
        BorrowRecord r=delivered(); em.flush();
        for (String path:new String[]{"/books/list","/books/detail/"+one.getId(),"/auth/login","/auth/register"})
            mvc.perform(get(path)).andExpect(status().isOk());
        for (String path:new String[]{"/admin/dashboard","/admin/books","/admin/books/new","/admin/books/edit/"+one.getId(),
            "/admin/categories","/admin/readers","/admin/borrows","/admin/borrows/receipt/"+r.getId(),"/admin/statistics"})
            mvc.perform(get(path).with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
        for (String path:new String[]{"/user/home","/user/profile","/user/my-borrows","/user/borrow/new","/user/receipt/"+r.getId()})
            mvc.perform(get(path).with(user("testreader").roles("USER"))).andExpect(status().isOk());
    }
    @Test void readersCannotAccessAdministrationOrOthersReceipts() throws Exception {
        BorrowRecord r=requested(); register("otherreader");
        mvc.perform(get("/admin/statistics").with(user("testreader").roles("USER"))).andExpect(status().isForbidden());
        mvc.perform(get("/user/receipt/"+r.getId()).with(user("otherreader").roles("USER"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/readers")).andExpect(status().is3xxRedirection());
        mvc.perform(post("/user/borrow/"+one.getId()).with(user("testreader").roles("USER"))).andExpect(status().isForbidden());
    }
    @Test void formsSupportCategoryCrudAndMultiBookRequest() throws Exception {
        mvc.perform(post("/admin/categories/save").with(user("admin").roles("ADMIN")).with(csrf()).param("name","TestCategory")).andExpect(status().is3xxRedirection());
        Category c=categories.findByName("TestCategory").orElseThrow();
        mvc.perform(post("/admin/categories/save").with(user("admin").roles("ADMIN")).with(csrf()).param("id",c.getId().toString()).param("name","Renamed")).andExpect(status().is3xxRedirection());
        assertEquals("Renamed",c.getName());
        mvc.perform(post("/admin/categories/delete/"+c.getId()).with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().is3xxRedirection());
        assertFalse(categories.existsById(c.getId()));
        mvc.perform(post("/user/borrow").with(user("testreader").roles("USER")).with(csrf())
            .param("bookId",one.getId().toString(),two.getId().toString()).param("quantity","2","1"))
            .andExpect(redirectedUrl("/user/my-borrows")).andExpect(flash().attributeExists("success"));
        assertEquals(2,borrows.findByReader(readers.findByUserId(user.getId()).orElseThrow().getId()).get(0).getDetails().size());
    }
    @Test void loginLogoutAndRegistrationConfirmationWork() throws Exception {
        mvc.perform(post("/auth/register").with(csrf()).param("password","123456").param("confirmPassword","different")).andExpect(flash().attributeExists("error"));
        mvc.perform(post("/auth/login").with(csrf()).param("username","testreader").param("password","Reader123456")).andExpect(redirectedUrl("/auth/redirect"));
        mvc.perform(post("/auth/login").with(csrf()).param("username","testreader").param("password","wrong")).andExpect(redirectedUrl("/auth/login?error=true"));
        mvc.perform(post("/auth/logout").with(user("testreader").roles("USER")).with(csrf())).andExpect(redirectedUrl("/auth/login?logout=true"));
    }
}
