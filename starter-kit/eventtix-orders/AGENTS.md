# AGENTS.md — Quy ước làm việc cho dự án EventTix Orders

Tài liệu này quy định các nguyên tắc bắt buộc cho mọi lần làm việc tiếp theo trên repository `eventtix-orders`. Mọi mục đều cụ thể và phải được kiểm chứng trước khi hoàn thành công việc.

## 1. Stack kỹ thuật và cổng dịch vụ
- **Backend:** Java 17, Spring Boot 3, kết nối MySQL 8, chạy tại cổng `8080`.
  - Lệnh khởi chạy trong thư mục `backend/`:
    - macOS/Linux: `./gradlew bootRun`
    - Windows: `.\gradlew.bat bootRun`
- **Frontend:** React + Vite, chạy tại cổng `5173`.

## 2. Quy chuẩn phản hồi lỗi (Error Response)
- Mọi phản hồi lỗi từ API phải trả về JSON theo đúng định dạng:
  ```json
  { "error": "..." }
  ```
- Mã trạng thái HTTP tương ứng:
  - `400 Bad Request`: Dữ liệu đầu vào không hợp lệ / sai định dạng.
  - `404 Not Found`: Không tìm thấy tài nguyên yêu cầu.
  - `409 Conflict`: Vi phạm trạng thái hiện tại hoặc quy tắc nghiệp vụ.

## 3. Biểu diễn tiền tệ
- Mọi giá trị tiền tệ phải dùng **số nguyên** theo đơn vị **VND** (ví dụ `int`/`long` trong Java, `INT`/`BIGINT` trong SQL).
- **Không** sử dụng kiểu số thực (`float`, `double`, `DECIMAL` có phần thập phân) cho tiền tệ.

## 4. Ngày hệ thống (System Date)
- Ngày hiện tại của hệ thống phải được đọc từ biến môi trường `EVENTTIX_TODAY` trong tệp `.env`.
- **Không** viết cứng (hardcode) ngày `2026-12-19` trong mã nguồn.

## 5. Không viết cứng dữ liệu nghiệp vụ
- **Không** viết cứng `id`, số tiền, tên sự kiện, số đơn hàng hoặc bất kỳ dữ liệu mẫu nào trong mã nghiệp vụ.
- Mã nguồn phải hoạt động chính xác với bất kỳ bộ dữ liệu khác nào.

## 6. Quy ước đặt tên
- Mọi tệp, lớp, biến, hàm, bảng và cột mới tạo phải đặt tên bằng **tiếng Anh có nghĩa**, rõ ràng theo chuẩn chung (ví dụ: `OrderService`, `ticket_type_history`).

## 7. Phạm vi chỉnh sửa và bảo toàn hành vi hiện có
- **Không được sửa** các tệp sau:
  - `database/init.sql`
  - `sample-agent.diff`
  - `.env.example`
  - `.gitignore`
- **Không thay đổi hành vi** của các endpoint hiện có khi chưa được yêu cầu rõ ràng:
  - `GET /api/events`
  - `GET /api/orders` (với các tham số đã có)
  - `POST /api/orders`

## 8. Tạo bảng cơ sở dữ liệu mới
- Mọi bảng mới bắt buộc phải được tự động tạo khi backend khởi động bằng câu lệnh `CREATE TABLE IF NOT EXISTS ...`.
- Lý do: tệp `database/init.sql` xoá toàn bộ cơ sở dữ liệu rồi nạp lại từ đầu.

## 9. Kiểm chứng trước khi báo hoàn thành
Trước khi báo xong bất kỳ bước nào, bắt buộc thực hiện đầy đủ kiểm chứng:
- **Backend:**
  - Chạy `./gradlew build` (Windows: `.\gradlew.bat build`) hoặc `bootRun` thành công, không có lỗi.
  - Gọi `curl` kiểm thử đúng các trường hợp được mô tả trong `SPEC.md`.
- **Frontend:**
  - Chạy `npm run build` trong thư mục `frontend/` thành công, không có lỗi.
- **Bằng chứng trong phản hồi:**
  - Ghi lại chính xác các lệnh đã chạy và kết quả thực tế thu được.
  - **Không** được báo "đã xong" nếu chưa trực tiếp chạy lệnh kiểm chứng.

## 10. Quy ước Git
- **Không** commit các tệp/thư mục sau:
  - `.env`
  - `backend/build/`
  - `backend/.gradle/`
  - `frontend/node_modules/`
- Mỗi bước hoàn thành thực hiện **một lần commit** với thông điệp commit mô tả chính xác công việc đã làm.
