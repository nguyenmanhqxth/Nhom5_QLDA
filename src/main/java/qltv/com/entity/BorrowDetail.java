package qltv.com.entity;
import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;
@Entity
@Table(name="borrow_details",uniqueConstraints=@UniqueConstraint(columnNames={"borrow_record_id","book_id"}))
public class BorrowDetail {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="borrow_record_id",nullable=false)
    private BorrowRecord borrowRecord;
    @ManyToOne(fetch=FetchType.EAGER) @JoinColumn(name="book_id",nullable=false)
    private Book book;
    @Column(nullable=false)
    private int quantity;
    @Column(nullable=false,precision=12,scale=2)
    private BigDecimal borrowFee;
    public BigDecimal getLineTotal() { return borrowFee.multiply(BigDecimal.valueOf(quantity)); }
    public Long getId() { return id; }
    public void setId(Long value) { id=value; }
    public BorrowRecord getBorrowRecord() { return borrowRecord; }
    public void setBorrowRecord(BorrowRecord value) { borrowRecord=value; }
    public Book getBook() { return book; }
    public void setBook(Book value) { book=value; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int value) { quantity=value; }
    public BigDecimal getBorrowFee() { return borrowFee; }
    public void setBorrowFee(BigDecimal value) { borrowFee=value; }
}
