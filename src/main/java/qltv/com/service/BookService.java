package qltv.com.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import qltv.com.entity.Book;
import qltv.com.entity.BorrowRecord;
import qltv.com.repository.BookRepository;
import qltv.com.repository.BorrowRecordRepository;
import qltv.com.repository.CategoryRepository;
import qltv.com.support.Pagination;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Service
public class BookService {
    private static final List<BorrowRecord.BorrowStatus> ACTIVE_BORROW_STATUSES = List.of(
        BorrowRecord.BorrowStatus.PENDING,
        BorrowRecord.BorrowStatus.CONFIRMED,
        BorrowRecord.BorrowStatus.BORROWED
    );

    private final BookRepository bookRepository;
    private final CategoryRepository categoryRepository;
    private final BorrowRecordRepository borrowRecordRepository;
    private final R2StorageService r2StorageService;

    public BookService(BookRepository bookRepository,
                       CategoryRepository categoryRepository,
                       BorrowRecordRepository borrowRecordRepository,
                       R2StorageService r2StorageService) {
        this.bookRepository = bookRepository;
        this.categoryRepository = categoryRepository;
        this.borrowRecordRepository = borrowRecordRepository;
        this.r2StorageService = r2StorageService;
    }

    public List<Book> findAll() { return bookRepository.findAll(); }

    public List<Book> findAllByIds(Iterable<Long> ids) { return bookRepository.findAllById(ids); }

    public Optional<Book> findById(Long id) { return bookRepository.findById(id); }

    public List<Book> searchByTitle(String title) {
        return bookRepository.findByTitleContainingIgnoreCase(title);
    }

    public List<Book> searchByTitleOrAuthor(String keyword) {
        return bookRepository.searchByTitleOrAuthor(keyword);
    }

    public List<Book> findAvailable() { return bookRepository.findAvailableBooks(); }

    public List<Book> findByCategory(Long categoryId) {
        return bookRepository.findByCategoryId(categoryId);
    }

    public List<Book> findLatest6() {
        return bookRepository.findTop6ByOrderByIdDesc();
    }

    public Page<Book> findPage(String search, int page) {
        return findAdminPage(search, null, page);
    }

    public Page<Book> findAdminPage(String search, Long categoryId, int page) {
        String keyword = search == null || search.isBlank() ? null : search.trim();
        return Pagination.load(page, Pagination.NEWEST_FIRST,
            pageable -> bookRepository.findAdminPage(keyword, categoryId, pageable));
    }

    public Page<Book> findWithFilters(String keyword, Long categoryId,
                                      String sort, boolean availableOnly, int page) {
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        Sort order = switch (sort == null ? "newest" : sort) {
            case "az" -> Sort.by("title").ascending().and(Sort.by("id"));
            case "za" -> Sort.by("title").descending().and(Sort.by("id"));
            case "oldest" -> Sort.by("id").ascending();
            default -> Pagination.NEWEST_FIRST;
        };
        return Pagination.load(page, order, pageable ->
            bookRepository.findWithFilters(normalizedKeyword, categoryId, availableOnly, pageable));
    }

    @Transactional
    public Book save(Book book, Long categoryId) {
        return save(book, categoryId, null, false);
    }

    @Transactional
    public Book save(Book book, Long categoryId, MultipartFile coverImageFile, boolean removeCoverImage) {
        if (book.getTitle() == null || book.getTitle().isBlank()) {
            throw new RuntimeException("Tên sách không được để trống!");
        }
        if (book.getTotalCopies() < 0 || book.getAvailableCopies() < 0) {
            throw new RuntimeException("Số lượng sách không được âm!");
        }
        if (book.getAvailableCopies() > book.getTotalCopies()) {
            throw new RuntimeException("Số lượng còn lại không được lớn hơn tổng số lượng!");
        }
        if (book.getPrice() < 0) {
            throw new RuntimeException("Giá sách không được âm!");
        }
        if (book.getBorrowFee() == null) {
            book.setBorrowFee(BigDecimal.ZERO);
        }
        if (book.getBorrowFee().compareTo(BigDecimal.ZERO) < 0) {
            throw new RuntimeException("Phí mượn sách không được âm!");
        }

        if (categoryId != null && categoryId > 0) {
            book.setCategory(categoryRepository.findById(categoryId)
                .orElseThrow(() -> new IllegalArgumentException("Thể loại không tồn tại.")));
        } else {
            book.setCategory(null);
        }

        String previousCover = null;
        if (book.getId() != null) {
            Book existing = bookRepository.lockById(book.getId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy sách."));
            int inCirculation = existing.getTotalCopies() - existing.getAvailableCopies();
            if (book.getTotalCopies() < inCirculation) {
                throw new IllegalArgumentException("Tổng số bản không được ít hơn số bản đang lưu hành.");
            }
            book.setAvailableCopies(book.getTotalCopies() - inCirculation);
            previousCover = existing.getCoverImage();
        }

        if (coverImageFile != null && !coverImageFile.isEmpty()) {
            String uploadedUrl = r2StorageService.uploadBookCover(coverImageFile);
            book.setCoverImage(uploadedUrl);
        } else if (removeCoverImage) {
            book.setCoverImage(null);
        } else if (book.getCoverImage() == null || book.getCoverImage().isBlank()) {
            book.setCoverImage(previousCover);
        } else {
            book.setCoverImage(book.getCoverImage().trim());
        }

        if (book.getStatus() == Book.BookStatus.DISCONTINUED) {
            book.setStatus(Book.BookStatus.DISCONTINUED);
        } else {
            book.setStatus(book.getAvailableCopies() > 0
                ? Book.BookStatus.AVAILABLE
                : Book.BookStatus.OUT_OF_STOCK);
        }
        Book saved = bookRepository.save(book);
        if (previousCover != null && !previousCover.equals(saved.getCoverImage())) {
            r2StorageService.deleteIfManaged(previousCover);
        }
        return saved;
    }

    @Transactional
    public void delete(Long id) {
        if (borrowRecordRepository.existsByBookIdAndStatusIn(id, ACTIVE_BORROW_STATUSES)) {
            throw new RuntimeException("Không thể xóa sách đang trong quá trình mượn hoặc chờ xử lý!");
        }
        if (borrowRecordRepository.existsByBookId(id)) {
            throw new IllegalArgumentException("Sách đã có lịch sử mượn; hãy chuyển sang ngừng phục vụ để giữ lịch sử.");
        }
        String coverToDelete = bookRepository.findById(id)
            .map(Book::getCoverImage)
            .orElse(null);
        bookRepository.deleteById(id);
        if (coverToDelete != null) {
            r2StorageService.deleteIfManaged(coverToDelete);
        }
    }

    public long count() { return bookRepository.count(); }
}
