package qltv.com.form;
import jakarta.validation.constraints.*;
public class RegistrationForm {
    @NotBlank(message="Vui lòng nhập họ và tên.") @Size(max=255)
    private String fullName;
    @NotBlank(message="Vui lòng nhập tên đăng nhập.")
    @Pattern(regexp="[^\\s]{3,50}",message="Tên đăng nhập phải có 3–50 ký tự và không chứa khoảng trắng.")
    private String username;
    @NotBlank(message="Vui lòng nhập email.") @Email(message="Email không hợp lệ.") @Size(max=255)
    private String email;
    @NotBlank(message="Vui lòng nhập mật khẩu.") @Size(min=6,max=72,message="Mật khẩu phải có 6–72 ký tự.")
    private String password;
    @NotBlank(message="Vui lòng xác nhận mật khẩu.")
    private String confirmPassword;
    @NotBlank(message="Vui lòng nhập số điện thoại.")
    @Pattern(regexp="[+0-9() .-]{8,20}",message="Số điện thoại không hợp lệ.")
    private String phone;
    @Size(max=255) private String address;
    @AssertTrue(message="Xác nhận mật khẩu không khớp.")
    public boolean isPasswordConfirmed(){return password!=null && password.equals(confirmPassword);}
    public String getFullName(){return fullName;} public void setFullName(String v){fullName=v;}
    public String getUsername(){return username;} public void setUsername(String v){username=v;}
    public String getEmail(){return email;} public void setEmail(String v){email=v;}
    public String getPassword(){return password;} public void setPassword(String v){password=v;}
    public String getConfirmPassword(){return confirmPassword;} public void setConfirmPassword(String v){confirmPassword=v;}
    public String getPhone(){return phone;} public void setPhone(String v){phone=v;}
    public String getAddress(){return address;} public void setAddress(String v){address=v;}
}
