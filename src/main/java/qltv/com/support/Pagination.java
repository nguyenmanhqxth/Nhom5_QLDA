package qltv.com.support;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.IntStream;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.ui.Model;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;

/** Fixed-size database pagination and shared navigation data. Page indexes are zero-based. */
public final class Pagination {
    public static final int PAGE_SIZE = 20;
    public static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "id");

    private final Page<?> page;
    private final UriComponentsBuilder baseUrl;

    private Pagination(Page<?> page, UriComponentsBuilder baseUrl) {
        this.page = page;
        this.baseUrl = baseUrl.cloneBuilder();
    }

    public static <T> Page<T> load(int requestedPage, Sort sort,
                                    Function<Pageable, Page<T>> query) {
        Page<T> result = query.apply(PageRequest.of(Math.min(Math.max(0, requestedPage), Integer.MAX_VALUE / PAGE_SIZE), PAGE_SIZE, sort));
        if (result.getTotalElements() == 0) {
            return new PageImpl<>(List.of(), PageRequest.of(0, PAGE_SIZE, sort), 0);
        }
        // Deletion or a stale bookmark can leave the requested page beyond the last page.
        if (result.getNumber() >= result.getTotalPages()) {
            return query.apply(PageRequest.of(result.getTotalPages() - 1, PAGE_SIZE, sort));
        }
        return result;
    }

    public static void addToModel(Model model, String attribute, Page<?> page, String path) {
        addToModel(model, attribute, page, UriComponentsBuilder.fromPath(path));
    }

    public static void addToModel(Model model, String attribute, Page<?> page,
                                   UriComponentsBuilder baseUrl) {
        model.addAttribute(attribute, page.getContent());
        model.addAttribute("pagination", new Pagination(page, baseUrl));
    }

    public Page<?> getPage() { return page; }

    public long getStart() {
        return page.isEmpty() ? 0 : page.getPageable().getOffset() + 1;
    }

    public long getEnd() {
        return page.getPageable().getOffset() + page.getNumberOfElements();
    }

    public List<Integer> getNumbers() {
        int start = Math.max(0, page.getNumber() - 2);
        int end = Math.min(page.getTotalPages(), start + 5);
        start = Math.max(0, end - 5);
        return IntStream.range(start, end).boxed().toList();
    }

    public String url(int number) {
        UriComponents source = baseUrl.cloneBuilder().replaceQueryParam("page", number).build();
        UriComponentsBuilder target = UriComponentsBuilder.fromPath(source.getPath());
        Map<String, Object> values = new LinkedHashMap<>();
        source.getQueryParams().forEach((key, entries) -> entries.forEach(value -> {
            String variable = "value" + values.size();
            target.queryParam(key, "{" + variable + "}");
            values.put(variable, value);
        }));
        // URI variables also encode reserved characters such as '+' in search keywords.
        return target.encode().buildAndExpand(values).toUriString();
    }
}
