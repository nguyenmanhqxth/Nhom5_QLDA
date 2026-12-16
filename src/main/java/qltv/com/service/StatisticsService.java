package qltv.com.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import qltv.com.entity.BorrowRecord;
import qltv.com.repository.BookRepository;
import qltv.com.repository.BorrowRecordRepository;
import qltv.com.repository.CategoryRepository;
import qltv.com.repository.ReaderRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeSet;

@Service
@Transactional(readOnly = true)
public class StatisticsService {
    public record MonthlyActivityRow(String month, long deliveredCount, long returnedCount) {}

    private final BookRepository books;
    private final CategoryRepository categoriesRepository;
    private final ReaderRepository readers;
    private final BorrowRecordRepository records;

    public StatisticsService(BookRepository books,
                             CategoryRepository categoriesRepository,
                             ReaderRepository readers,
                             BorrowRecordRepository records) {
        this.books = books;
        this.categoriesRepository = categoriesRepository;
        this.readers = readers;
        this.records = records;
    }

    public Map<String, Object> summarize(LocalDate from, LocalDate to) {
        return summarize(from, to, null);
    }

    public Map<String, Object> summarize(LocalDate from, LocalDate to, BorrowRecord.BorrowStatus status) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.");
        }
        if (to != null && to.equals(LocalDate.MAX)) {
            throw new IllegalArgumentException("Ngày kết thúc không hợp lệ.");
        }
        LocalDateTime start = from == null ? null : from.atStartOfDay();
        LocalDateTime until = to == null ? null : to.plusDays(1).atStartOfDay();

        Map<String, Long> statuses = new LinkedHashMap<>();
        Map<String, Long> categories = new LinkedHashMap<>();
        Map<String, Long> stock = new LinkedHashMap<>();
        Map<String, Long> deliveredByMonth = new LinkedHashMap<>();
        Map<String, Long> returnedByMonth = new LinkedHashMap<>();
        Map<String, Long> top = new LinkedHashMap<>();

        records.countStatusesInPeriod(start, until)
            .forEach(x -> statuses.put(x.getStatus().name(), x.getTotal()));
        categoriesRepository.countBooksByCategory()
            .forEach(x -> categories.put(x.getName(), x.getTotal()));
        books.countByStockLevel().forEach(x -> stock.put(x.getStatus(), x.getTotal()));
        records.countDeliveredMonthsInPeriod(from, to)
            .forEach(x -> deliveredByMonth.put(String.format("%04d-%02d", x.getYear(), x.getMonth()), x.getTotal()));
        records.countReturnedMonthsInPeriod(from, to)
            .forEach(x -> returnedByMonth.put(String.format("%04d-%02d", x.getYear(), x.getMonth()), x.getTotal()));

        TreeSet<String> allMonths = new TreeSet<>();
        allMonths.addAll(deliveredByMonth.keySet());
        allMonths.addAll(returnedByMonth.keySet());
        Map<String, MonthlyActivityRow> monthlyActivity = new LinkedHashMap<>();
        for (String month : allMonths) {
            monthlyActivity.put(month, new MonthlyActivityRow(
                month,
                deliveredByMonth.getOrDefault(month, 0L),
                returnedByMonth.getOrDefault(month, 0L)
            ));
        }

        records.topDeliveredBooksInPeriod(from, to, PageRequest.of(0, 5)).forEach(x -> {
            String key = top.containsKey(x.getTitle()) ? x.getTitle() + " (#" + x.getBookId() + ")" : x.getTitle();
            top.put(key, x.getTotal());
        });

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalBooks", books.count());
        result.put("totalReaders", readers.count());
        long statusCount = status == null ? records.countInPeriod(start, until)
            : statuses.getOrDefault(status.name(), 0L);
        if (status != null) {
            statuses.clear();
            statuses.put(status.name(), statusCount);
        }
        result.put("totalBorrows", statusCount);
        result.put("totalDeliveredBorrows", records.countDeliveredInPeriod(from, to));
        result.put("totalReturnedBorrows", records.countReturnedInPeriod(from, to));
        result.put("totalBorrowFeeRevenue", records.sumCollectedBorrowFeesInPeriod(from, to));
        result.put("totalFineRevenue", records.sumCollectedFinesInPeriod(from, to));
        result.put("borrowsByStatus", statuses);
        result.put("booksByCategory", categories);
        result.put("booksByStatus", stock);
        result.put("monthlyActivity", monthlyActivity);
        result.put("topBooks", top);
        result.put("labels", Map.ofEntries(
            Map.entry("PENDING", "Chờ duyệt"),
            Map.entry("CONFIRMED", "Chờ giao sách"),
            Map.entry("BORROWED", "Đang mượn"),
            Map.entry("RETURNED", "Đã trả"),
            Map.entry("REJECTED", "Từ chối"),
            Map.entry("AVAILABLE", "Có sẵn"),
            Map.entry("OUT_OF_STOCK", "Hết sách"),
            Map.entry("DISCONTINUED", "Ngừng phục vụ"),
            Map.entry("UNKNOWN", "Chưa xác định"),
            Map.entry("ONE_COPY_LEFT", "Còn 1 bản")
        ));
        return result;
    }
}
