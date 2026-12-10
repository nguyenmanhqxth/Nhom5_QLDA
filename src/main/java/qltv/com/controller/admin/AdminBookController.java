package qltv.com.controller.admin;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;
import qltv.com.entity.Book;
import qltv.com.repository.CategoryRepository;
import qltv.com.service.BookService;
import qltv.com.support.Pagination;

import java.math.BigDecimal;
import java.util.Optional;

@Controller
public class AdminBookController {
    private static final BigDecimal DEFAULT_BOOK_BORROW_FEE = new BigDecimal("15000");

    private final BookService bookService;
    private final CategoryRepository categoryRepository;

    public AdminBookController(BookService bookService,
                               CategoryRepository categoryRepository) {
        this.bookService = bookService;
        this.categoryRepository = categoryRepository;
    }

    @GetMapping("/admin/books")
    public String adminBooks(Model model,
                             @RequestParam(required = false) String search,
                             @RequestParam(required = false) Long categoryId,
                             @RequestParam(defaultValue = "0") int page) {
        Pagination.addToModel(model, "books", bookService.findAdminPage(search, categoryId, page),
            UriComponentsBuilder.fromPath("/admin/books")
                .queryParamIfPresent("search", Optional.ofNullable(search))
                .queryParamIfPresent("categoryId", Optional.ofNullable(categoryId)));
        model.addAttribute("search", search);
        model.addAttribute("selectedCategory", categoryId);
        model.addAttribute("categories", categoryRepository.findAll());
        return "admin/books";
    }

    @GetMapping("/admin/books/new")
    public String newBookForm(Model model) {
        Book book = new Book();
        book.setStatus(Book.BookStatus.AVAILABLE);
        book.setBorrowFee(DEFAULT_BOOK_BORROW_FEE);
        model.addAttribute("book", book);
        model.addAttribute("categories", categoryRepository.findAll());
        return "admin/book-form";
    }

    @GetMapping("/admin/books/edit/{id}")
    public String editBookForm(@PathVariable Long id, Model model, RedirectAttributes ra) {
        Optional<Book> bookOpt = bookService.findById(id);
        if (bookOpt.isEmpty()) {
            ra.addFlashAttribute("error", "Không tìm thấy sách!");
            return "redirect:/admin/books";
        }
        model.addAttribute("book", bookOpt.get());
        model.addAttribute("categories", categoryRepository.findAll());
        return "admin/book-form";
    }

    @PostMapping("/admin/books/save")
    public String saveBook(@ModelAttribute Book book,
                           @RequestParam(name = "categoryId", required = false) Long categoryId,
                           @RequestParam(name = "coverImageFile", required = false) MultipartFile coverImageFile,
                           @RequestParam(name = "removeCoverImage", defaultValue = "false") boolean removeCoverImage,
                           Model model,
                           RedirectAttributes ra) {
        boolean isUpdate = book.getId() != null;
        try {
            bookService.save(book, categoryId, coverImageFile, removeCoverImage);
            ra.addFlashAttribute("success",
                isUpdate ? "Cập nhật sách thành công!" : "Thêm sách thành công!");
            return "redirect:/admin/books";
        } catch (RuntimeException e) {
            if (isUpdate && !removeCoverImage && (book.getCoverImage() == null || book.getCoverImage().isBlank())) {
                bookService.findById(book.getId())
                    .map(Book::getCoverImage)
                    .ifPresent(book::setCoverImage);
            }
            if (categoryId != null && categoryId > 0) {
                categoryRepository.findById(categoryId).ifPresent(book::setCategory);
            }
            model.addAttribute("book", book);
            model.addAttribute("categories", categoryRepository.findAll());
            model.addAttribute("error", e.getMessage());
            return "admin/book-form";
        }
    }

    @PostMapping("/admin/books/delete/{id}")
    public String deleteBook(@PathVariable Long id, RedirectAttributes ra) {
        try {
            bookService.delete(id);
            ra.addFlashAttribute("success", "Xóa sách thành công!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/books";
    }
}
