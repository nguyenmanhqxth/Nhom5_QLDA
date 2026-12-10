package qltv.com.config;
import org.springframework.context.annotation.*;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
@Configuration
public class SecurityConfig {
    @Bean public PasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder();}
    @Bean public FilterRegistrationBean<AccountStatusFilter> accountStatusRegistration(AccountStatusFilter filter){
        var registration=new FilterRegistrationBean<>(filter);registration.setEnabled(false);return registration;
    }
    @Bean public SecurityFilterChain filterChain(HttpSecurity http,AccountStatusFilter filter) throws Exception{
        http.authorizeHttpRequests(auth -> auth
            .dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ERROR).permitAll()
            .requestMatchers("/admin/staff/**","/user/review/**","/reviews/**").denyAll()
            .requestMatchers("/","/user/home","/auth/**","/css/**","/js/**","/images/**","/media/**","/books/list","/books/detail/**").permitAll()
            .requestMatchers("/admin/**").hasRole("ADMIN")
            .requestMatchers("/user/profile/**").hasAnyRole("ADMIN","USER")
            .requestMatchers("/user/**").hasRole("USER").anyRequest().denyAll())
            .formLogin(form -> form.loginPage("/auth/login").loginProcessingUrl("/auth/login")
                .defaultSuccessUrl("/auth/redirect",true).failureUrl("/auth/login?error=true").permitAll())
            .logout(logout -> logout.logoutUrl("/auth/logout").logoutSuccessUrl("/auth/login?logout=true")
                .invalidateHttpSession(true).clearAuthentication(true));
        http.addFilterAfter(filter,AnonymousAuthenticationFilter.class);
        return http.build();
    }
}
