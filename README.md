# Quản lý thư viện — Nhóm 5

Website Thư viện Tri Thức Việt dùng Java 17, Spring Boot 3.2.0, Spring Security, Spring Data JPA, Thymeleaf và MySQL. Mã nguồn đã được đưa trực tiếp lên gốc repo; không cần thư mục dự án lồng.

## Phạm vi theo kế hoạch

Tham chiếu [kế hoạch dự án](<Nhóm 5_ KH _QLDA.xlsx>), sheet `User story` và `Thực hiện dự án`:

| Sprint | User Story | Nội dung mã nguồn |
| --- | --- | --- |
| 1 | US-01, US-06, US-07, US-08, US-02 | Đăng ký, đăng nhập/đăng xuất, quản lý sách/thể loại, tra cứu sách |
| 2 | US-09, US-03, US-10, US-11 | Quản lý độc giả, yêu cầu mượn, duyệt/từ chối, xác nhận phí và giao sách |
| 3 | US-12, US-04, US-05 | Trả sách, phí phạt, gia hạn một lần thêm 7 ngày, cảnh báo trong 3 ngày trước hạn và quá hạn |
| 4 | US-13, US-14 | Thống kê kho sách, thống kê mượn trả theo thời gian, giao diện và kiểm thử |

Code hiện tại dùng **mỗi phiếu một đầu sách, một cuốn**. Phiếu đi qua `PENDING` → `CONFIRMED` → `BORROWED` → `RETURNED`, hoặc `REJECTED` khi bị từ chối. Các vai trò là `ADMIN` và `USER`.

Đối chiếu User Story giúp xác định phạm vi commit; không thay thế Sprint Review hoặc nghiệm thu. File kế hoạch được giữ nguyên trạng thái và nội dung.

## Chạy tại thư mục gốc

Yêu cầu JDK 17 và MySQL 8.x. Cấu hình mặc định trong `src/main/resources/application.properties` dùng MySQL local, database `quanlythuvien`, cổng ứng dụng `8088`. Có thể ghi đè bằng `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` và `SERVER_PORT`.

```powershell
.\mvnw.cmd clean verify
.\mvnw.cmd spring-boot:run
```

Truy cập `http://localhost:8088`. Với database mới, Hibernate tạo schema và `DataInitializer` tạo tài khoản quản trị `admin` / `admin123`. Repo không kèm bộ SQL seed hoặc trình sinh dữ liệu trong `outputs/database-seed/`; thêm thể loại và sách từ giao diện quản trị.

### Database cũ

Bản này thay mô hình nhiều sách/phiếu của nhánh `full-erd` cũ bằng một sách/phiếu. Khi khởi động với MySQL có bảng `borrow_details`, `DataInitializer` lấy dòng chi tiết đầu tiên để gắn vào phiếu, xóa các phiếu không xác định được sách, rồi xóa bảng `borrow_details`. Các dòng chi tiết còn lại và số lượng nhiều cuốn không được giữ đầy đủ.

**Sao lưu và rà soát dữ liệu trước khi chạy bản này trên database cũ.** Việc chuyển code và chạy test H2 không thực hiện chuyển đổi MySQL.

### Lưu ảnh Cloudflare R2

Chức năng tải ảnh dùng R2. Đặt cấu hình riêng trong `src/main/resources/application-local.properties` (đã được bỏ qua bởi Git), rồi bật profile `local`:

```properties
r2.account-id=YOUR_ACCOUNT_ID
r2.access-key=YOUR_ACCESS_KEY
r2.secret-key=YOUR_SECRET_KEY
r2.bucket=YOUR_BUCKET
```

Có thể dùng `r2.endpoint` thay cho `r2.account-id`; `r2.public-url` là tùy chọn. Không đưa thông tin xác thực thật vào commit. Nếu chưa cấu hình R2, chức năng tải ảnh chưa sử dụng được.

## Kiểm tra

Bộ test hiện tại gồm 4 test tích hợp nghiệp vụ và 3 test cache busting, dùng H2 trong bộ nhớ. Xem [VALIDATION.md](VALIDATION.md) để biết kết quả và phạm vi đã kiểm tra.
