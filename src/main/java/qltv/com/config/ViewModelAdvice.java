package qltv.com.config;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class ViewModelAdvice {
    private final Clock clock;

    public ViewModelAdvice(Clock clock) {
        this.clock = clock;
    }

    @ModelAttribute
    public void prepareCsrfToken(HttpServletRequest request) {
        // Resolve Spring Security's deferred token before a large template flushes.
        // Creating the session during rendering can be too late to send its cookie.
        if (request.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken token) {
            token.getToken();
        }
    }

    @ModelAttribute("today")
    public LocalDate today() {
        return LocalDate.now(clock);
    }
}
