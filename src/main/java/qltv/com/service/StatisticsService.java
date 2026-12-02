package qltv.com.service;
import qltv.com.entity.*;
import qltv.com.entity.BorrowRecord.BorrowStatus;
import qltv.com.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.time.LocalDate;
import java.math.BigDecimal;
@Service @Transactional(readOnly=true)
public class StatisticsService {
    private final BookRepository books; private final BorrowService borrows;
    public StatisticsService(BookRepository books,BorrowService borrows) { this.books=books; this.borrows=borrows; }
    public Map<String,Object> summarize(LocalDate from,LocalDate to) {
        if (from!=null && to!=null && from.isAfter(to)) throw new IllegalArgumentException("Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.");
        Map<String,Long> categories=new TreeMap<>(),stock=new TreeMap<>(),statuses=new TreeMap<>(),months=new TreeMap<>();
        Map<Long,Long> quantities=new HashMap<>(); Map<Long,String> titles=new HashMap<>();
        List<Book> allBooks=books.findAll();
        for (Book b:allBooks) {
            categories.merge(b.getCategory()==null?"Chưa phân loại":b.getCategory().getName(),1L,Long::sum);
            stock.merge(b.getStatus().name(),1L,Long::sum);
        }
        List<BorrowRecord> filtered=borrows.findAll().stream().filter(r -> from==null || !r.getCreatedAt().toLocalDate().isBefore(from))
            .filter(r -> to==null || !r.getCreatedAt().toLocalDate().isAfter(to)).toList();
        BigDecimal fees=BigDecimal.ZERO,fines=BigDecimal.ZERO;
        for (BorrowRecord r:filtered) {
            statuses.merge(r.getDisplayStatus(),1L,Long::sum);
            months.merge(r.getCreatedAt().toLocalDate().toString().substring(0,7),1L,Long::sum);
            if (r.getStatus()==BorrowStatus.BORROWED || r.getStatus()==BorrowStatus.RETURNED || r.getStatus()==BorrowStatus.OVERDUE) {
                fees=fees.add(r.getTotalFee());
                for (BorrowDetail d:r.getDetails()) {
                    quantities.merge(d.getBook().getId(),(long)d.getQuantity(),Long::sum);
                    titles.put(d.getBook().getId(),d.getBook().getTitle());
                }
            }
            if (r.getStatus()==BorrowStatus.RETURNED) fines=fines.add(r.getFineAmount());
        }
        List<Map<String,Object>> top=new ArrayList<>();
        quantities.entrySet().stream().sorted(Map.Entry.<Long,Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey())).limit(5)
            .forEach(e -> top.add(Map.of("title",titles.get(e.getKey()),"quantity",e.getValue())));
        Map<String,Object> result=new HashMap<>();
        result.put("byCategory",categories); result.put("byStockStatus",stock); result.put("byBorrowStatus",statuses);
        result.put("byMonth",months); result.put("topBooks",top); result.put("totalBorrows",filtered.size());
        result.put("totalBooks",allBooks.size()); result.put("fees",fees); result.put("fines",fines); return result;
    }
}
