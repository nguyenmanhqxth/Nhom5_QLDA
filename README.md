# Quản lý thư viện — Nhóm 5

Bản đầy đủ theo 14 User Story và ERD mới, có phiếu mượn nhiều sách.
Phát triển từ [code Nhóm 4](https://github.com/Daoxuanxam/Nh-m-4-QLDACNTT), commit `c2db207bb388ea77fd371b9ed2333defe842d196`, tải ngày 02/12/2026.
Nhánh `sprint-2` giữ phiên bản trước. Bản này không còn giới hạn Sprint 2.

## Chạy trên Windows

Yêu cầu JDK 17+, MySQL 8.0.16+ đang chạy. Thực hiện từng dòng PowerShell:

```powershell
cd D:\QLDA\PRJ\Nhom5_QLDA
$env:DB_USERNAME = 'root'
$env:DB_PASSWORD = 'MAT_KHAU_MYSQL_CUA_BAN'
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=demo"
```

Mở http://localhost:8080. Nếu cổng bận, thêm `"-Dspring-boot.run.arguments=--server.port=8082"` vào lệnh chạy và dùng cổng 8082.
Dừng bằng Ctrl+C. Lần sau có thể bỏ profile demo vì dữ liệu đã lưu.
Trong IDE: chạy `src/main/java/qltv/com/LibraryApplication.java`, cấu hình các biến môi trường tương tự.

| Vai trò | Tài khoản | Mật khẩu ban đầu |
| --- | --- | --- |
| Admin | admin | admin123 |
| Độc giả (profile demo) | reader01 | Reader123456 |

Profile demo thêm 3 thể loại, 6 sách và độc giả có thẻ; không ghi đè tài khoản đã tồn tại.
Phí mẫu 10.000 đồng/cuốn, sửa được trong form sách; đây chưa phải biểu phí nhóm đã nghiệm thu.
Tài khoản mặc định dùng cho demo local, cần đổi thông tin bootstrap trước khi triển khai công khai.
Bootstrap và Chart.js dùng CDN, cần Internet để tải đầy đủ giao diện/biểu đồ.

## Database và ERD

Database mặc định **`quanlythuvien_nhom5_erd`**, tách khỏi hai database cũ `quanlythuvien`, `quanlythuvien_nhom5`.
Tài khoản MySQL cần quyền tạo database/bảng; hoặc tạo database trước và cấp quyền tương ứng.
Có thể đặt `DB_URL` để chọn database khác. Không đưa mật khẩu thật vào source.

Flyway tự chạy [migration V1](src/main/resources/db/migration/V1__new_erd.sql); Hibernate kiểm tra schema bằng `ddl-auto=validate`.
Bản này dùng database mới, không tự chuyển dữ liệu cũ hoặc ghép schema bằng `ddl-auto=update`.

| Bảng nghiệp vụ | Nội dung |
| --- | --- |
| users | Tài khoản ADMIN/USER; username và email duy nhất |
| readers | Thẻ độc giả; một user tối đa một thẻ, mã thẻ duy nhất |
| categories | Thể loại sách, tên duy nhất |
| books | Đầu sách, số lượng, giá, phí mượn hiện tại; thuộc một thể loại tùy chọn |
| borrow_records | Phiếu, độc giả, trạng thái, hạn/trả/gia hạn, lý do từ chối, người/thời gian giao, tiền phạt |
| borrow_details | Sách, số lượng, đơn giá phí lúc đăng ký; duy nhất theo cặp phiếu–sách |

Flyway có thêm bảng kỹ thuật `flyway_schema_history`, không phải thực thể nghiệp vụ.
Tiền dùng BigDecimal / DECIMAL(12,2). Không còn reviews hoặc quản lý nhân viên vì ngoài 14 User Story.

## Quy tắc nghiệp vụ

- Một phiếu có nhiều dòng sách; giới hạn thẻ tính theo tổng số cuốn.
- Gửi yêu cầu: kiểm tra thẻ/tài khoản, quá hạn, sách trùng đang hiệu lực, số lượng; tạo PENDING nhưng chưa trừ kho.
- Admin duyệt thành CONFIRMED hoặc từ chối thành REJECTED kèm lý do bắt buộc.
- Giao toàn phiếu: kiểm tra lại tồn, trừ đúng số lượng mỗi dòng, chuyển BORROWED, lưu người và thời gian xác nhận.
- Hạn mượn 14 ngày từ khi giao. Gia hạn toàn phiếu tối đa một lần, thêm 7 ngày vào hạn cũ khi chưa quá hạn.
- Cảnh báo trong 3 ngày trước hạn, cả ngày đến hạn, và khi quá hạn; không cảnh báo phiếu đã trả/từ chối.
- Trả toàn phiếu: hoàn đúng số lượng, cập nhật số cuốn đang mượn, lưu ngày trả, chuyển RETURNED một lần.
- Phạt toàn phiếu = 2.000 đồng × số ngày trả trễ; không nhân số sách. Không trễ thì bằng 0.
- Tổng phí = SUM(quantity × borrow_details.borrow_fee). Đơn giá chốt lúc đăng ký, không đổi theo biểu phí về sau.
- OVERDUE hiển thị được tính từ hạn trả, không cần tác vụ nền mỗi ngày. Khi trả, chấp nhận cả BORROWED và OVERDUE đã lưu.

Chưa hỗ trợ giao/trả/gia hạn riêng từng sách trong cùng phiếu.
US-11/12 trong kế hoạch viết “1 đơn vị”; bản nhiều sách diễn giải thành số lượng thực tế của từng dòng.
Nhóm cần thống nhất lại cách diễn đạt này trong nghiệm thu; phần mềm không tự sửa Google Sheets.

## Chức năng theo User Story

| US | Chức năng | Đường dẫn |
| --- | --- | --- |
| US-01 | Đăng ký, xác nhận mật khẩu, tạo thẻ | /auth/register |
| US-02 | Tìm tên/tác giả, lọc thể loại/còn sách, sắp xếp | /books/list |
| US-03 | Đăng ký một hoặc nhiều sách | /books/detail/{id}, /user/borrow/new |
| US-04 | Gia hạn toàn phiếu | /user/my-borrows |
| US-05 | Cảnh báo hạn trả và tên sách | /user/my-borrows |
| US-06 | Đăng nhập, phân quyền | /auth/login |
| US-07 | Đăng xuất qua POST, kết thúc phiên | Nút Đăng xuất |
| US-08 | CRUD sách và thể loại, giữ lịch sử | /admin/books, /admin/categories |
| US-09 | Tìm/sửa hồ sơ/thẻ, khóa/mở tài khoản | /admin/readers |
| US-10 | Duyệt/từ chối phiếu | /admin/borrows |
| US-11 | Nhận phí và giao, lưu người/thời gian | /admin/borrows |
| US-12 | Trả, hoàn kho, tính phạt, lịch sử | /admin/borrows |
| US-13 | Kho sách theo thể loại/tình trạng, bảng/biểu đồ | /admin/statistics |
| US-14 | Phiếu theo thời gian/trạng thái, top sách | /admin/statistics |

Có thêm trang chủ độc giả, hồ sơ, tổng quan quản trị, phiếu chi tiết và in phiếu.
Độc giả chỉ xem/gia hạn phiếu của mình; khóa tài khoản có hiệu lực cả với phiên đang hoạt động.
Thống kê hoạt động lọc theo ngày tạo phiếu, gồm cả hai đầu khoảng ngày; thống kê kho luôn phản ánh hiện tại.
Top sách đếm số cuốn đã giao (đang mượn và đã trả), không tính yêu cầu chưa giao/từ chối.

## Kiểm thử

Mặc định dùng H2 trong bộ nhớ, không ghi MySQL cá nhân:

```powershell
.\mvnw.cmd clean test
```

Để kiểm tra trên MySQL, đặt DB_USERNAME/DB_PASSWORD và chạy:

```powershell
.\mvnw.cmd test "-Dspring.profiles.active=mysql-test"
```

Profile này chỉ dùng database **`quanlythuvien_nhom5_erd_test`**, không được chứa dữ liệu người dùng thật.
Test tích hợp rollback; test đồng thời tự dọn dữ liệu tạo ra.
Xem [kết quả và giới hạn xác minh](VALIDATION.md). Kiểm thử kỹ thuật không thay thế nghiệm thu của nhóm.

## Cấu trúc source

- `entity`, `repository`: mô hình ERD và truy vấn.
- `service`: nghiệp vụ, giao dịch và khóa dữ liệu.
- `controller`, `templates`: Spring MVC / Thymeleaf.
- `db/migration`: schema có phiên bản.
- `src/test`: kiểm thử H2 và MySQL.

Giữ package `qltv.com` từ code tham khảo; entry point là `LibraryApplication`, artifact là `quanlythuvien_nhom5`.
