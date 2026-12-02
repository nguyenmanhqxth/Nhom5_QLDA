package qltv.com.controller;
import qltv.com.service.StatisticsService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;
@Controller public class StatisticsController {
    private final StatisticsService statistics;
    public StatisticsController(StatisticsService statistics) { this.statistics=statistics; }
    @GetMapping("/admin/statistics") public String view(
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to,Model m) {
        try { m.addAllAttributes(statistics.summarize(from,to)); }
        catch (IllegalArgumentException e) { m.addAllAttributes(statistics.summarize(null,null)); m.addAttribute("error",e.getMessage()); }
        m.addAttribute("from",from); m.addAttribute("to",to); return "admin/statistics";
    }
}
