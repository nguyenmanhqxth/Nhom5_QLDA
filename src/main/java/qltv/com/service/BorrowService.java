package qltv.com.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import qltv.com.entity.Book;
import qltv.com.entity.BorrowRecord;
import qltv.com.entity.BorrowRecord.BorrowStatus;
import qltv.com.entity.Reader;
import qltv.com.entity.User;
import qltv.com.repository.BookRepository;
import qltv.com.repository.BorrowRecordRepository;
import qltv.com.repository.ReaderRepository;
import qltv.com.repository.UserRepository;
import qltv.com.support.Pagination;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

@Service
public class BorrowService {
    public static final List<BorrowStatus> OPEN_STATUSES = List.of(
        BorrowStatus.PENDING,
        BorrowStatus.CONFIRMED,
        BorrowStatus.BORROWED
    );
    public static final List<BorrowStatus> ACTIVE_LOAN_STATUSES = List.of(
        BorrowStatus.BORROWED
    );
    private static final BigDecimal DAILY_FINE = new BigDecimal("2000.00");

    private final BorrowRecordRepository records;
    private final BookRepository books;
    private final ReaderRepository readers;
    private final UserRepository users;
    private final EntityManager em;
    private final Clock clock;

    public BorrowService(BorrowRecordRepository records,
                         BookRepository books,
                         ReaderRepository readers,
                         UserRepository users,
                         EntityManager em,
                         Clock clock) {
        this.records = records;
        this.books = books;
        this.readers = readers;
        this.users = users;
        this.em = em;
        this.clock = clock;
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private Reader lockReader(Long userId) {
        Reader r = readers.lockByUserId(userId)
            .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thẻ độc giả."));
        em.refresh(r, LockModeType.PESSIMISTIC_WRITE);
        em.refresh(r.getUser());
        return r;
    }

    private BorrowRecord lockRecord(Long id) {
        Long owner = records.findReaderUserId(id)
            .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu mượn."));
        lockReader(owner);
        BorrowRecord r = records.lockById(id).orElseThrow();
        em.refresh(r, LockModeType.PESSIMISTIC_WRITE);
        return r;
    }

    private Book lockBook(Long id) {
        Book b = books.lockById(id)
            .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy sách (ID=" + id + ")."));
        em.refresh(b, LockModeType.PESSIMISTIC_WRITE);
        return b;
    }

    private User admin(Long id) {
        User u = id == null ? null : users.findById(id).orElse(null);
        if (u == null || !u.isEnabled() || u.getRole() != User.Role.ADMIN) {
            throw new IllegalArgumentException("Cần tài khoản quản trị viên đang hoạt động.");
        }
        return u;
    }

    private void eligible(Reader r) {
        if (!r.getUser().isEnabled() || r.getUser().getRole() != User.Role.USER) {
            throw new IllegalArgumentException("Tài khoản độc giả không hoạt động.");
        }
        if (records.countOverdueForReader(r.getId(), today()) > 0) {
            throw new IllegalArgumentException("Bạn đang có phiếu mượn quá hạn chưa trả.");
        }
    }

    private void ensureBookCanSupply(Book b) {
        if (b.getStatus() == Book.BookStatus.DISCONTINUED) {
            throw new IllegalArgumentException("Sách '" + b.getTitle() + "' đã ngừng phục vụ.");
        }
        if (b.getAvailableCopies() <= 0) {
            throw new IllegalArgumentException("Sách '" + b.getTitle() + "' hiện đã hết bản sao trong kho.");
        }
    }

    private void requireStatus(BorrowRecord r, BorrowStatus expected) {
        if (r.getStatus() != expected) {
            throw new IllegalArgumentException("Trạng thái phiếu không cho phép thao tác này.");
        }
    }

    public List<BorrowRecord> findAll() { return records.findAll(); }

    @Transactional(readOnly = true)
    public Optional<BorrowRecord> findById(Long id) {
        return records.findDetailedById(id);
    }

    public List<BorrowRecord> findByReader(Long id) { return records.findByReaderId(id); }

    public List<BorrowRecord> findPending() { return records.findByStatus(BorrowStatus.PENDING); }

    public List<BorrowRecord> findDueAlerts(Long readerId) {
        return records.findDueAlerts(readerId, today().plusDays(3));
    }

    public long countOpenCopiesForReader(Long readerId) {
        return records.countByReaderIdAndStatusIn(readerId, OPEN_STATUSES);
    }

    public long countActiveLoanCopiesForReader(Long readerId) {
        return records.countByReaderIdAndStatusIn(readerId, ACTIVE_LOAN_STATUSES);
    }

    public long countOverdueForReader(Long readerId) {
        return records.countOverdueForReader(readerId, today());
    }

    public boolean isBookInOpenSlip(Long readerId, Long bookId) {
        return records.existsByReaderIdAndBookIdAndStatusIn(readerId, bookId, OPEN_STATUSES);
    }

    @Transactional(readOnly = true)
    public Page<BorrowRecord> findPage(String status, int page) {
        return Pagination.load(page, Pagination.NEWEST_FIRST, p -> {
            if (status == null || status.isBlank()) return records.findAll(p);
            try {
                return records.findByStatus(BorrowStatus.valueOf(status), p);
            } catch (IllegalArgumentException ex) {
                return Page.empty(p);
            }
        });
    }

    @Transactional(readOnly = true)
    public Page<BorrowRecord> findPage(String status, String search, int page) {
        if (search == null || search.isBlank()) return findPage(status, page);
        BorrowStatus state = null;
        if (status != null && !status.isBlank()) {
            try {
                state = BorrowStatus.valueOf(status);
            } catch (IllegalArgumentException ex) {
                return Page.empty();
            }
        }
        BorrowStatus selected = state;
        return Pagination.load(page, Pagination.NEWEST_FIRST, p -> records.searchPage(selected, search.trim(), p));
    }

    @Transactional(readOnly = true)
    public Page<BorrowRecord> findByReader(Long readerId, int page) {
        return Pagination.load(page, Pagination.NEWEST_FIRST, p -> records.findByReaderId(readerId, p));
    }

    @Transactional
    public BorrowRecord requestBorrow(Long bookId, Long userId) {
        if (bookId == null) {
            throw new IllegalArgumentException("Dữ liệu sách mượn không hợp lệ.");
        }

        Reader reader = lockReader(userId);
        eligible(reader);

        long activeOpenCopies = records.countByReaderIdAndStatusIn(reader.getId(), OPEN_STATUSES);
        if (activeOpenCopies >= reader.getMaxBorrowAllowed()) {
            throw new IllegalArgumentException(
                "Vượt quá giới hạn mượn của thẻ độc giả (tối đa " + reader.getMaxBorrowAllowed()
                + " cuốn, đang giữ/chờ duyệt " + activeOpenCopies + " cuốn).");
        }

        Book book = lockBook(bookId);
        if (records.existsByReaderIdAndBookIdAndStatusIn(reader.getId(), book.getId(), OPEN_STATUSES)) {
            throw new IllegalArgumentException("Bạn đã có phiếu mượn đang hiệu lực cho sách '" + book.getTitle() + "'.");
        }
        ensureBookCanSupply(book);

        BorrowRecord record = new BorrowRecord(book, reader, null, null, BorrowStatus.PENDING);
        record.setBorrowFee(book.getBorrowFee());

        BorrowRecord saved = records.saveAndFlush(record);
        saved.setReceiptCode("PM" + String.format("%06d", saved.getId()));
        return saved;
    }

    @Transactional
    public BorrowRecord approveBorrow(Long id, Long adminId) {
        User actor = admin(adminId);
        BorrowRecord r = lockRecord(id);
        requireStatus(r, BorrowStatus.PENDING);
        if (r.getBook() == null) {
            throw new IllegalArgumentException("Phiếu mượn không có thông tin sách hợp lệ.");
        }
        eligible(r.getReader());

        Book book = lockBook(r.getBook().getId());
        ensureBookCanSupply(book);

        if (r.getReceiptCode() == null || r.getReceiptCode().isBlank()) {
            r.setReceiptCode("PM" + String.format("%06d", id));
        }
        r.setBorrowFee(book.getBorrowFee());
        r.setStaff(actor);
        r.setStatus(BorrowStatus.CONFIRMED);
        return r;
    }

    @Transactional
    public BorrowRecord confirmPayment(Long id, Long adminId) {
        User actor = admin(adminId);
        BorrowRecord r = lockRecord(id);
        requireStatus(r, BorrowStatus.CONFIRMED);
        if (r.getBook() == null) {
            throw new IllegalArgumentException("Phiếu mượn không có thông tin sách hợp lệ.");
        }
        eligible(r.getReader());

        Book b = lockBook(r.getBook().getId());
        ensureBookCanSupply(b);

        // US-11: trừ đúng 1 đơn vị kho khả dụng một lần duy nhất
        b.setAvailableCopies(b.getAvailableCopies() - 1);
        b.setStatus(b.getAvailableCopies() == 0 ? Book.BookStatus.OUT_OF_STOCK : Book.BookStatus.AVAILABLE);

        r.setBorrowFee(b.getBorrowFee());
        r.setStaff(actor);
        r.setConfirmedAt(LocalDateTime.now(clock));
        r.setBorrowDate(today());
        r.setDueDate(today().plusDays(14));
        r.setStatus(BorrowStatus.BORROWED);
        return r;
    }

    @Transactional
    public BorrowRecord returnBook(Long id, Long adminId) {
        User actor = adminId != null ? admin(adminId) : null;
        BorrowRecord r = lockRecord(id);
        requireStatus(r, BorrowStatus.BORROWED);
        if (r.getDueDate() == null) {
            throw new IllegalArgumentException("Phiếu chưa có hạn trả, cần kiểm tra dữ liệu.");
        }
        if (r.getBook() == null) {
            throw new IllegalArgumentException("Phiếu mượn không có thông tin sách.");
        }

        Book b = lockBook(r.getBook().getId());
        if (b.getAvailableCopies() + 1 > b.getTotalCopies()) {
            throw new IllegalArgumentException("Số lượng kho của sách '" + b.getTitle() + "' không nhất quán.");
        }

        // US-12: hoàn đúng 1 đơn vị vào kho
        b.setAvailableCopies(b.getAvailableCopies() + 1);
        if (b.getStatus() != Book.BookStatus.DISCONTINUED) {
            b.setStatus(Book.BookStatus.AVAILABLE);
        }

        // Phí phạt = 2.000đ × số ngày trả trễ (nếu có)
        long lateDays = Math.max(0, ChronoUnit.DAYS.between(r.getDueDate(), today()));
        r.setFineAmount(BigDecimal.valueOf(lateDays).multiply(DAILY_FINE));
        r.setReturnDate(today());
        if (actor != null) {
            r.setStaff(actor);
        }
        r.setStatus(BorrowStatus.RETURNED);
        return r;
    }

    @Transactional
    public BorrowRecord returnBook(Long id) {
        return returnBook(id, null);
    }

    @Transactional
    public void rejectBorrow(Long id, Long adminId, String reason) {
        User actor = admin(adminId);
        if (reason == null || reason.isBlank() || reason.trim().length() > 255) {
            throw new IllegalArgumentException("Vui lòng nhập lý do từ chối từ 1 đến 255 ký tự.");
        }
        BorrowRecord r = lockRecord(id);
        requireStatus(r, BorrowStatus.PENDING);
        r.setRejectionReason(reason.trim());
        r.setStaff(actor);
        r.setStatus(BorrowStatus.REJECTED);
    }

    @Transactional
    public BorrowRecord renewBorrow(Long id, Long userId) {
        BorrowRecord r = lockRecord(id);
        if (!r.getReader().getUser().getId().equals(userId)) {
            throw new IllegalArgumentException("Bạn không có quyền gia hạn phiếu này.");
        }
        requireStatus(r, BorrowStatus.BORROWED);
        if (!r.getReader().getUser().isEnabled()) {
            throw new IllegalArgumentException("Tài khoản đã bị khóa.");
        }
        if (r.getDueDate() == null || r.getDueDate().isBefore(today()) || r.getRenewCount() >= 1) {
            throw new IllegalArgumentException("Chỉ gia hạn tối đa 1 lần khi chưa quá hạn.");
        }
        r.setDueDate(r.getDueDate().plusDays(7));
        r.setRenewCount(r.getRenewCount() + 1);
        return r;
    }

    public long countPending() { return records.countByStatus(BorrowStatus.PENDING); }

    public long countOverdue() { return records.countOverdue(today()); }
}
