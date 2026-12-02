package qltv.com.entity;
import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;
@Entity
@Table(name="borrow_records")
public class BorrowRecord {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @Column(unique=true, nullable=false)
    private String receiptCode;
    @Column(nullable=false, updatable=false)
    private LocalDateTime createdAt;
    @Enumerated(EnumType.STRING) @Column(nullable=false)
    private BorrowStatus status;
    private String rejectionReason;
    private LocalDate borrowDate;
    private LocalDate dueDate;
    private LocalDate returnDate;
    @Column(nullable=false)
    private int renewCount = 0;
    private LocalDate lastRenewDate;
    private String notes;
    @ManyToOne(fetch=FetchType.EAGER) @JoinColumn(name="reader_id",nullable=false)
    private Reader reader;
    @ManyToOne(fetch=FetchType.EAGER) @JoinColumn(name="confirmed_by")
    private User confirmedBy;
    private LocalDateTime confirmedAt;
    @Column(nullable=false,precision=12,scale=2)
    private BigDecimal fineAmount = BigDecimal.ZERO;
    @OneToMany(mappedBy="borrowRecord",cascade=CascadeType.ALL,orphanRemoval=true) @OrderBy("id asc")
    private List<BorrowDetail> details = new ArrayList<>();

    public enum BorrowStatus { PENDING, CONFIRMED, BORROWED, RETURNED, OVERDUE, REJECTED }
    @PrePersist void initialize() {
        if (createdAt==null) createdAt=LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        if (receiptCode==null) receiptCode="PM-"+UUID.randomUUID().toString().replace("-","");
    }
    public BigDecimal getTotalFee() {
        return details.stream().map(BorrowDetail::getLineTotal).reduce(BigDecimal.ZERO,BigDecimal::add);
    }
    public int getTotalQuantity() { return details.stream().mapToInt(BorrowDetail::getQuantity).sum(); }
    public long getDaysToDue() { return dueDate==null ? 0 : java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")),dueDate); }
    public boolean isOverdue() { return (status==BorrowStatus.BORROWED || status==BorrowStatus.OVERDUE) && dueDate!=null && dueDate.isBefore(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))); }
    public boolean isDueSoon() { return status==BorrowStatus.BORROWED && dueDate!=null && getDaysToDue()>=0 && getDaysToDue()<=3; }
    public String getDisplayStatus() { return isOverdue() ? "OVERDUE" : status.name(); }
    public boolean isRenewable() { return status==BorrowStatus.BORROWED && !isOverdue() && renewCount==0; }

    public Long getId() { return id; }
    public void setId(Long value) { id=value; }
    public String getReceiptCode() { return receiptCode; }
    public void setReceiptCode(String value) { receiptCode=value; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime value) { createdAt=value; }
    public BorrowStatus getStatus() { return status; }
    public void setStatus(BorrowStatus value) { status=value; }
    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String value) { rejectionReason=value; }
    public LocalDate getBorrowDate() { return borrowDate; }
    public void setBorrowDate(LocalDate value) { borrowDate=value; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate value) { dueDate=value; }
    public LocalDate getReturnDate() { return returnDate; }
    public void setReturnDate(LocalDate value) { returnDate=value; }
    public int getRenewCount() { return renewCount; }
    public void setRenewCount(int value) { renewCount=value; }
    public LocalDate getLastRenewDate() { return lastRenewDate; }
    public void setLastRenewDate(LocalDate value) { lastRenewDate=value; }
    public String getNotes() { return notes; }
    public void setNotes(String value) { notes=value; }
    public Reader getReader() { return reader; }
    public void setReader(Reader value) { reader=value; }
    public User getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(User value) { confirmedBy=value; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime value) { confirmedAt=value; }
    public BigDecimal getFineAmount() { return fineAmount; }
    public void setFineAmount(BigDecimal value) { fineAmount=value; }
    public List<BorrowDetail> getDetails() { return details; }
    public void setDetails(List<BorrowDetail> value) { details=value; }
}
