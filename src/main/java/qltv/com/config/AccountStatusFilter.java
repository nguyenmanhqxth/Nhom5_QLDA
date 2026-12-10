package qltv.com.config;
import java.io.IOException;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.stereotype.Component;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import qltv.com.entity.User;
import qltv.com.repository.UserRepository;
@Component
public class AccountStatusFilter extends OncePerRequestFilter {
    private final UserRepository users;
    public AccountStatusFilter(UserRepository users){this.users=users;}
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain) throws ServletException,IOException {
        var auth=SecurityContextHolder.getContext().getAuthentication();
        if(auth!=null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)){
            var state=users.findAccountState(auth.getName()).orElse(null);
            boolean supported=state!=null && (state.getRole()==User.Role.ADMIN || state.getRole()==User.Role.USER);
            if(!supported || !state.getEnabled()){
                var session=request.getSession(false);if(session!=null)session.invalidate();
                SecurityContextHolder.clearContext();
                if(!supported)response.sendError(403,"Tài khoản không còn quyền truy cập.");
                else response.sendRedirect(request.getContextPath()+"/auth/login?disabled=true");
                return;
            }
        }
        chain.doFilter(request,response);
    }
}
