package qltv.com.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.net.URI;

@ControllerAdvice
public class UploadExceptionAdvice {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String handleMaxUploadSize(MaxUploadSizeExceededException ex,
                                      HttpServletRequest request,
                                      RedirectAttributes ra) {
        ra.addFlashAttribute("error", "Kích thước ảnh vượt quá giới hạn cho phép (tối đa 10MB)!");
        String referer = request.getHeader("Referer");
        if (referer != null && !referer.isBlank()) {
            try {
                URI uri = URI.create(referer);
                String path = uri.getPath();
                if (path != null && path.startsWith("/")) {
                    String query = uri.getQuery();
                    return "redirect:" + path + (query != null ? "?" + query : "");
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
        String requestUri = request.getRequestURI();
        if (requestUri != null && requestUri.startsWith("/admin/books")) {
            return "redirect:/admin/books";
        }
        if (requestUri != null && requestUri.startsWith("/user/profile")) {
            return "redirect:/user/profile";
        }
        return "redirect:/user/home";
    }
}
