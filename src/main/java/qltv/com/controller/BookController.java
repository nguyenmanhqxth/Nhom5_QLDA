package qltv.com.controller;
import qltv.com.entity.Book;
import qltv.com.repository.CategoryRepository;
import qltv.com.service.BookService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
@Controller public class BookController {
    private final BookService books; private final CategoryRepository categories;
    public BookController(BookService books,CategoryRepository categories) { this.books=books; this.categories=categories; }
    @GetMapping("/admin/books") public String adminBooks(@RequestParam(defaultValue="") String search,Model m) {
        m.addAttribute("books",search.isBlank()?books.findAll():books.searchByTitle(search)); m.addAttribute("search",search); return "admin/books";
    }
    @GetMapping({"/admin/books/new","/admin/books/edit/{id}"}) public String form(@PathVariable(required=false) Long id,Model m) {
        m.addAttribute("book",id==null?new Book():books.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        m.addAttribute("categories",categories.findAll()); return "admin/book-form";
    }
    @PostMapping("/admin/books/save") public String save(@ModelAttribute Book book,@RequestParam(required=false) Long categoryId,RedirectAttributes ra) {
        try { books.save(book,categoryId); ra.addFlashAttribute("success","Đã lưu sách."); }
        catch (IllegalArgumentException e) { ra.addFlashAttribute("error",e.getMessage()); }
        return "redirect:/admin/books";
    }
    @PostMapping("/admin/books/delete/{id}") public String delete(@PathVariable Long id,RedirectAttributes ra) {
        try { books.delete(id); ra.addFlashAttribute("success","Đã xóa sách."); }
        catch (IllegalArgumentException e) { ra.addFlashAttribute("error",e.getMessage()); }
        return "redirect:/admin/books";
    }
    @GetMapping("/user/home") public String home(Model m) {
        m.addAttribute("books",books.findLatest6()); m.addAttribute("categories",categories.findAll());
        m.addAttribute("totalBooks",books.count()); return "user/home";
    }
    @GetMapping("/books/list") public String list(@RequestParam(required=false) String search,@RequestParam(required=false) Long categoryId,
        @RequestParam(required=false) String sort,@RequestParam(defaultValue="false") boolean availableOnly,Model m) {
        m.addAttribute("books",books.findWithFilters(search,categoryId,sort,availableOnly));
        m.addAttribute("categories",categories.findAll()); m.addAttribute("search",search); m.addAttribute("selectedCategory",categoryId);
        m.addAttribute("sort",sort); m.addAttribute("availableOnly",availableOnly); return "user/book-list";
    }
    @GetMapping("/books/detail/{id}") public String detail(@PathVariable Long id,Model m) {
        m.addAttribute("book",books.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND))); return "user/book-detail";
    }
}
