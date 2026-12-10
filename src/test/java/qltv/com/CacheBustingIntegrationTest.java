package qltv.com;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.security.test.context.support.WithSecurityContextTestExecutionListener;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.jdbc.SqlScriptsTestExecutionListener;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.test.context.support.DirtiesContextBeforeModesTestExecutionListener;
import org.springframework.test.context.support.DirtiesContextTestExecutionListener;
import org.springframework.test.context.transaction.TransactionalTestExecutionListener;
import org.springframework.test.context.web.ServletTestExecutionListener;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.servlet.resource.ContentVersionStrategy;
import qltv.com.entity.Book;
import qltv.com.entity.Category;
import qltv.com.entity.User;
import qltv.com.form.RegistrationForm;
import qltv.com.repository.BookRepository;
import qltv.com.repository.BorrowRecordRepository;
import qltv.com.repository.CategoryRepository;
import qltv.com.repository.ReaderRepository;
import qltv.com.repository.UserRepository;
import qltv.com.service.BookService;
import qltv.com.service.UserService;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestExecutionListeners(
    listeners = {
        ServletTestExecutionListener.class,
        DirtiesContextBeforeModesTestExecutionListener.class,
        DependencyInjectionTestExecutionListener.class,
        DirtiesContextTestExecutionListener.class,
        TransactionalTestExecutionListener.class,
        SqlScriptsTestExecutionListener.class,
        WithSecurityContextTestExecutionListener.class
    },
    mergeMode = TestExecutionListeners.MergeMode.REPLACE_DEFAULTS
)
@Timeout(30)
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:qltv_cache_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class CacheBustingIntegrationTest {

    private static final String DYNAMIC_NO_STORE = "no-cache, no-store, max-age=0, must-revalidate";

    private static final Pattern TOKENS_CSS_HASH = Pattern.compile("/css/tokens-[0-9a-f]{32}\\.css");
    private static final Pattern USER_CSS_HASH = Pattern.compile("/css/user-[0-9a-f]{32}\\.css");
    private static final Pattern ADMIN_CSS_HASH = Pattern.compile("/css/admin-[0-9a-f]{32}\\.css");
    private static final Pattern MAIN_JS_HASH = Pattern.compile("/js/main-[0-9a-f]{32}\\.js");
    private static final Pattern BOOK_SVG_HASH = Pattern.compile("/images/books/book-001-[0-9a-f]{32}\\.svg");

    @Autowired private MockMvc mockMvc;
    @Autowired private UserService userService;
    @Autowired private BookService bookService;
    @Autowired private UserRepository userRepository;
    @Autowired private ReaderRepository readerRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private BookRepository bookRepository;
    @Autowired private BorrowRecordRepository borrowRecordRepository;

    private Book staticCoverBook;
    private Book r2CoverBook;

    @BeforeEach
    void setUp() {
        borrowRecordRepository.deleteAll();
        bookRepository.deleteAll();
        categoryRepository.deleteAll();
        readerRepository.deleteAll();
        userRepository.findAll().stream()
            .filter(u -> !"admin".equals(u.getUsername()))
            .forEach(userRepository::delete);

        userRepository.findByUsername("admin").orElseGet(() -> {
            User u = new User();
            u.setUsername("admin");
            u.setEmail("admin@gmail.com");
            u.setPassword("admin123");
            u.setFullName("Admin Library");
            u.setRole(User.Role.ADMIN);
            u.setEnabled(true);
            return userService.saveUser(u);
        });

        RegistrationForm form = new RegistrationForm();
        form.setFullName("Doc Gia Cache Test");
        form.setUsername("docgiacache");
        form.setEmail("docgiacache@gmail.com");
        form.setPhone("0912345679");
        form.setAddress("Ha Noi");
        form.setPassword("123456");
        form.setConfirmPassword("123456");
        userService.registerUser(form);

        Category cat = new Category();
        cat.setName("Khoa hoc may tinh");
        cat.setDescription("Sach KHMT");
        cat = categoryRepository.save(cat);

        Book b1 = new Book();
        b1.setTitle("Static SVG Cover Book");
        b1.setAuthor("Author One");
        b1.setTotalCopies(3);
        b1.setAvailableCopies(3);
        b1.setBorrowFee(new BigDecimal("15000.00"));
        b1.setPrice(100000);
        b1.setCoverImage("/images/books/book-001.svg");
        staticCoverBook = bookService.save(b1, cat.getId());

        Book b2 = new Book();
        b2.setTitle("Cloudflare R2 Cover Book");
        b2.setAuthor("Author Two");
        b2.setTotalCopies(2);
        b2.setAvailableCopies(2);
        b2.setBorrowFee(new BigDecimal("20000.00"));
        b2.setPrice(120000);
        b2.setCoverImage("https://pub-308b4cee10944d2e8c584d1c4b8969d3.r2.dev/books/r2-sample.jpg");
        r2CoverBook = bookService.save(b2, cat.getId());
    }

    @Test
    void publicAndReaderPages_emitNoStoreCacheControl_and_contentHashedStaticUrls() throws Exception {
        String bookListHtml = mockMvc.perform(get("/books/list"))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, DYNAMIC_NO_STORE))
            .andReturn()
            .getResponse()
            .getContentAsString(StandardCharsets.UTF_8);

        String tokensCssUrl = extractFirstMatch(TOKENS_CSS_HASH, bookListHtml);
        String userCssUrl = extractFirstMatch(USER_CSS_HASH, bookListHtml);
        String mainJsUrl = extractFirstMatch(MAIN_JS_HASH, bookListHtml);
        String bookSvgUrl = extractFirstMatch(BOOK_SVG_HASH, bookListHtml);

        assertThat(bookListHtml).doesNotContain("href=\"/css/tokens.css\"");
        assertThat(bookListHtml).doesNotContain("href=\"/css/user.css\"");
        assertThat(bookListHtml).doesNotContain("src=\"/js/main.js\"");
        assertThat(bookListHtml).contains(r2CoverBook.getCoverImage());

        for (String publicUrl : List.of("/user/home", "/books/detail/" + staticCoverBook.getId(), "/auth/login", "/auth/register")) {
            String html = mockMvc.perform(get(publicUrl))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, DYNAMIC_NO_STORE))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
            assertThat(html).contains(tokensCssUrl, userCssUrl, mainJsUrl);
        }

        for (String readerUrl : List.of("/user/my-borrows", "/user/profile")) {
            String html = mockMvc.perform(get(readerUrl).with(user("docgiacache").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, DYNAMIC_NO_STORE))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
            assertThat(html).contains(tokensCssUrl, userCssUrl, mainJsUrl);
        }

        verifyHashedStaticResourceCachingAndRevalidation(tokensCssUrl);
        verifyHashedStaticResourceCachingAndRevalidation(userCssUrl);
        verifyHashedStaticResourceCachingAndRevalidation(mainJsUrl);
        verifyHashedStaticResourceCachingAndRevalidation(bookSvgUrl);
    }

    @Test
    void adminPages_emitNoStoreCacheControl_and_hashAdminCssWithoutLegacyQueryParam() throws Exception {
        List<String> adminUrls = List.of(
            "/admin/books",
            "/admin/books/new",
            "/admin/books/edit/" + staticCoverBook.getId(),
            "/admin/borrows",
            "/admin/categories",
            "/admin/readers",
            "/admin/statistics"
        );

        String adminCssUrl = null;
        for (String url : adminUrls) {
            String html = mockMvc.perform(get(url).with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, DYNAMIC_NO_STORE))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

            assertThat(html).doesNotContain("20261209-logout-fixed");
            assertThat(html).doesNotContain("href=\"/css/admin.css\"");
            String matchedAdminCss = extractFirstMatch(ADMIN_CSS_HASH, html);
            if (adminCssUrl == null) {
                adminCssUrl = matchedAdminCss;
            } else {
                assertThat(matchedAdminCss).isEqualTo(adminCssUrl);
            }
            assertThat(TOKENS_CSS_HASH.matcher(html).find()).isTrue();
            assertThat(MAIN_JS_HASH.matcher(html).find()).isTrue();
        }

        // Verify book edit form keeps raw DB path in hidden field while preview image uses hashed path
        String editHtml = mockMvc.perform(get("/admin/books/edit/" + staticCoverBook.getId())
                .with(user("admin").roles("ADMIN")))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
        assertThat(editHtml).contains("value=\"/images/books/book-001.svg\"");
        assertThat(BOOK_SVG_HASH.matcher(editHtml).find()).isTrue();

        verifyHashedStaticResourceCachingAndRevalidation(adminCssUrl);
    }

    @Test
    void contentVersionStrategy_changesHashImmediatelyWhenCssContentChanges() {
        ContentVersionStrategy strategy = new ContentVersionStrategy();
        String hashV1 = strategy.getResourceVersion(
            new ByteArrayResource("body { color: #1e293b; }".getBytes(StandardCharsets.UTF_8)));
        String hashV2 = strategy.getResourceVersion(
            new ByteArrayResource("body { color: #0f172a; }".getBytes(StandardCharsets.UTF_8)));

        assertThat(hashV1).matches("[0-9a-f]{32}");
        assertThat(hashV2).matches("[0-9a-f]{32}");
        assertThat(hashV2).isNotEqualTo(hashV1);
    }

    private void verifyHashedStaticResourceCachingAndRevalidation(String hashedUrl) throws Exception {
        MvcResult firstFetch = mockMvc.perform(get(hashedUrl))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-cache"))
            .andExpect(header().exists(HttpHeaders.LAST_MODIFIED))
            .andReturn();

        assertThat(firstFetch.getResponse().getContentAsByteArray()).isNotEmpty();

        String lastModified = firstFetch.getResponse().getHeader(HttpHeaders.LAST_MODIFIED);
        mockMvc.perform(get(hashedUrl).header(HttpHeaders.IF_MODIFIED_SINCE, lastModified))
            .andExpect(status().isNotModified());
    }

    private String extractFirstMatch(Pattern pattern, String html) {
        Matcher matcher = pattern.matcher(html);
        assertThat(matcher.find())
            .as("Expected pattern %s in rendered HTML", pattern.pattern())
            .isTrue();
        return matcher.group();
    }
}
