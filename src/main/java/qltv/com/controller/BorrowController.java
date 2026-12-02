package qltv.com.controller;
import qltv.com.entity.*;
import qltv.com.service.*;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.util.*;
@Controller public class BorrowController {
    private final BorrowService borrows; private final UserService users; private final ReaderService readers; private final BookService books;
    public BorrowController(BorrowService borrows,UserService users,ReaderService readers,BookService books) {
        this.borrows=borrows; this.users=users; this.readers=readers; this.books=books;
    }
    private Long userId(Authentication auth) { return users.findByUsername(auth.getName()).orElseThrow().getId(); }
    @GetMapping("/admin/borrows") public String list(@RequestParam(defaultValue="") String status,@RequestParam(defaultValue="") String search,Model m) {
        String q=search.trim().toLowerCase(Locale.ROOT);
        m.addAttribute("borrows",borrows.findAll().stream().filter(b -> status.isBlank() || b.getDisplayStatus().equals(status))
            .filter(b -> (b.getReceiptCode()+" "+b.getReader().getUser().getFullName()+" "+b.getReader().getUser().getPhone()).toLowerCase(Locale.ROOT).contains(q)).toList());
        m.addAttribute("status",status); m.addAttribute("search",search); return "admin/borrows";
    }
    @GetMapping("/user/borrow/new") public String requestForm(Model m) { m.addAttribute("books",books.findAvailable()); return "user/borrow-form"; }
    @PostMapping("/user/borrow") public String requestMany(@RequestParam List<Long> bookId,@RequestParam List<Integer> quantity,Authentication auth,RedirectAttributes ra) {
        try {
            if (bookId.size()!=quantity.size()) throw new IllegalArgumentException("Danh sách sách và số lượng không khớp.");
            Map<Long,Integer> selected=new LinkedHashMap<>();
            for (int i=0;i<bookId.size();i++) {
                int count=quantity.get(i);
                if (count<0) throw new IllegalArgumentException("Số lượng không được âm.");
                if (count==0) continue;
                if (selected.putIfAbsent(bookId.get(i),count)!=null) throw new IllegalArgumentException("Sách bị trùng trong phiếu.");
            }
            borrows.requestBorrow(selected,userId(auth)); ra.addFlashAttribute("success","Đã gửi yêu cầu mượn."); return "redirect:/user/my-borrows";
        } catch (IllegalArgumentException e) { ra.addFlashAttribute("error",e.getMessage()); return "redirect:/user/borrow/new"; }
    }
    @PostMapping("/user/borrow/{bookId}") public String requestOne(@PathVariable Long bookId,@RequestParam(defaultValue="1") int quantity,Authentication auth,RedirectAttributes ra) {
        try { borrows.requestBorrow(Map.of(bookId,quantity),userId(auth)); ra.addFlashAttribute("success","Đã gửi yêu cầu mượn."); }
        catch (IllegalArgumentException e) { ra.addFlashAttribute("error",e.getMessage()); }
        return "redirect:/books/detail/"+bookId;
    }
    @PostMapping("/admin/borrows/approve/{id}") public String approve(@PathVariable Long id,Authentication auth,RedirectAttributes ra) {
        return action(() -> borrows.approveBorrow(id,userId(auth)),"Đã duyệt phiếu.",ra,"/admin/borrows");
    }
    @PostMapping("/admin/borrows/reject/{id}") public String reject(@PathVariable Long id,@RequestParam String reason,RedirectAttributes ra) {
        return action(() -> borrows.rejectBorrow(id,reason),"Đã từ chối phiếu.",ra,"/admin/borrows");
    }
    @PostMapping("/admin/borrows/confirm-payment/{id}") public String deliver(@PathVariable Long id,Authentication auth,RedirectAttributes ra) {
        return action(() -> borrows.confirmPayment(id,userId(auth)),"Đã nhận phí và giao toàn bộ sách.",ra,"/admin/borrows");
    }
    @PostMapping("/admin/borrows/return/{id}") public String returnBook(@PathVariable Long id,RedirectAttributes ra) {
        return action(() -> borrows.returnBook(id),"Đã nhận trả toàn bộ sách và tính phí phạt (nếu có).",ra,"/admin/borrows");
    }
    @PostMapping("/user/renew/{id}") public String renew(@PathVariable Long id,Authentication auth,RedirectAttributes ra) {
        return action(() -> borrows.renewBorrow(id,userId(auth)),"Đã gia hạn toàn phiếu thêm 7 ngày.",ra,"/user/my-borrows");
    }
    private String action(Runnable action,String message,RedirectAttributes ra,String path) {
        try { action.run(); ra.addFlashAttribute("success",message); }
        catch (IllegalArgumentException e) { ra.addFlashAttribute("error",e.getMessage()); }
        return "redirect:"+path;
    }
    @GetMapping("/user/my-borrows") public String mine(Authentication auth,Model m) {
        Reader reader=readers.findByUserId(userId(auth)).orElseThrow();
        m.addAttribute("borrows",borrows.findByReader(reader.getId())); return "user/my-borrows";
    }
    @GetMapping("/admin/borrows/receipt/{id}") public String adminReceipt(@PathVariable Long id,Model m) {
        m.addAttribute("borrow",borrows.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND))); return "admin/receipt";
    }
    @GetMapping("/user/receipt/{id}") public String receipt(@PathVariable Long id,Authentication auth,Model m) {
        BorrowRecord r=borrows.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!r.getReader().getUser().getUsername().equals(auth.getName())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        m.addAttribute("borrow",r); return "user/receipt";
    }
}
