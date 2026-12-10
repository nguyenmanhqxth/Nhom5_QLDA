package qltv.com.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "books")
public class Book {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    private String author;
    private String publisher;
    private String isbn;
    private LocalDate publishDate;
    private int totalCopies;
    private int availableCopies;
    private String description;

    @Column(length = 500)
    private String coverImage;

    private double price;

    @Column(name = "borrow_fee", nullable = false, precision = 12, scale = 2,
            columnDefinition = "decimal(12,2) default 0")
    private BigDecimal borrowFee = BigDecimal.ZERO;

    @ManyToOne
    @JoinColumn(name = "category_id")
    private Category category;

    @Enumerated(EnumType.STRING)
    private BookStatus status;

    public enum BookStatus { AVAILABLE, OUT_OF_STOCK, DISCONTINUED }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }

    public String getPublisher() { return publisher; }
    public void setPublisher(String publisher) { this.publisher = publisher; }

    public String getIsbn() { return isbn; }
    public void setIsbn(String isbn) { this.isbn = isbn; }

    public LocalDate getPublishDate() { return publishDate; }
    public void setPublishDate(LocalDate publishDate) { this.publishDate = publishDate; }

    public int getTotalCopies() { return totalCopies; }
    public void setTotalCopies(int totalCopies) { this.totalCopies = totalCopies; }

    public int getAvailableCopies() { return availableCopies; }
    public void setAvailableCopies(int availableCopies) { this.availableCopies = availableCopies; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getCoverImage() { return coverImage; }
    public void setCoverImage(String coverImage) { this.coverImage = coverImage; }

    public double getPrice() { return price; }
    public void setPrice(double price) { this.price = price; }

    public BigDecimal getBorrowFee() {
        return borrowFee == null ? BigDecimal.ZERO : borrowFee;
    }

    public void setBorrowFee(BigDecimal borrowFee) {
        this.borrowFee = borrowFee == null ? BigDecimal.ZERO : borrowFee;
    }

    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }

    public BookStatus getStatus() { return status; }
    public void setStatus(BookStatus status) { this.status = status; }
}
