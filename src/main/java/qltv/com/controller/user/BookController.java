package qltv.com.controller.user;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;
import qltv.com.entity.Book;
import qltv.com.repository.CategoryRepository;
import qltv.com.service.BookService;
import qltv.com.service.BorrowService;
import qltv.com.service.ReaderService;
import qltv.com.service.UserService;
import qltv.com.support.Pagination;

import java.util.Optional;

@Controller
public class BookController {
    private final BookService bookService;
    private final CategoryRepository categoryRepository;
    private final BorrowService borrowService;
    private final ReaderService readerService;
    private final UserService userService;

    public BookController(BookService bookService,
                          CategoryRepository categoryRepository,
                          BorrowService borrowService,
                          ReaderService readerService,
                          UserService userService) {
        this.bookService = bookService;
        this.categoryRepository = categoryRepository;
        this.borrowService = borrowService;
        this.readerService = readerService;
        this.userService = userService;
    }

    @GetMapping({"/user/home"})
    public String home(Model model,
                       Authentication auth,
                       @RequestParam(defaultValue = "0") int page) {
        Pagination.addToModel(model, "books",
            bookService.findWithFilters(null, null, "newest", false, page), "/user/home");
        model.addAttribute("categories", categoryRepository.findAll());
        model.addAttribute("totalBooks", bookService.count());
        if (auth != null) {
            userService.findByUsername(auth.getName()).ifPresent(user ->
                readerService.findByUserId(user.getId()).ifPresent(reader ->
                    model.addAttribute("dueAlerts", borrowService.findDueAlerts(reader.getId()))
                )
            );
        }
        return "user/home";
    }

    @GetMapping("/books/list")
    public String bookList(Model model,
                           @RequestParam(required = false) String search,
                           @RequestParam(required = false) Long categoryId,
                           @RequestParam(required = false) String sort,
                           @RequestParam(required = false, defaultValue = "false") boolean availableOnly,
                           @RequestParam(defaultValue = "0") int page) {
        Pagination.addToModel(model, "books",
            bookService.findWithFilters(search, categoryId, sort, availableOnly, page),
            UriComponentsBuilder.fromPath("/books/list")
                .queryParamIfPresent("search", Optional.ofNullable(search))
                .queryParamIfPresent("categoryId", Optional.ofNullable(categoryId))
                .queryParamIfPresent("sort", Optional.ofNullable(sort))
                .queryParam("availableOnly", availableOnly));
        model.addAttribute("categories", categoryRepository.findAll());
        model.addAttribute("search", search);
        model.addAttribute("selectedCategory", categoryId);
        model.addAttribute("sort", sort);
        model.addAttribute("availableOnly", availableOnly);
        return "user/book-list";
    }

    @GetMapping("/books/detail/{id}")
    public String bookDetail(@PathVariable Long id,
                             Model model,
                             Authentication auth) {
        Book book = bookService.findById(id)
            .orElseThrow(() -> new RuntimeException("Không tìm thấy sách"));
        model.addAttribute("book", book);

        if (auth != null) {
            userService.findByUsername(auth.getName()).ifPresent(user ->
                readerService.findByUserId(user.getId()).ifPresent(reader -> {
                    long openCopies = borrowService.countOpenCopiesForReader(reader.getId());
                    long remainingQuota = Math.max(0, reader.getMaxBorrowAllowed() - openCopies);
                    model.addAttribute("alreadyBorrowing",
                        borrowService.isBookInOpenSlip(reader.getId(), id));
                    model.addAttribute("openCopies", openCopies);
                    model.addAttribute("remainingQuota", remainingQuota);
                    model.addAttribute("maxBorrowAllowed", reader.getMaxBorrowAllowed());
                })
            );
        }
        return "user/book-detail";
    }
}
