package qltv.com;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import qltv.com.entity.*;
import qltv.com.repository.*;
import qltv.com.service.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

/** Real transactions in two threads; no enclosing test transaction. */
@SpringBootTest
class ConcurrentBorrowTests {
    @Autowired UserService users;
    @Autowired UserRepository userRepository;
    @Autowired BookRepository books;
    @Autowired BorrowService borrows;
    @Autowired JdbcTemplate jdbc;
    private final List<Long> userIds=new ArrayList<>();
    private final List<Long> bookIds=new ArrayList<>();
    Long admin;

    User user() {
        String name="parallel"+UUID.randomUUID().toString().replace("-","");
        User u=new User(); u.setUsername(name); u.setPassword("Reader123456"); u.setFullName("Parallel Reader");
        u.setEmail(name+"@example.test"); u.setPhone("0900000001");
        u=users.registerUser(u); userIds.add(u.getId()); return u;
    }
    Book book(int count) {
        Book b=new Book(); b.setTitle("Parallel Book"); b.setTotalCopies(count); b.setAvailableCopies(count);
        b.setBorrowFee(new BigDecimal("10000.00")); b.setStatus(Book.BookStatus.AVAILABLE);
        b=books.saveAndFlush(b); bookIds.add(b.getId()); return b;
    }
    @BeforeEach void admin() { admin=userRepository.findByUsername("admin").orElseThrow().getId(); }
    @AfterEach void cleanup() {
        for (Long uid:userIds) {
            jdbc.update("delete from borrow_details where borrow_record_id in (select id from borrow_records where reader_id in (select id from readers where user_id=?))",uid);
            jdbc.update("delete from borrow_records where reader_id in (select id from readers where user_id=?)",uid);
            jdbc.update("delete from readers where user_id=?",uid); jdbc.update("delete from users where id=?",uid);
        }
        for (Long id:bookIds) jdbc.update("delete from books where id=?",id);
    }
    List<Boolean> race(Runnable first,Runnable second) throws Exception {
        ExecutorService pool=Executors.newFixedThreadPool(2);
        CountDownLatch ready=new CountDownLatch(2),start=new CountDownLatch(1);
        try {
            List<Future<Boolean>> futures=new ArrayList<>();
            for (Runnable action:List.of(first,second)) futures.add(pool.submit(() -> {
                ready.countDown(); if (!start.await(10,TimeUnit.SECONDS)) throw new IllegalStateException("Start timeout");
                try { action.run(); return true; } catch (IllegalArgumentException expected) { return false; }
            }));
            assertTrue(ready.await(10,TimeUnit.SECONDS)); start.countDown();
            return List.of(futures.get(0).get(30,TimeUnit.SECONDS),futures.get(1).get(30,TimeUnit.SECONDS));
        } finally { start.countDown(); pool.shutdownNow(); }
    }
    @Test void simultaneousRequestsForSameReaderAndBookCreateOneReceipt() throws Exception {
        User u=user(); Book b=book(2);
        List<Boolean> outcomes=race(() -> borrows.requestBorrow(Map.of(b.getId(),1),u.getId()),()->borrows.requestBorrow(Map.of(b.getId(),1),u.getId()));
        assertEquals(1,outcomes.stream().filter(Boolean::booleanValue).count());
        assertEquals(1,jdbc.queryForObject("select count(*) from borrow_records where reader_id=(select id from readers where user_id=?)",Integer.class,u.getId()));
        assertEquals(2,books.findById(b.getId()).orElseThrow().getAvailableCopies());
    }
    @Test void simultaneousDeliveryOfSameReceiptDeductsOnlyOnce() throws Exception {
        User u=user(); Book b=book(3);
        BorrowRecord r=borrows.requestBorrow(Map.of(b.getId(),2),u.getId()); borrows.approveBorrow(r.getId(),admin);
        List<Boolean> outcomes=race(()->borrows.confirmPayment(r.getId(),admin),()->borrows.confirmPayment(r.getId(),admin));
        assertEquals(1,outcomes.stream().filter(Boolean::booleanValue).count());
        assertEquals(1,books.findById(b.getId()).orElseThrow().getAvailableCopies());
        assertEquals(2,jdbc.queryForObject("select current_borrowed from readers where user_id=?",Integer.class,u.getId()));
    }
    @Test void twoReadersCompetingForLastCopyCannotOversell() throws Exception {
        User a=user(),b=user(); Book book=book(1);
        BorrowRecord one=borrows.requestBorrow(Map.of(book.getId(),1),a.getId());
        BorrowRecord two=borrows.requestBorrow(Map.of(book.getId(),1),b.getId());
        borrows.approveBorrow(one.getId(),admin); borrows.approveBorrow(two.getId(),admin);
        List<Boolean> outcomes=race(()->borrows.confirmPayment(one.getId(),admin),()->borrows.confirmPayment(two.getId(),admin));
        assertEquals(1,outcomes.stream().filter(Boolean::booleanValue).count());
        assertEquals(0,books.findById(book.getId()).orElseThrow().getAvailableCopies());
    }
    @Test void simultaneousReturnsRestoreAllQuantitiesOnce() throws Exception {
        User u=user(); Book b=book(3);
        BorrowRecord r=borrows.requestBorrow(Map.of(b.getId(),2),u.getId()); borrows.approveBorrow(r.getId(),admin); borrows.confirmPayment(r.getId(),admin);
        List<Boolean> outcomes=race(()->borrows.returnBook(r.getId()),()->borrows.returnBook(r.getId()));
        assertEquals(1,outcomes.stream().filter(Boolean::booleanValue).count());
        assertEquals(3,books.findById(b.getId()).orElseThrow().getAvailableCopies());
        assertEquals(0,jdbc.queryForObject("select current_borrowed from readers where user_id=?",Integer.class,u.getId()));
    }
}
