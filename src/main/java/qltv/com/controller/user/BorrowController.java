package qltv.com.controller.user;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import qltv.com.entity.BorrowRecord;
import qltv.com.entity.User;
import qltv.com.service.BorrowService;
import qltv.com.service.ReaderService;
import qltv.com.service.UserService;
import qltv.com.support.Pagination;

@Controller
public class BorrowController {
    private final BorrowService borrowService;
    private final UserService userService;
    private final ReaderService readerService;

    public BorrowController(BorrowService borrowService,
                            UserService userService,
                            ReaderService readerService) {
        this.borrowService = borrowService;
        this.userService = userService;
        this.readerService = readerService;
    }

    /** US-03: Đăng ký mượn trực tuyến 1 cuốn sách. */
    @PostMapping("/user/borrow/{bookId}")
    public String requestBorrow(@PathVariable Long bookId,
                                Authentication auth,
                                RedirectAttributes ra) {
        User user = userService.findByUsername(auth.getName()).orElseThrow();
        try {
            BorrowRecord created = borrowService.requestBorrow(bookId, user.getId());
            ra.addFlashAttribute("success",
                "Đã đăng ký phiếu mượn " + created.getReceiptCode()
                + " cho sách '" + created.getBook().getTitle()
                + "'! Vui lòng chờ quản trị viên duyệt.");
            return "redirect:/user/my-borrows";
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/books/detail/" + bookId;
        }
    }

    @GetMapping("/user/my-borrows")
    public String myBorrows(Authentication auth,
                            Model model,
                            @RequestParam(defaultValue = "0") int page) {
        Pagination.addToModel(model, "borrows", Page.empty(
            PageRequest.of(0, Pagination.PAGE_SIZE)),
            "/user/my-borrows");
        userService.findByUsername(auth.getName()).ifPresent(user ->
            readerService.findByUserId(user.getId()).ifPresent(reader -> {
                Pagination.addToModel(model, "borrows", borrowService.findByReader(reader.getId(), page),
                    "/user/my-borrows");
                model.addAttribute("reader", reader);
                model.addAttribute("openCopies", borrowService.countOpenCopiesForReader(reader.getId()));
                model.addAttribute("dueAlerts", borrowService.findDueAlerts(reader.getId()));
            })
        );
        return "user/my-borrows";
    }

    /** US-04: Gia hạn sách tối đa 1 lần thêm 7 ngày. */
    @PostMapping("/user/renew/{id}")
    public String renewBorrow(@PathVariable Long id,
                              Authentication auth,
                              RedirectAttributes ra) {
        User user = userService.findByUsername(auth.getName()).orElseThrow();
        try {
            borrowService.renewBorrow(id, user.getId());
            ra.addFlashAttribute("success", "Gia hạn phiếu mượn thành công! Hạn trả đã được cộng thêm 7 ngày.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/user/my-borrows";
    }
}
