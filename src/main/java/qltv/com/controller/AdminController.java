package qltv.com.controller;
import qltv.com.service.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
@Controller public class AdminController {
    private final BookService books; private final ReaderService readers; private final BorrowService borrows;
    public AdminController(BookService books,ReaderService readers,BorrowService borrows) { this.books=books; this.readers=readers; this.borrows=borrows; }
    @GetMapping("/admin/dashboard") public String home(Model m) {
        m.addAttribute("totalBooks",books.count()); m.addAttribute("totalReaders",readers.findAll().size());
        m.addAttribute("pendingBorrows",borrows.countPending()); m.addAttribute("overdueCount",borrows.countOverdue());
        m.addAttribute("recentBorrows",borrows.findAll().stream().limit(5).toList()); return "admin/dashboard";
    }
}
