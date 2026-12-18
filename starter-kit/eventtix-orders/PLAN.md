# PLAN.md — Kế hoạch triển khai 8 bước cho EventTix Orders

Kế hoạch này tuân thủ `AGENTS.md` và `SPEC.md`.
- Mỗi bước hoàn thành xong phải chạy kiểm chứng thực tế (`.\gradlew.bat build` / `curl` / `npm run build` / kiểm tra trình duyệt), ghi lại kết quả thật, và **commit 1 lần** với thông điệp mô tả đúng bước đó.
- Không sửa `database/init.sql`, `sample-agent.diff`, `.env.example`, `.gitignore`.
- Lưu ý trước **Bước 3**: Cần hoàn thiện **Phần 4** trong `SPEC.md` (quy tắc tự quyết cho sự kiện `rescheduled = 1`) để tích hợp luôn vào logic huỷ đơn.

---

## Bước 1: Sửa phân trang (`page`, `size`, `totalPages`, validation `400`)

### Việc cần làm
- Sửa `GET /api/orders` nhận `page` và `size` dưới dạng chuỗi (hoặc bắt `MethodArgumentTypeMismatchException` trong `GlobalExceptionHandler`) để trả về `400 { "error": "..." }` khi không phải số nguyên.
- Kiểm tra biên: `page < 1`, `size < 1`, `size > 50` → trả `400 { "error": "..." }`.
- Sửa công thức tính `totalPages`: `totalPages = (int) Math.ceil((double) totalItems / size)` (khi `totalItems == 0` thì `totalPages = 0`).
- Không kẹp `page` về `totalPages`; khi `page > totalPages` → trả `200 OK` với `orders: []`, giữ nguyên `page`, `size`, `totalItems`, `totalPages`.
- Khi `1 <= page <= totalPages`, cắt đúng đoạn `(page - 1) * size` đến `min(page * size, totalItems)`.

### File dự kiến chạm tới
- `backend/src/main/java/com/eventtix/controller/TicketOrderController.java`
- `backend/src/main/java/com/eventtix/service/TicketOrderService.java`
- `backend/src/main/java/com/eventtix/exception/GlobalExceptionHandler.java`

### Lệnh kiểm chứng và kết quả mong đợi
```bash
# Build backend
cd backend && .\gradlew.bat build

# 1) Trang 5, mỗi trang 5 đơn (trên 22 đơn mẫu) -> trả về đơn #21, #22; totalItems=22, totalPages=5
curl.exe -s "http://localhost:8080/api/orders?page=5&size=5"

# 2) Trang vượt totalPages -> 200 OK, orders: []
curl.exe -i -s "http://localhost:8080/api/orders?page=6&size=5"

# 3) page < 1 -> 400 Bad Request, { "error": "..." }
curl.exe -i -s "http://localhost:8080/api/orders?page=0"

# 4) size > 50 và page không phải số nguyên -> 400 Bad Request, { "error": "..." }
curl.exe -i -s "http://localhost:8080/api/orders?size=51"
curl.exe -i -s "http://localhost:8080/api/orders?page=abc"
```

---

## Bước 2: Lọc theo `ticketType` kết hợp `status`

### Việc cần làm
- Thêm query param tuỳ chọn `ticketType` vào `GET /api/orders`.
- Nếu `ticketType` khác rỗng: kiểm tra chỉ chấp nhận `STANDARD` hoặc `VIP` (phân biệt hoa thường), sai → trả `400 { "error": "..." }`.
- Lọc danh sách đơn theo cả `status` và `ticketType` (kết hợp AND) **trước khi** tính `totalItems`, `totalPages` và phân trang.
- Giữ nguyên hành vi mặc định khi không truyền `ticketType`.

### File dự kiến chạm tới
- `backend/src/main/java/com/eventtix/controller/TicketOrderController.java`
- `backend/src/main/java/com/eventtix/service/TicketOrderService.java`

### Lệnh kiểm chứng và kết quả mong đợi
```bash
# Build backend
cd backend && .\gradlew.bat build

# 1) Kết hợp ticketType=VIP và status=PAID -> 200 OK, trả đúng 4 đơn: #10, #14, #15, #17 (totalItems=4, totalPages=1)
curl.exe -s "http://localhost:8080/api/orders?ticketType=VIP&status=PAID"

# 2) Kết hợp lọc + phân trang -> totalItems=4, totalPages=2, trả #15, #17
curl.exe -s "http://localhost:8080/api/orders?ticketType=VIP&status=PAID&page=2&size=2"

# 3) ticketType không hợp lệ -> 400 Bad Request, { "error": "..." }
curl.exe -i -s "http://localhost:8080/api/orders?ticketType=GOLD"
```

---

## Bước 3: Huỷ đơn (`PATCH /api/orders/{id}/cancel`)

### Việc cần làm
- Thêm endpoint `PATCH /api/orders/{id}/cancel` trong `TicketOrderController`.
- Trong `TicketOrderService`:
  - Tìm đơn theo `id`, không thấy → `404 { "error": "..." }`.
  - Kiểm tra trạng thái: chỉ `PENDING` được huỷ (`PAID` / `CANCELLED` → `409`), kết hợp ngoại lệ cho sự kiện đổi giờ (`rescheduled == true`) theo quyết định tại **Phần 4 của `SPEC.md`**.
  - Kiểm tra điều kiện ngày: `ChronoUnit.DAYS.between(getToday(), event.getEventDate()) >= 3`, nhỏ hơn 3 → `409` (tính theo `EVENTTIX_TODAY`, không hardcode ngày).
  - Cập nhật `status = CANCELLED` (và `refundAmount` nếu thuộc Phần 4), **không xoá** bản ghi, lưu lại và trả về `{ "order": ... }`.

### File dự kiến chạm tới
- `backend/src/main/java/com/eventtix/controller/TicketOrderController.java`
- `backend/src/main/java/com/eventtix/service/TicketOrderService.java`

### Lệnh kiểm chứng và kết quả mong đợi
```bash
# Build backend
cd backend && .\gradlew.bat build

# 1) Đơn #1 (event 2026-12-22, TODAY 2026-12-19, chênh 3 ngày, PENDING) -> 200 OK, status=CANCELLED
curl.exe -i -s -X PATCH "http://localhost:8080/api/orders/1/cancel"

# 2) Huỷ lại đơn #1 (đã CANCELLED) -> 409 Conflict
curl.exe -i -s -X PATCH "http://localhost:8080/api/orders/1/cancel"

# 3) Đơn #5 (event 2026-12-21, chênh 2 ngày < 3) -> 409 Conflict
curl.exe -i -s -X PATCH "http://localhost:8080/api/orders/5/cancel"

# 4) Đơn không tồn tại -> 404 Not Found
curl.exe -i -s -X PATCH "http://localhost:8080/api/orders/9999/cancel"

# 5) Kiểm tra ca sự kiện đổi giờ (rescheduled = 1) theo Phần 4 của SPEC.md
```

---

## Bước 4: Thêm vé và lịch sử (`POST /api/orders/{id}/add-tickets` & `GET /api/orders/{id}/history`)

### Việc cần làm
- Tạo cơ chế tự khởi tạo bảng `ticket_order_history` khi backend khởi động bằng `CREATE TABLE IF NOT EXISTS ticket_order_history (...)` (đầy đủ 7 cột và khoá ngoại `FOREIGN KEY (order_id) REFERENCES ticket_orders(id)`).
- Tạo entity `TicketOrderHistory`, repository `TicketOrderHistoryRepository`, và DTO `AddTicketsRequest`.
- Thêm endpoint `POST /api/orders/{id}/add-tickets` và `GET /api/orders/{id}/history` (phục vụ tải lịch sử trên giao diện):
  - Validate `addedTickets` là số nguyên trong `1–6` (thiếu/null/sai kiểu/ngoài khoảng → `400`).
  - Tìm đơn → không thấy `404`; khác `PENDING` → `409`; `eventDate <= TODAY` → `409`; `addCount >= 2` → `409`.
  - Kiểm tra sức chứa: `heldTickets(PENDING + PAID cùng event_id & ticket_type) + addedTickets <= capacity` (vượt → `409`, giữ nguyên đơn; bằng đúng `capacity` vẫn cho phép).
  - Tính phí nguyên VND: 2 vé đầu đủ giá `unitPrice`, từ vé thứ 3 giảm 15% làm tròn xuống `(unitPrice * 85) / 100`.
  - Trong `@Transactional`: cập nhật `quantity += addedTickets`, `addCount += 1`, `addedFee += fee`, lưu 1 dòng vào `ticket_order_history` với `added_date = TODAY`.
  - Trả `200 OK` gồm `{ "order": ..., "fee": ..., "history": [...] }`.

### File dự kiến chạm tới
- `backend/src/main/java/com/eventtix/config/SchemaInitializer.java` *(mới)*
- `backend/src/main/java/com/eventtix/model/TicketOrderHistory.java` *(mới)*
- `backend/src/main/java/com/eventtix/repository/TicketOrderHistoryRepository.java` *(mới)*
- `backend/src/main/java/com/eventtix/dto/AddTicketsRequest.java` *(mới)*
- `backend/src/main/java/com/eventtix/controller/TicketOrderController.java`
- `backend/src/main/java/com/eventtix/service/TicketOrderService.java`
- `backend/src/main/java/com/eventtix/exception/GlobalExceptionHandler.java` *(bắt lỗi JSON sai kiểu cho số nguyên → `400`)*

### Lệnh kiểm chứng và kết quả mong đợi
```bash
# Build backend
cd backend && .\gradlew.bat build

# 1) Đơn #7 (STANDARD 500.000, quantity=6, addCount=0) thêm 4 vé
# Mong đợi: 200 OK, fee=1850000, order.quantity=10, order.addCount=1, order.addedFee=1850000, history có 1 dòng
curl.exe -i -s -X POST "http://localhost:8080/api/orders/7/add-tickets" -H "Content-Type: application/json" -d "{\"addedTickets\":4}"

# 2) Xem lịch sử đơn #7 -> có 1 dòng với quantityBefore=6, quantityAfter=10, addedTickets=4, fee=1850000, addedDate=2026-12-19
curl.exe -s "http://localhost:8080/api/orders/7/history"

# 3) Đơn #9 (addCount=2) thêm lần thứ 3 -> 409 Conflict
curl.exe -i -s -X POST "http://localhost:8080/api/orders/9/add-tickets" -H "Content-Type: application/json" -d "{\"addedTickets\":1}"

# 4) Đơn #19 (eventDate=2026-12-19 == TODAY) -> 409 Conflict
curl.exe -i -s -X POST "http://localhost:8080/api/orders/19/add-tickets" -H "Content-Type: application/json" -d "{\"addedTickets\":1}"

# 5) Dữ liệu sai (0, 7, thiếu trường) -> 400 Bad Request
curl.exe -i -s -X POST "http://localhost:8080/api/orders/7/add-tickets" -H "Content-Type: application/json" -d "{\"addedTickets\":0}"
```

---

## Bước 5: Thanh toán và mã giảm giá (`POST /api/orders/{id}/pay`)

### Việc cần làm
- Tạo DTO `PayOrderRequest` chứa trường tuỳ chọn `discountCode`.
- Thêm endpoint `POST /api/orders/{id}/pay` (chấp nhận body rỗng hoặc không gửi body).
- Trong `TicketOrderService`:
  - Tìm đơn → không thấy `404`; khác `PENDING` → `409`; `eventDate < TODAY` → `409` (`eventDate == TODAY` vẫn cho phép).
  - Tính `subtotal = ticketAmount + addedFee`.
  - Xử lý `discountCode` phân biệt hoa thường:
    - Không gửi / `null` / `""` → `discount = 0`, `discountCode = null`.
    - `"TIX10"`: nếu `quantity < 2` → `400`; ngược lại `discount = Math.min((subtotal * 10) / 100, 150000)`.
    - Mã khác (kể cả `"tix10"`) → `400`.
  - `finalAmount = subtotal - discount`. Cập nhật `discountCode`, `discount`, `finalAmount`, `status = PAID`, `paidDate = TODAY`.
  - Trả `200 OK` gồm `{ "order": ..., "subtotal": ..., "discount": ..., "finalAmount": ... }`.

### File dự kiến chạm tới
- `backend/src/main/java/com/eventtix/dto/PayOrderRequest.java` *(mới)*
- `backend/src/main/java/com/eventtix/controller/TicketOrderController.java`
- `backend/src/main/java/com/eventtix/service/TicketOrderService.java`

### Lệnh kiểm chứng và kết quả mong đợi
```bash
# (Nạp lại init.sql trước khi kiểm tra số liệu gốc của #7 và #20)
# Build backend
cd backend && .\gradlew.bat build

# 1) Đơn #20 (quantity=4, subtotal=800.000) dùng TIX10 -> 200 OK, subtotal=800000, discount=80000, finalAmount=720000
curl.exe -i -s -X POST "http://localhost:8080/api/orders/20/pay" -H "Content-Type: application/json" -d "{\"discountCode\":\"TIX10\"}"

# 2) Đơn #7 (quantity=6, subtotal=3.000.000) dùng TIX10 -> 200 OK, subtotal=3000000, discount=150000, finalAmount=2850000
curl.exe -i -s -X POST "http://localhost:8080/api/orders/7/pay" -H "Content-Type: application/json" -d "{\"discountCode\":\"TIX10\"}"

# 3) Đơn #13 (quantity=1, eventDate == TODAY) dùng TIX10 -> 400 Bad Request
curl.exe -i -s -X POST "http://localhost:8080/api/orders/13/pay" -H "Content-Type: application/json" -d "{\"discountCode\":\"TIX10\"}"

# 4) Đơn #13 không dùng mã (eventDate == TODAY) -> 200 OK, discount=0, finalAmount=350000
curl.exe -i -s -X POST "http://localhost:8080/api/orders/13/pay" -H "Content-Type: application/json" -d "{}"

# 5) Đơn #11 (eventDate=2026-12-17 < TODAY) -> 409 Conflict
curl.exe -i -s -X POST "http://localhost:8080/api/orders/11/pay" -H "Content-Type: application/json" -d "{}"

# 6) Thanh toán lại đơn đã PAID (#20) -> 409 Conflict
curl.exe -i -s -X POST "http://localhost:8080/api/orders/20/pay" -H "Content-Type: application/json" -d "{}"
```

---

## Bước 6: Báo cáo bán vé (`GET /api/reports/ticket-sales`)

### Việc cần làm
- Tạo `ReportController` với endpoint `GET /api/reports/ticket-sales?from=YYYY-MM-DD&to=YYYY-MM-DD`.
- Validate: thiếu `from` hoặc `to`, sai định dạng `YYYY-MM-DD` / ngày không tồn tại, hoặc `from > to` → `400 { "error": "..." }`.
- Truy vấn các đơn `status = PAID` có `paid_date` trong `[from, to]` (tính cả 2 ngày biên).
- Tính `paidOrders`, `discountedOrders` (`discount > 0`), `discountRate = paidOrders == 0 ? 0 : (int) Math.round(discountedOrders * 100.0 / paidOrders)`, `revenue` (tổng `final_amount`, bằng `0` nếu không có đơn).

### File dự kiến chạm tới
- `backend/src/main/java/com/eventtix/controller/ReportController.java` *(mới)*
- `backend/src/main/java/com/eventtix/repository/TicketOrderRepository.java`
- `backend/src/main/java/com/eventtix/service/TicketOrderService.java`

### Lệnh kiểm chứng và kết quả mong đợi (đối chiếu bằng tay trên `database/init.sql` gốc)
```bash
# Build backend
cd backend && .\gradlew.bat build

# 1) Toàn bộ khoảng mẫu 2026-12-09..2026-12-18:
# 8 đơn PAID (#3, #6, #10, #14, #15, #16, #17, #21), 4 đơn có mã (#6, #10, #14, #16)
# Mong đợi: paidOrders=8, discountedOrders=4, discountRate=50, revenue=9385000
curl.exe -s "http://localhost:8080/api/reports/ticket-sales?from=2026-12-09&to=2026-12-18"

# 2) Khoảng kiểm tra làm tròn tỷ lệ 2026-12-14..2026-12-16:
# 3 đơn PAID (#10, #3, #14), 2 đơn có mã (#10, #14) -> round(200/3) = 67
# Mong đợi: paidOrders=3, discountedOrders=2, discountRate=67, revenue=3860000
curl.exe -s "http://localhost:8080/api/reports/ticket-sales?from=2026-12-14&to=2026-12-16"

# 3) Khoảng không có đơn -> paidOrders=0, discountedOrders=0, discountRate=0, revenue=0
curl.exe -s "http://localhost:8080/api/reports/ticket-sales?from=2026-01-01&to=2026-01-31"

# 4) Thiếu tham số / ngày sai / from > to -> 400 Bad Request
curl.exe -i -s "http://localhost:8080/api/reports/ticket-sales?from=2026-12-20&to=2026-12-10"
curl.exe -i -s "http://localhost:8080/api/reports/ticket-sales?from=2026-02-30&to=2026-12-18"
```

---

## Bước 7: Giao diện React cho các mục 4.1–4.3

### Việc cần làm
- Cập nhật `frontend/src/api/ordersApi.js`:
  - Truyền thêm `ticketType` trong `fetchOrders`.
  - Thêm các hàm gọi API: `cancelOrder(id)`, `addTickets(id, addedTickets)`, `fetchOrderHistory(id)`, `payOrder(id, discountCode)`, `fetchTicketSalesReport(from, to)`.
- Cập nhật `frontend/src/App.jsx` và `frontend/src/styles.css`:
  - Bộ lọc loại vé (`Tất cả`, `STANDARD`, `VIP`) kết hợp với bộ lọc trạng thái và phân trang (hiển thị đúng `page / totalPages`, chuyển trang mượt, chọn kích thước trang nếu cần).
  - Nút **Huỷ** cho đơn hợp lệ, hiển thị thông báo lỗi rõ ràng từ `{ error }` nếu API trả lỗi; hiển thị `refundAmount` khi có.
  - Nút **Thêm vé** (nhập số lượng `1–6`) và nút/khung **Xem lịch sử** thêm vé của đơn (tải từ `GET /api/orders/{id}/history`).
  - Nút **Thanh toán** kèm ô nhập mã giảm giá (`discountCode`, tuỳ chọn) và hiển thị kết quả `subtotal`, `discount`, `finalAmount`.
  - Khu vực **Báo cáo bán vé**: chọn ngày `from`, `to`, bấm xem để hiển thị `paidOrders`, `discountedOrders`, `discountRate (%)`, `revenue (VND)`.

### File dự kiến chạm tới
- `frontend/src/api/ordersApi.js`
- `frontend/src/App.jsx`
- `frontend/src/styles.css`

### Lệnh kiểm chứng và kết quả mong đợi
```bash
# 1) Build frontend không lỗi
cd frontend && npm run build
```
- **Kiểm tra trên trình duyệt (`http://localhost:5173`):**
  1. Lọc `VIP` + `PAID` → bảng hiển thị đúng 4 đơn `#10, #14, #15, #17`; chuyển trang hoạt động đúng.
  2. Huỷ đơn `#1` → trạng thái chuyển `CANCELLED`, tải lại trang (`F5`) vẫn là `CANCELLED`.
  3. Thêm 4 vé cho đơn `#7` → số vé thành `10`, phí thêm `1.850.000`, mở lịch sử thấy dòng tương ứng; tải lại trang (`F5`) vẫn còn dữ liệu và lịch sử.
  4. Thanh toán đơn `#20` với mã `TIX10` → trạng thái thành `PAID`, giảm `80.000`, `finalAmount = 720.000`; tải lại trang (`F5`) vẫn giữ nguyên.
  5. Chọn khoảng `2026-12-09` đến `2026-12-19` ở mục báo cáo → hiển thị đúng số đơn, tỷ lệ giảm giá và doanh thu.

---

## Bước 8: Kiểm tra cuối cùng trước khi bàn giao

### Việc cần làm
- Nạp lại `database/init.sql` gốc (dừng backend → chạy `init.sql` → khởi động lại backend) để kiểm chứng bảng `ticket_order_history` tự tạo thành công bằng `CREATE TABLE IF NOT EXISTS` và toàn bộ API chạy đúng trên dữ liệu sạch.
- Chạy lại bộ kiểm chứng build backend + frontend.
- Mở trình duyệt kiểm tra Console/Network không có lỗi đỏ.
- Kiểm tra `git status` và `git diff` để chắc chắn:
  - Không sửa `database/init.sql`, `sample-agent.diff`, `.env.example`, `.gitignore`.
  - Không commit `.env`, `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`.
  - Cây làm việc sạch (`nothing to commit, working tree clean`).

### File dự kiến chạm tới
- Không sửa mã nguồn (chỉ sửa lỗi phát sinh nếu phát hiện trong bước kiểm tra cuối).

### Lệnh kiểm chứng và kết quả mong đợi
```bash
# 1) Build backend & frontend sạch lỗi
cd backend && .\gradlew.bat build
cd ..\frontend && npm run build

# 2) Khởi chạy backend sau khi nạp lại database/init.sql gốc, kiểm tra health & API chính
curl.exe -s "http://localhost:8080/api/health"
curl.exe -s "http://localhost:8080/api/orders?page=5&size=5"
curl.exe -s "http://localhost:8080/api/reports/ticket-sales?from=2026-12-09&to=2026-12-18"

# 3) Kiểm tra git sạch và không chạm các tệp cấm sửa
git status
git diff --stat -- starter-kit/eventtix-orders/database/init.sql starter-kit/sample-agent.diff starter-kit/eventtix-orders/.env.example starter-kit/eventtix-orders/.gitignore
```
- **Kết quả mong đợi:** Build backend & frontend pass 100%, Console trình duyệt không có lỗi đỏ, backend tự tạo bảng lịch sử trên `init.sql` gốc không lỗi, `git status` sạch.
