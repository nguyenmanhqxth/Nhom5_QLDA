package qltv.com.controller.admin;

import qltv.com.entity.Category;
import qltv.com.repository.BookRepository;
import qltv.com.repository.CategoryRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/admin/categories")
public class AdminCategoryController {
    private final CategoryRepository categoryRepository;
    private final BookRepository bookRepository;

    public AdminCategoryController(CategoryRepository categoryRepository,
                                   BookRepository bookRepository) {
        this.categoryRepository = categoryRepository;
        this.bookRepository = bookRepository;
    }

    @GetMapping
    public String list(@RequestParam(required = false) Long editId, Model model) {
        List<Category> categories = categoryRepository.findAll(Sort.by(Sort.Direction.ASC, "name"));
        Map<Long, Long> bookCounts = bookRepository.countGroupedByCategory().stream()
            .collect(Collectors.toMap(
                BookRepository.CategoryBookCount::getCategoryId,
                BookRepository.CategoryBookCount::getTotal));
        Category formCategory = editId != null
            ? categoryRepository.findById(editId).orElseGet(Category::new)
            : new Category();
        model.addAttribute("categories", categories);
        model.addAttribute("bookCounts", bookCounts);
        model.addAttribute("categoryForm", formCategory);
        return "admin/categories";
    }

    @PostMapping("/save")
    public String save(@ModelAttribute Category categoryForm, RedirectAttributes ra) {
        String name = categoryForm.getName() == null ? "" : categoryForm.getName().trim();
        if (name.isEmpty()) {
            ra.addFlashAttribute("error", "Tên thể loại không được để trống!");
            return "redirect:/admin/categories";
        }
        Optional<Category> existing = categoryRepository.findByNameIgnoreCase(name);
        if (existing.isPresent() && !existing.get().getId().equals(categoryForm.getId())) {
            ra.addFlashAttribute("error", "Thể loại '" + name + "' đã tồn tại!");
            return categoryForm.getId() != null
                ? "redirect:/admin/categories?editId=" + categoryForm.getId()
                : "redirect:/admin/categories";
        }

        boolean isUpdate = categoryForm.getId() != null;
        Category target = isUpdate
            ? categoryRepository.findById(categoryForm.getId()).orElseGet(Category::new)
            : new Category();
        target.setName(name);
        target.setDescription(categoryForm.getDescription() != null
            ? categoryForm.getDescription().trim() : null);
        categoryRepository.save(target);
        ra.addFlashAttribute("success",
            isUpdate ? "Cập nhật thể loại thành công!" : "Thêm thể loại mới thành công!");
        return "redirect:/admin/categories";
    }

    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        long count = bookRepository.countByCategoryId(id);
        if (count > 0) {
            ra.addFlashAttribute("error",
                "Không thể xóa thể loại đang có " + count + " đầu sách! Vui lòng chuyển sách sang thể loại khác trước.");
            return "redirect:/admin/categories";
        }
        categoryRepository.deleteById(id);
        ra.addFlashAttribute("success", "Xóa thể loại thành công!");
        return "redirect:/admin/categories";
    }
}
