package qltv.com.controller.user;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import qltv.com.form.RegistrationForm;
import qltv.com.service.UserService;
@Controller
public class AuthController {
    private final UserService users;
    public AuthController(UserService users){this.users=users;}
    @GetMapping("/") public String index(){return "redirect:/books/list";}
    @GetMapping("/auth/login") public String loginPage(){return "auth/login";}
    @GetMapping("/auth/register") public String registerPage(Model m){m.addAttribute("user",new RegistrationForm());return "auth/register";}
    @PostMapping("/auth/register") public String register(@Valid @ModelAttribute("user") RegistrationForm form,BindingResult result,Model m,RedirectAttributes ra){
        if(result.hasErrors()){
            m.addAttribute("error",result.getAllErrors().get(0).getDefaultMessage());form.setPassword(null);form.setConfirmPassword(null);return "auth/register";
        }
        try{users.registerUser(form);}
        catch(DataIntegrityViolationException ex){m.addAttribute("error","Tên đăng nhập hoặc email đã tồn tại.");form.setPassword(null);form.setConfirmPassword(null);return "auth/register";}
        catch(IllegalArgumentException ex){m.addAttribute("error",ex.getMessage());form.setPassword(null);form.setConfirmPassword(null);return "auth/register";}
        ra.addFlashAttribute("success","Đăng ký thành công! Vui lòng đăng nhập.");return "redirect:/auth/login";
    }
    @GetMapping("/auth/redirect") public String redirect(Authentication auth,HttpSession session){
        users.findByUsername(auth.getName()).ifPresent(u -> {
            if(u.getAvatar()!=null && !u.getAvatar().isBlank())session.setAttribute("userAvatar",u.getAvatar());else session.removeAttribute("userAvatar");
        });
        boolean admin=auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return admin?"redirect:/admin/books":"redirect:/user/home";
    }
}
