package qltv.com.service;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import qltv.com.entity.Reader;
import qltv.com.entity.User;
import qltv.com.repository.ReaderRepository;
import qltv.com.repository.UserRepository;
import qltv.com.support.Pagination;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
public class ReaderService {
    private final ReaderRepository readerRepository;
    private final UserRepository userRepository;
    private final UserService userService;

    public ReaderService(ReaderRepository readerRepository,
                         UserRepository userRepository,
                         UserService userService) {
        this.readerRepository = readerRepository;
        this.userRepository = userRepository;
        this.userService = userService;
    }

    public List<Reader> findAll() { return readerRepository.findAll(); }

    public Page<Reader> findPage(int page) {
        return findPage(null, page);
    }

    public Page<Reader> findPage(String search, int page) {
        if (search == null || search.isBlank()) {
            return Pagination.load(page, Pagination.NEWEST_FIRST, readerRepository::findAll);
        }
        String keyword = search.trim();
        return Pagination.load(page, Pagination.NEWEST_FIRST,
            pageable -> readerRepository.searchReaders(keyword, pageable));
    }

    public Optional<Reader> findById(Long id) { return readerRepository.findById(id); }

    public Optional<Reader> findByUserId(Long userId) {
        return readerRepository.findByUserId(userId);
    }

    public Reader save(Reader reader) { return readerRepository.save(reader); }

    @Transactional
    public boolean toggleAccountStatus(Long id) {
        Reader reader = readerRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("Không tìm thấy độc giả!"));
        User user = reader.getUser();
        user.setEnabled(!user.isEnabled());
        userRepository.save(user);
        return user.isEnabled();
    }

    @Transactional
    public Reader update(Long id, String fullName, String email, String phone, String address,
                         String readerCode, LocalDate memberSince, int maxBorrowAllowed) {
        Reader r = readerRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy độc giả."));
        if (r.getUser().getRole() != User.Role.USER) {
            throw new IllegalArgumentException("Tài khoản không phải độc giả.");
        }
        if (readerCode == null || readerCode.isBlank() || readerCode.trim().length() > 50) {
            throw new IllegalArgumentException("Mã thẻ phải có 1–50 ký tự.");
        }
        if (memberSince == null || maxBorrowAllowed < 1) {
            throw new IllegalArgumentException("Ngày cấp thẻ hoặc giới hạn mượn không hợp lệ.");
        }
        readerRepository.findByReaderCodeIgnoreCase(readerCode.trim())
            .filter(other -> !other.getId().equals(id))
            .ifPresent(other -> { throw new IllegalArgumentException("Mã thẻ đã được sử dụng."); });
        userService.updateProfile(r.getUser(), fullName, email, phone, address);
        r.setReaderCode(readerCode.trim());
        r.setMemberSince(memberSince);
        r.setMaxBorrowAllowed(maxBorrowAllowed);
        return r;
    }

    public long count() { return readerRepository.count(); }
}
