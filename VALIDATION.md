# Xác minh bản ERD mới — 02/12/2026

## Đã kiểm tra

- Migration Flyway tạo schema mới trên MySQL và Hibernate validate thành công.
- 29 test đạt trên MySQL: 24 test tích hợp, 4 test đồng thời và 1 test khởi động.
- Build sạch `clean package` với 29 test H2 đạt, tạo được JAR chạy độc lập.
- Phiếu hai đầu sách với số lượng 2 và 1, tổng phí tính theo số lượng và đơn giá snapshot.
- Giao/trả cập nhật tất cả dòng và số cuốn đang mượn, thao tác lặp bị chặn.
- Phạt theo ngày trễ, trả đúng hạn không phạt, gia hạn một lần, cảnh báo mốc 3 ngày.
- Chặn yêu cầu trùng, vượt giới hạn thẻ, tồn không đủ, độc giả quá hạn, sai trạng thái và sai chủ sở hữu.
- Đăng ký, đăng nhập, đăng xuất, CSRF, phân quyền, khóa tài khoản và phiên đang hoạt động.
- Cập nhật hồ sơ/thẻ, CRUD thể loại, sửa tồn kho giữ số cuốn đang mượn, giữ lịch sử sách.
- Render các màn hình Thymeleaf với phiếu nhiều sách, gồm thống kê và phiếu in.
- Lọc thống kê theo ngày tạo phiếu, phí và số cuốn đã giao.
- Hai luồng cùng gửi yêu cầu cho một sách: chỉ một yêu cầu thành công.
- Hai luồng cùng giao hoặc cùng trả một phiếu: cập nhật tồn đúng một lần.
- Hai độc giả cùng nhận cuốn cuối: chỉ một phiếu được giao, không âm tồn.

## Phạm vi kiểm tra

Các test dùng H2 mặc định hoặc database MySQL riêng khi bật profile mysql-test.
Kiểm tra render dùng MockMvc và Thymeleaf, chưa phải tự động hóa trình duyệt.
Chưa kiểm tra tải lớn, hiển thị thực tế trên từng điện thoại hoặc khả năng truy cập CDN ở môi trường triển khai.
Chưa chuyển dữ liệu thật từ mô hình một phiếu–một sách; các database cũ được giữ nguyên.

Nhóm cần nghiệm thu quy tắc xử lý toàn phiếu, đơn giá mẫu, phạt toàn phiếu và diễn giải số lượng của US-11/12.
Không tự đánh dấu Done hoặc sửa kế hoạch/báo cáo của nhóm.
