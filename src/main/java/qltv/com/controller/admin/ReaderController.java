package qltv.com.controller.admin;

import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;
import qltv.com.entity.BorrowRecord;
import qltv.com.entity.Reader;
import qltv.com.repository.BorrowRecordRepository;
import qltv.com.service.ReaderService;
import qltv.com.support.Pagination;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/admin/readers")
public class ReaderController {
    private static final List<BorrowRecord.BorrowStatus> LOAN_STATUSES = List.of(
        BorrowRecord.BorrowStatus.BORROWED
    );

    private final ReaderService readerService;
    private final BorrowRecordRepository borrowRecordRepository;

    public ReaderController(ReaderService readerService,
                            BorrowRecordRepository borrowRecordRepository) {
        this.readerService = readerService;
        this.borrowRecordRepository = borrowRecordRepository;
    }

    @GetMapping
    public String list(Model model,
                       @RequestParam(required = false) String search,
                       @RequestParam(defaultValue = "0") int page) {
        Page<Reader> readers = readerService.findPage(search, page);
        Pagination.addToModel(model, "readers", readers,
            UriComponentsBuilder.fromPath("/admin/readers")
                .queryParamIfPresent("search", Optional.ofNullable(search)));
        List<Long> readerIds = readers.getContent().stream().map(Reader::getId).toList();

        Map<Long, Long> borrowingCount = readerIds.isEmpty() ? Map.of() :
            borrowRecordRepository.countForReadersByStatuses(readerIds, LOAN_STATUSES)
                .stream().collect(Collectors.toMap(
                    BorrowRecordRepository.ReaderBorrowCount::getReaderId,
                    BorrowRecordRepository.ReaderBorrowCount::getTotal));

        model.addAttribute("borrowingCount", borrowingCount);
        model.addAttribute("search", search);
        return "admin/readers";
    }

    @GetMapping("/edit/{id}")
    public String edit(@PathVariable Long id, Model model) {
        model.addAttribute("reader", readerService.findById(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND)));
        return "admin/reader-form";
    }

    @PostMapping("/update/{id}")
    public String update(@PathVariable Long id,
                         @RequestParam String fullName,
                         @RequestParam String email,
                         @RequestParam(required = false) String phone,
                         @RequestParam(required = false) String address,
                         @RequestParam String readerCode,
                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate memberSince,
                         @RequestParam int maxBorrowAllowed,
                         RedirectAttributes ra) {
        try {
            readerService.update(id, fullName, email, phone, address, readerCode, memberSince, maxBorrowAllowed);
            ra.addFlashAttribute("success", "Đã cập nhật hồ sơ và thông tin thẻ độc giả.");
            return "redirect:/admin/readers";
        } catch (IllegalArgumentException ex) {
            ra.addFlashAttribute("error", ex.getMessage());
            return "redirect:/admin/readers/edit/" + id;
        }
    }

    @PostMapping("/toggle-status/{id}")
    public String toggleStatus(@PathVariable Long id, RedirectAttributes ra) {
        try {
            boolean enabled = readerService.toggleAccountStatus(id);
            ra.addFlashAttribute("success",
                enabled ? "Đã mở khóa tài khoản độc giả!" : "Đã khóa tài khoản độc giả!");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/readers";
    }
}
