package qltv.com.service;
import qltv.com.entity.*;
import qltv.com.entity.BorrowRecord.BorrowStatus;
import qltv.com.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.math.BigDecimal;
import java.util.*;

@Service
@Transactional(readOnly=true)
public class BorrowService {
    private final BorrowRecordRepository records;
    private final BookRepository books;
    private final ReaderRepository readers;
    private final UserRepository users;
    private final EntityManager em;
    private final Clock clock;
    public BorrowService(BorrowRecordRepository records,BookRepository books,ReaderRepository readers,
                         UserRepository users,EntityManager em,Clock clock) {
        this.records=records; this.books=books; this.readers=readers; this.users=users; this.em=em; this.clock=clock;
    }
    private LocalDate today() { return LocalDate.now(clock); }
    public List<BorrowRecord> findAll() { return records.findAllWithDetails(); }
    public Optional<BorrowRecord> findById(Long id) { return records.findDetailed(id); }
    public List<BorrowRecord> findByReader(Long id) { return records.findByReaderId(id); }
    public long countPending() { return findAll().stream().filter(r -> r.getStatus()==BorrowStatus.PENDING).count(); }
    public long countOverdue() { return findAll().stream().filter(this::overdue).count(); }
    private boolean overdue(BorrowRecord r) {
        return (r.getStatus()==BorrowStatus.BORROWED || r.getStatus()==BorrowStatus.OVERDUE)
            && r.getDueDate()!=null && r.getDueDate().isBefore(today());
    }
    private boolean active(BorrowRecord r) {
        return r.getStatus()!=BorrowStatus.RETURNED && r.getStatus()!=BorrowStatus.REJECTED;
    }
    private Reader lockReader(Long userId) {
        Reader r=readers.lockByUserId(userId).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thẻ độc giả."));
        em.refresh(r,LockModeType.PESSIMISTIC_WRITE);
        em.refresh(r.getUser());
        return r;
    }
    private void eligible(Reader reader) {
        if (!reader.getUser().isEnabled()) throw new IllegalArgumentException("Tài khoản đã bị khóa.");
        if (reader.getMemberExpiry()==null || reader.getMemberExpiry().isBefore(today()))
            throw new IllegalArgumentException("Thẻ độc giả đã hết hạn.");
        if (records.findByReaderId(reader.getId()).stream().anyMatch(this::overdue))
            throw new IllegalArgumentException("Độc giả có sách quá hạn, không thể mượn thêm.");
    }
    private User admin(Long id) {
        User actor=users.findById(id).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người xác nhận."));
        if (actor.getRole()!=User.Role.ADMIN || !actor.isEnabled()) throw new IllegalArgumentException("Cần quyền Admin.");
        return actor;
    }
    private BorrowRecord lockRecord(Long id) {
        Long uid=records.findReaderUserId(id).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu."));
        lockReader(uid);
        BorrowRecord r=records.lockById(id).orElseThrow();
        em.refresh(r,LockModeType.PESSIMISTIC_WRITE);
        r.getDetails().size();
        return r;
    }
    private Map<Long,Book> lockBooks(Collection<Long> ids) {
        Map<Long,Book> result=new TreeMap<>();
        for (Long id:new TreeSet<>(ids)) {
            Book b=books.lockById(id).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy sách."));
            em.refresh(b,LockModeType.PESSIMISTIC_WRITE); result.put(id,b);
        }
        return result;
    }
    private Map<Long,Book> stock(BorrowRecord r) {
        Map<Long,Book> locked=lockBooks(r.getDetails().stream().map(d -> d.getBook().getId()).toList());
        for (BorrowDetail d:r.getDetails()) {
            Book b=locked.get(d.getBook().getId());
            if (d.getQuantity()>b.getAvailableCopies() || b.getStatus()==Book.BookStatus.DISCONTINUED)
                throw new IllegalArgumentException("Không đủ sách để giao: "+b.getTitle());
        }
        return locked;
    }
    private void requireStatus(BorrowRecord r,BorrowStatus expected) {
        if (r.getStatus()!=expected) throw new IllegalArgumentException("Trạng thái phiếu không cho phép thao tác này.");
    }
    @Transactional
    public BorrowRecord requestBorrow(Map<Long,Integer> requested,Long userId) {
        if (requested==null || requested.isEmpty() || requested.size()>20)
            throw new IllegalArgumentException("Vui lòng chọn từ 1 đến 20 đầu sách.");
        for (var e:requested.entrySet()) {
            if (e.getKey()==null || e.getValue()==null || e.getValue()<1 || e.getValue()>20)
                throw new IllegalArgumentException("Số lượng mỗi sách phải từ 1 đến 20.");
        }
        Reader reader=lockReader(userId); eligible(reader);
        List<BorrowRecord> history=records.findByReaderId(reader.getId());
        List<BorrowDetail> activeDetails=history.stream().filter(this::active).flatMap(r -> r.getDetails().stream()).toList();
        if (activeDetails.stream().anyMatch(d -> requested.containsKey(d.getBook().getId())))
            throw new IllegalArgumentException("Có sách đã được đăng ký hoặc đang mượn, không được đăng ký trùng.");
        int requestedCount=requested.values().stream().mapToInt(Integer::intValue).sum();
        if (activeDetails.stream().mapToInt(BorrowDetail::getQuantity).sum()+requestedCount>reader.getMaxBorrowAllowed())
            throw new IllegalArgumentException("Vượt giới hạn số cuốn được mượn của thẻ.");
        Map<Long,Book> locked=lockBooks(requested.keySet());
        BorrowRecord r=new BorrowRecord(); r.setReader(reader); r.setStatus(BorrowStatus.PENDING);
        for (var e:new TreeMap<>(requested).entrySet()) {
            Book b=locked.get(e.getKey());
            if (b.getStatus()==Book.BookStatus.DISCONTINUED || b.getAvailableCopies()<e.getValue())
                throw new IllegalArgumentException("Không đủ số lượng sách: "+b.getTitle());
            BorrowDetail d=new BorrowDetail(); d.setBook(b); d.setBorrowRecord(r); d.setQuantity(e.getValue());
            d.setBorrowFee(b.getBorrowFee()); r.getDetails().add(d);
        }
        return records.save(r);
    }
    @Transactional
    public BorrowRecord requestBorrow(Long bookId,Long userId) { return requestBorrow(Map.of(bookId,1),userId); }
    @Transactional
    public BorrowRecord approveBorrow(Long id,Long adminId) {
        admin(adminId); BorrowRecord r=lockRecord(id); requireStatus(r,BorrowStatus.PENDING);
        eligible(r.getReader()); stock(r); r.setStatus(BorrowStatus.CONFIRMED); return r;
    }
    @Transactional
    public void rejectBorrow(Long id,String reason) {
        if (reason==null || reason.isBlank() || reason.length()>255) throw new IllegalArgumentException("Cần lý do từ chối từ 1 đến 255 ký tự.");
        BorrowRecord r=lockRecord(id); requireStatus(r,BorrowStatus.PENDING);
        r.setRejectionReason(reason.trim()); r.setStatus(BorrowStatus.REJECTED);
    }
    @Transactional
    public BorrowRecord confirmPayment(Long id,Long adminId) {
        User actor=admin(adminId); BorrowRecord r=lockRecord(id); requireStatus(r,BorrowStatus.CONFIRMED);
        eligible(r.getReader()); Map<Long,Book> locked=stock(r);
        for (BorrowDetail d:r.getDetails()) {
            Book b=locked.get(d.getBook().getId()); b.setAvailableCopies(b.getAvailableCopies()-d.getQuantity());
            b.setStatus(b.getAvailableCopies()==0 ? Book.BookStatus.OUT_OF_STOCK : Book.BookStatus.AVAILABLE);
        }
        Reader reader=r.getReader(); reader.setCurrentBorrowed(reader.getCurrentBorrowed()+r.getTotalQuantity());
        r.setConfirmedBy(actor); r.setConfirmedAt(LocalDateTime.now(clock));
        r.setBorrowDate(today()); r.setDueDate(today().plusDays(14)); r.setStatus(BorrowStatus.BORROWED);
        return r;
    }
    @Transactional
    public BorrowRecord returnBook(Long id) {
        BorrowRecord r=lockRecord(id);
        if (r.getStatus()!=BorrowStatus.BORROWED && r.getStatus()!=BorrowStatus.OVERDUE)
            throw new IllegalArgumentException("Chỉ được trả phiếu đang mượn.");
        Map<Long,Book> locked=lockBooks(r.getDetails().stream().map(d -> d.getBook().getId()).toList());
        for (BorrowDetail d:r.getDetails()) {
            Book b=locked.get(d.getBook().getId());
            if (b.getAvailableCopies()+d.getQuantity()>b.getTotalCopies()) throw new IllegalArgumentException("Tồn kho không nhất quán, cần kiểm tra trước khi trả.");
            b.setAvailableCopies(b.getAvailableCopies()+d.getQuantity());
            if (b.getStatus()!=Book.BookStatus.DISCONTINUED) b.setStatus(Book.BookStatus.AVAILABLE);
        }
        Reader reader=r.getReader();
        if (reader.getCurrentBorrowed()<r.getTotalQuantity()) throw new IllegalArgumentException("Số sách đang mượn không nhất quán.");
        reader.setCurrentBorrowed(reader.getCurrentBorrowed()-r.getTotalQuantity());
        long late=Math.max(0,ChronoUnit.DAYS.between(r.getDueDate(),today()));
        r.setFineAmount(BigDecimal.valueOf(late).multiply(new BigDecimal("2000.00")));
        r.setReturnDate(today()); r.setStatus(BorrowStatus.RETURNED); return r;
    }
    @Transactional
    public BorrowRecord renewBorrow(Long id,Long userId) {
        BorrowRecord r=lockRecord(id);
        if (!r.getReader().getUser().getId().equals(userId)) throw new IllegalArgumentException("Bạn không có quyền gia hạn phiếu này.");
        requireStatus(r,BorrowStatus.BORROWED);
        if (overdue(r) || r.getRenewCount()>=1) throw new IllegalArgumentException("Chỉ gia hạn một lần khi chưa quá hạn.");
        if (!r.getReader().getUser().isEnabled()) throw new IllegalArgumentException("Tài khoản đã bị khóa.");
        r.setDueDate(r.getDueDate().plusDays(7)); r.setRenewCount(1); r.setLastRenewDate(today()); return r;
    }
}
