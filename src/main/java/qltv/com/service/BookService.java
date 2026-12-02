package qltv.com.service;

import qltv.com.entity.Book;
import qltv.com.entity.BorrowRecord;
import qltv.com.repository.BookRepository;
import qltv.com.repository.BorrowDetailRepository;
import qltv.com.repository.CategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BookService {
    private final BookRepository bookRepository;
    private final CategoryRepository categoryRepository;
    private final BorrowDetailRepository borrowDetailRepository;

    public BookService(BookRepository bookRepository,
                       CategoryRepository categoryRepository,
                       BorrowDetailRepository borrowDetailRepository) {
        this.bookRepository = bookRepository;
        this.categoryRepository = categoryRepository;
        this.borrowDetailRepository = borrowDetailRepository;
    }

    public List<Book> findAll() { return bookRepository.findAll(); }

    public Optional<Book> findById(Long id) { return bookRepository.findById(id); }

    public List<Book> searchByTitle(String title) {
        return bookRepository.findByTitleContainingIgnoreCase(title);
    }

    public List<Book> searchByTitleOrAuthor(String keyword) {
        return bookRepository.searchByTitleOrAuthor(keyword);
    }

    public List<Book> findAvailable() { return bookRepository.findAll().stream().filter(b -> b.getAvailableCopies()>0).toList(); }

    public List<Book> findByCategory(Long categoryId) {
        return bookRepository.findByCategoryId(categoryId);
    }

    // Lấy 6 sách mới nhất cho trang chủ
    public List<Book> findLatest6() {
        List<Book> all = bookRepository.findTop6Latest();
        return all.stream().limit(6).collect(Collectors.toList());
    }

    // Tìm kiếm + lọc + sắp xếp cho Kho sách
    public List<Book> findWithFilters(String keyword, Long categoryId,
                                      String sort, boolean availableOnly) {
        List<Book> books;

        // Lấy dữ liệu theo filter
        if (keyword != null && !keyword.isEmpty() && categoryId != null) {
            books = bookRepository.searchByCategoryAndKeyword(categoryId, keyword);
        } else if (keyword != null && !keyword.isEmpty()) {
            books = bookRepository.searchByTitleOrAuthor(keyword);
        } else if (categoryId != null) {
            books = bookRepository.findByCategoryId(categoryId);
        } else {
            books = bookRepository.findAll();
        }

        // Lọc còn sách
        if (availableOnly) {
            books = books.stream()
                .filter(b -> b.getAvailableCopies() > 0)
                .collect(Collectors.toList());
        }

        // Sắp xếp
        if (sort != null) {
            switch (sort) {
                case "az" -> books.sort(Comparator.comparing(Book::getTitle));
                case "za" -> books.sort(Comparator.comparing(Book::getTitle).reversed());
                case "newest" -> books.sort(Comparator.comparing(Book::getId).reversed());
                case "oldest" -> books.sort(Comparator.comparing(Book::getId));
            }
        } else {
            books.sort(Comparator.comparing(Book::getId).reversed());
        }

        return books;
    }


    @Transactional
    public Book save(Book input,Long categoryId) {
        if (input.getTitle()==null || input.getTitle().isBlank() || input.getTitle().length()>255
            || input.getTotalCopies()<0 || input.getPrice()==null || input.getBorrowFee()==null
            || input.getPrice().signum()<0 || input.getBorrowFee().signum()<0
            || input.getPrice().scale()>2 || input.getBorrowFee().scale()>2
            || input.getPrice().compareTo(new java.math.BigDecimal("9999999999.99"))>0
            || input.getBorrowFee().compareTo(new java.math.BigDecimal("9999999999.99"))>0)
            throw new IllegalArgumentException("Tên sách, số lượng, giá hoặc phí không hợp lệ.");
        Book book;
        if (input.getId()==null) {
            book=new Book(); book.setAvailableCopies(input.getTotalCopies());
        } else {
            book=bookRepository.lockById(input.getId()).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy sách."));
            int checkedOut=book.getTotalCopies()-book.getAvailableCopies();
            if (input.getTotalCopies()<checkedOut) throw new IllegalArgumentException("Tổng số bản không thể nhỏ hơn số bản đang mượn.");
            book.setAvailableCopies(input.getTotalCopies()-checkedOut);
        }
        book.setTitle(input.getTitle().trim()); book.setAuthor(input.getAuthor()); book.setPublisher(input.getPublisher());
        book.setIsbn(input.getIsbn()); book.setPublishDate(input.getPublishDate()); book.setDescription(input.getDescription());
        book.setCoverImage(input.getCoverImage()); book.setPrice(input.getPrice()); book.setBorrowFee(input.getBorrowFee());
        book.setTotalCopies(input.getTotalCopies());
        book.setCategory(categoryId==null ? null : categoryRepository.findById(categoryId).orElseThrow(() -> new IllegalArgumentException("Thể loại không tồn tại.")));
        book.setStatus(book.getAvailableCopies()>0 ? Book.BookStatus.AVAILABLE : Book.BookStatus.OUT_OF_STOCK);
        return bookRepository.save(book);
    }
    @Transactional
    public void delete(Long id) {
        bookRepository.lockById(id).orElseThrow();
        if (borrowDetailRepository.existsByBookId(id)) throw new IllegalArgumentException("Sách đã có lịch sử mượn, không thể xóa.");
        bookRepository.deleteById(id);
    }

    public long count() { return bookRepository.count(); }
}
