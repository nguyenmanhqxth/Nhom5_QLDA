# Xác minh chuyển mã nguồn — 10/12/2026

## Kết quả

- Nguồn: working tree `library-management-system`, commit nền `caff492`; giữ thay đổi chưa commit trong `application.properties`.
- Đích: gốc repo `Nhom5_QLDA`, nhánh `full-erd`; giữ lịch sử và remote của repo chính.
- Đồng bộ 574 file hiện có từ dự án nguồn, loại 24 file cũ không còn trong nguồn; không mang `.git` của repo con vào cây Git của repo chính.
- Giữ tên Maven `quanlythuvien_nhom5` và quy tắc bỏ qua cấu hình riêng; cập nhật README cho đúng code thực tế.
- Tham chiếu 14 User Story trong `Nhóm 5_ KH _QLDA.xlsx`; giữ nguyên workbook, không tự đánh dấu hoàn thành hoặc nghiệm thu.
- Chạy `mvn -B clean verify` tại gốc repo bằng Java 17.0.16: **BUILD SUCCESS**.
- 7 test đạt, 0 lỗi, 0 thất bại, 0 bỏ qua: `Us14AcceptanceTest` (4), `CacheBustingIntegrationTest` (3).
- Tạo được `target/quanlythuvien_nhom5-0.0.1-SNAPSHOT.jar`.

## Phạm vi và giới hạn

Các test dùng Spring Boot, MockMvc và H2; kiểm tra luồng tài khoản, tra cứu/quản lý sách và độc giả, mượn/giao/gia hạn/trả, cảnh báo, phân quyền, thống kê và URL tài nguyên tĩnh theo content hash. Đây là bộ test của bản nguồn được chuyển sang, không phải bộ 29 test của bản ERD cũ.

Chưa kiểm tra trình duyệt thực, tải ảnh R2 với tài khoản thật, tải lớn, hoặc chuyển đổi schema/dữ liệu MySQL cũ. Mô hình code hiện tại là một sách/phiếu. Bộ chuyển đổi MySQL trong `DataInitializer` chỉ chọn dòng chi tiết đầu tiên và xóa bảng `borrow_details`; cần sao lưu, rà soát dữ liệu trước khi chạy với database nhiều sách/phiếu cũ. Lần xác minh này không khởi động ứng dụng với MySQL và không sửa dữ liệu MySQL.

Toàn bộ repo con trước khi xóa được lưu trong `.git/codex-backups/library-migration-20261210/library-management-system.zip`, gồm lịch sử Git và working tree. Bản sao lưu nằm ngoài nội dung commit.
