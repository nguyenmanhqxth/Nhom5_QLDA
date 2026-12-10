package qltv.com.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Entity
@Table(name = "borrow_records")
public class BorrowRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @ManyToOne
    @JoinColumn(name = "reader_id", nullable = false)
    private Reader reader;

    @ManyToOne
    @JoinColumn(name = "staff_id")
    private User staff;

    private LocalDate borrowDate;
    private LocalDate dueDate;
    private LocalDate returnDate;

    @Enumerated(EnumType.STRING)
    private BorrowStatus status;

    private String notes;

    @Column(name = "borrow_fee", nullable = false, precision = 12, scale = 2,
            columnDefinition = "decimal(12,2) default 0")
    private BigDecimal borrowFee = BigDecimal.ZERO;

    private String receiptCode;

    @Column(length = 255)
    private String rejectionReason;

    private LocalDateTime confirmedAt;

    @Column(nullable = false, precision = 12, scale = 2, columnDefinition = "decimal(12,2) default 0")
    private BigDecimal fineAmount = BigDecimal.ZERO;

    private int renewCount = 0;

    @Column(updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public enum BorrowStatus { PENDING, CONFIRMED, BORROWED, RETURNED, REJECTED }

    public BorrowRecord() {}

    public BorrowRecord(Book book, Reader reader, LocalDate borrowDate, LocalDate dueDate, BorrowStatus status) {
        this.book = book;
        this.reader = reader;
        this.borrowDate = borrowDate;
        this.dueDate = dueDate;
        this.status = status;
        this.borrowFee = book != null ? book.getBorrowFee() : BigDecimal.ZERO;
    }

    public boolean isOverdue(LocalDate today) {
        return status == BorrowStatus.BORROWED
            && dueDate != null
            && today != null
            && dueDate.isBefore(today);
    }

    public long getOverdueDays(LocalDate today) {
        if (!isOverdue(today)) {
            return 0;
        }
        return ChronoUnit.DAYS.between(dueDate, today);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Book getBook() { return book; }
    public void setBook(Book book) { this.book = book; }

    public Reader getReader() { return reader; }
    public void setReader(Reader reader) { this.reader = reader; }

    public User getStaff() { return staff; }
    public void setStaff(User staff) { this.staff = staff; }

    public LocalDate getBorrowDate() { return borrowDate; }
    public void setBorrowDate(LocalDate borrowDate) { this.borrowDate = borrowDate; }

    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }

    public LocalDate getReturnDate() { return returnDate; }
    public void setReturnDate(LocalDate returnDate) { this.returnDate = returnDate; }

    public BorrowStatus getStatus() { return status; }
    public void setStatus(BorrowStatus status) { this.status = status; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public BigDecimal getBorrowFee() {
        return borrowFee == null ? BigDecimal.ZERO : borrowFee;
    }

    public void setBorrowFee(BigDecimal borrowFee) {
        this.borrowFee = borrowFee == null ? BigDecimal.ZERO : borrowFee;
    }

    public String getReceiptCode() { return receiptCode; }
    public void setReceiptCode(String receiptCode) { this.receiptCode = receiptCode; }

    public int getRenewCount() { return renewCount; }
    public void setRenewCount(int renewCount) { this.renewCount = renewCount; }

    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String value) { rejectionReason = value; }

    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime value) { confirmedAt = value; }

    public BigDecimal getFineAmount() {
        return fineAmount == null ? BigDecimal.ZERO : fineAmount;
    }

    public void setFineAmount(BigDecimal value) {
        fineAmount = value == null ? BigDecimal.ZERO : value;
    }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
