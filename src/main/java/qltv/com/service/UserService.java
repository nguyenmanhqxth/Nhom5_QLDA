package qltv.com.service;
import java.time.*;
import java.util.*;
import jakarta.validation.Validator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import qltv.com.entity.*;
import qltv.com.form.RegistrationForm;
import qltv.com.repository.*;
@Service
public class UserService {
    private final UserRepository users; private final ReaderRepository readers;
    private final PasswordEncoder encoder; private final R2StorageService storage;
    private final Validator validator; private final Clock clock;
    public UserService(UserRepository users,ReaderRepository readers,PasswordEncoder encoder,R2StorageService storage,Validator validator,Clock clock){
        this.users=users;this.readers=readers;this.encoder=encoder;this.storage=storage;this.validator=validator;this.clock=clock;
    }
    public Optional<User> findById(Long id){return users.findById(id);}
    public Optional<User> findByUsername(String name){return users.findByUsername(name);}
    public boolean existsByUsername(String name){return users.existsByUsernameIgnoreCase(name);}
    public boolean existsByEmail(String email){return users.existsByEmailIgnoreCase(email);}
    @Transactional public User registerUser(RegistrationForm form){
        var errors=validator.validate(form);
        if(!errors.isEmpty())throw new IllegalArgumentException(errors.iterator().next().getMessage());
        String name=form.getUsername().trim(),email=form.getEmail().trim();
        if(users.existsByUsernameIgnoreCase(name))throw new IllegalArgumentException("Tên đăng nhập đã tồn tại.");
        if(users.existsByEmailIgnoreCase(email))throw new IllegalArgumentException("Email đã được sử dụng.");
        User u=new User();u.setUsername(name);u.setFullName(form.getFullName().trim());u.setEmail(email);
        u.setPhone(form.getPhone().trim());u.setAddress(trim(form.getAddress()));u.setPassword(encoder.encode(form.getPassword()));
        u.setRole(User.Role.USER);u.setEnabled(true);users.saveAndFlush(u);
        readers.save(new Reader(u,"DG"+String.format("%05d",u.getId()),LocalDate.now(clock)));return u;
    }
    public User saveUser(User u){
        if(u.getPassword()!=null && !u.getPassword().matches("^\\$2[aby]\\$.*"))u.setPassword(encoder.encode(u.getPassword()));
        return users.save(u);
    }
    @Transactional public User updateProfile(User u,String name,String email,String phone,String address){return updateProfile(u,name,email,phone,address,null,false);}
    @Transactional public User updateProfile(User u,String name,String email,String phone,String address,MultipartFile avatar,boolean remove){
        if(name==null || name.isBlank() || name.length()>255)throw new IllegalArgumentException("Họ và tên không hợp lệ.");
        String normalized=trim(email);
        if(!validator.validateValue(RegistrationForm.class,"email",normalized).isEmpty())throw new IllegalArgumentException("Email không hợp lệ.");
        if((phone!=null && phone.length()>20)||(address!=null && address.length()>255))throw new IllegalArgumentException("Số điện thoại hoặc địa chỉ quá dài.");
        users.findByEmailIgnoreCase(normalized).filter(other -> !other.getId().equals(u.getId())).ifPresent(other -> {throw new IllegalArgumentException("Email đã được sử dụng.");});
        String old=u.getAvatar();
        if(avatar!=null && !avatar.isEmpty())u.setAvatar(storage.uploadAvatar(avatar));else if(remove)u.setAvatar(null);
        u.setFullName(name.trim());u.setEmail(normalized);u.setPhone(trim(phone));u.setAddress(trim(address));User saved=users.save(u);
        if(old!=null && !old.equals(saved.getAvatar()))storage.deleteIfManaged(old);return saved;
    }
    @Transactional public User updateAvatar(User u,MultipartFile file){
        String old=u.getAvatar();u.setAvatar(storage.uploadAvatar(file));User saved=users.save(u);
        if(old!=null && !old.equals(saved.getAvatar()))storage.deleteIfManaged(old);return saved;
    }
    @Transactional public User removeAvatar(User u){
        String old=u.getAvatar();u.setAvatar(null);User saved=users.save(u);if(old!=null)storage.deleteIfManaged(old);return saved;
    }
    @Transactional public void changePassword(User u,String current,String next,String confirmation){
        if(current==null || !encoder.matches(current,u.getPassword()))throw new IllegalArgumentException("Mật khẩu hiện tại không chính xác.");
        if(next==null || next.length()<6 || next.length()>72)throw new IllegalArgumentException("Mật khẩu phải có 6–72 ký tự.");
        if(!next.equals(confirmation))throw new IllegalArgumentException("Xác nhận mật khẩu không khớp.");
        u.setPassword(encoder.encode(next));users.save(u);
    }
    private String trim(String value){return value==null?null:value.trim();}
}
