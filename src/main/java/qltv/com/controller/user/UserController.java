package qltv.com.controller.user;

import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import qltv.com.entity.BorrowRecord;
import qltv.com.entity.User;
import qltv.com.repository.BorrowRecordRepository;
import qltv.com.service.BorrowService;
import qltv.com.service.ReaderService;
import qltv.com.service.UserService;

@Controller
@RequestMapping("/user")
public class UserController {
    private final UserService userService;
    private final ReaderService readerService;
    private final BorrowService borrowService;
    private final BorrowRecordRepository borrowRecordRepository;

    public UserController(UserService userService,
                          ReaderService readerService,
                          BorrowService borrowService,
                          BorrowRecordRepository borrowRecordRepository) {
        this.userService = userService;
        this.readerService = readerService;
        this.borrowService = borrowService;
        this.borrowRecordRepository = borrowRecordRepository;
    }

    @GetMapping("/profile")
    public String profile(Authentication auth, HttpSession session, Model model) {
        User user = userService.findByUsername(auth.getName()).orElseThrow();
        syncAvatarSession(session, user);
        model.addAttribute("user", user);
        readerService.findByUserId(user.getId()).ifPresent(reader -> {
            model.addAttribute("reader", reader);
            model.addAttribute("dueAlerts", borrowService.findDueAlerts(reader.getId()));
            long dangMuon = borrowService.countActiveLoanCopiesForReader(reader.getId());
            long openCopies = borrowService.countOpenCopiesForReader(reader.getId());
            long quaHanCount = borrowService.countOverdueForReader(reader.getId());
            long choThanhToan = borrowRecordRepository.countByReaderIdAndStatus(
                reader.getId(), BorrowRecord.BorrowStatus.CONFIRMED);
            long daTraCount = borrowRecordRepository.countByReaderIdAndStatus(
                reader.getId(), BorrowRecord.BorrowStatus.RETURNED);
            long tongMuon = borrowRecordRepository.countByReaderId(reader.getId());
            model.addAttribute("dangMuon", dangMuon);
            model.addAttribute("openCopies", openCopies);
            model.addAttribute("quaHanCount", quaHanCount);
            model.addAttribute("choThanhToan", choThanhToan);
            model.addAttribute("daTraCount", daTraCount);
            model.addAttribute("tongMuon", tongMuon);
        });
        return "user/profile";
    }

    @PostMapping("/profile/update")
    public String updateProfile(Authentication auth,
                                HttpSession session,
                                @RequestParam String fullName,
                                @RequestParam String email,
                                @RequestParam(required = false) String phone,
                                @RequestParam(required = false) String address,
                                @RequestParam(name = "avatarFile", required = false) MultipartFile avatarFile,
                                @RequestParam(name = "removeAvatar", defaultValue = "false") boolean removeAvatar,
                                RedirectAttributes ra) {
        User user = userService.findByUsername(auth.getName()).orElseThrow();
        try {
            User updated = userService.updateProfile(user, fullName, email, phone, address, avatarFile, removeAvatar);
            syncAvatarSession(session, updated);
            ra.addFlashAttribute("success", "Cập nhật thông tin cá nhân thành công!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/user/profile";
    }

    @PostMapping("/profile/avatar")
    public String updateAvatar(Authentication auth,
                               HttpSession session,
                               @RequestParam("avatarFile") MultipartFile avatarFile,
                               RedirectAttributes ra) {
        User user = userService.findByUsername(auth.getName()).orElseThrow();
        try {
            User updated = userService.updateAvatar(user, avatarFile);
            syncAvatarSession(session, updated);
            ra.addFlashAttribute("success", "Cập nhật ảnh đại diện thành công!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/user/profile";
    }

    @PostMapping("/profile/avatar/delete")
    public String deleteAvatar(Authentication auth,
                               HttpSession session,
                               RedirectAttributes ra) {
        User user = userService.findByUsername(auth.getName()).orElseThrow();
        try {
            User updated = userService.removeAvatar(user);
            syncAvatarSession(session, updated);
            ra.addFlashAttribute("success", "Đã xóa ảnh đại diện!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/user/profile";
    }

    private void syncAvatarSession(HttpSession session, User user) {
        if (session == null) {
            return;
        }
        if (user.getAvatar() != null && !user.getAvatar().isBlank()) {
            session.setAttribute("userAvatar", user.getAvatar());
        } else {
            session.removeAttribute("userAvatar");
        }
    }

    @PostMapping("/profile/change-password")
    public String changePassword(Authentication auth,
                                 @RequestParam String currentPassword,
                                 @RequestParam String newPassword,
                                 @RequestParam String confirmPassword,
                                 RedirectAttributes ra) {
        User user = userService.findByUsername(auth.getName()).orElseThrow();
        try {
            userService.changePassword(user, currentPassword, newPassword, confirmPassword);
            ra.addFlashAttribute("success", "Đổi mật khẩu thành công!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/user/profile";
    }
}
