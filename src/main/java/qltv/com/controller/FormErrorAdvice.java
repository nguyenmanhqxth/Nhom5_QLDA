package qltv.com.controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import jakarta.servlet.http.HttpServletRequest;
@ControllerAdvice public class FormErrorAdvice {
    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    public String constraint(HttpServletRequest req,RedirectAttributes ra) {
        ra.addFlashAttribute("error","Dữ liệu trùng hoặc đang được sử dụng; vui lòng kiểm tra lại.");
        String path=req.getRequestURI();
        return path.startsWith("/admin/categories") ? "redirect:/admin/categories" : path.startsWith("/admin/readers") ? "redirect:/admin/readers" : "redirect:/admin/books";
    }
    @ExceptionHandler(org.springframework.dao.PessimisticLockingFailureException.class)
    public String busy(HttpServletRequest req,RedirectAttributes ra) {
        ra.addFlashAttribute("error","Dữ liệu đang được xử lý, vui lòng thử lại.");
        return req.getRequestURI().startsWith("/admin") ? "redirect:/admin/borrows" : "redirect:/user/my-borrows";
    }
}
