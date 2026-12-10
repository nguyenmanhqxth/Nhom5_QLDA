package qltv.com.controller.admin;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;
import qltv.com.entity.User;
import qltv.com.service.BorrowService;
import qltv.com.service.UserService;
import qltv.com.support.Pagination;

import java.util.Optional;

@Controller
public class AdminBorrowController {
    private final BorrowService borrowService;
    private final UserService userService;

    public AdminBorrowController(BorrowService borrowService, UserService userService) {
        this.borrowService = borrowService;
        this.userService = userService;
    }

    @GetMapping("/admin/borrows")
    public String adminBorrows(Model model,
                               @RequestParam(required = false) String status,
                               @RequestParam(required = false) String search,
                               @RequestParam(defaultValue = "0") int page) {
        Pagination.addToModel(model, "borrows", borrowService.findPage(status, search, page),
            UriComponentsBuilder.fromPath("/admin/borrows")
                .queryParamIfPresent("status", Optional.ofNullable(status))
                .queryParamIfPresent("search", Optional.ofNullable(search)));
        model.addAttribute("status", status);
        model.addAttribute("search", search);
        model.addAttribute("pendingCount", borrowService.countPending());
        return "admin/borrows";
    }

    @PostMapping("/admin/borrows/approve/{id}")
    public String approve(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            Long staffId = userService.findByUsername(auth.getName()).map(User::getId).orElse(null);
            borrowService.approveBorrow(id, staffId);
            ra.addFlashAttribute("success", "Đã duyệt yêu cầu mượn sách!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/borrows";
    }

    @PostMapping("/admin/borrows/confirm-payment/{id}")
    public String confirmPayment(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            Long staffId = userService.findByUsername(auth.getName()).map(User::getId).orElse(null);
            borrowService.confirmPayment(id, staffId);
            ra.addFlashAttribute("success", "Đã xác nhận thu phí và bàn giao sách cho độc giả!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/borrows";
    }

    @PostMapping("/admin/borrows/return/{id}")
    public String returnBook(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        try {
            Long staffId = userService.findByUsername(auth.getName()).map(User::getId).orElse(null);
            borrowService.returnBook(id, staffId);
            ra.addFlashAttribute("success", "Đã ghi nhận trả sách và hoàn 1 bản sao vào kho!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/borrows";
    }

    @PostMapping("/admin/borrows/reject/{id}")
    public String reject(@PathVariable Long id,
                         Authentication auth,
                         @RequestParam(required = false) String reason,
                         RedirectAttributes ra) {
        try {
            Long staffId = userService.findByUsername(auth.getName()).map(User::getId).orElse(null);
            borrowService.rejectBorrow(id, staffId, reason);
            ra.addFlashAttribute("warning", "Đã từ chối phiếu mượn và lưu lý do.");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/borrows";
    }
}
