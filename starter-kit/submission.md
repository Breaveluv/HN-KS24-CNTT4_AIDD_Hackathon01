# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 11
- **Họ và tên:** Nguyễn Việt Nam
- **Lớp:** K24-CNTT4
- **Link repository GitHub:** https://github.com/Breaveluv/HN-KS24-CNTT4_AIDD_Hackathon01
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** Java 17.0.12 (backend runtime) / Java 21.0.9, Node.js v22.23.5

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về hoàn vé khi sự kiện đổi giờ (mục 4.3):

```text
- Quy ước dự án: starter-kit/eventtix-orders/AGENTS.md
- Đặc tả nghiệp vụ: starter-kit/eventtix-orders/SPEC.md
- Kế hoạch 8 bước: starter-kit/eventtix-orders/PLAN.md
- Quyết định quy tắc tự quyết cho sự kiện đổi giờ (rescheduled = 1, mục 4.3):
  Xem tệp starter-kit/eventtix-orders/SPEC.md — mục "Phần 4: Quy tắc tự quyết cho sự kiện đổi giờ (rescheduled = 1, ví dụ sự kiện 2)".
  (Tóm tắt: Cho phép huỷ đơn PAID của sự kiện đổi giờ và hoàn 100% final_amount vào refund_amount; bỏ điều kiện còn từ 3 ngày miễn eventDate >= TODAY.)
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Phân trang, lọc loại vé, huỷ đơn)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: trang cuối với `size=5`, `page=0`, loại vé sai, huỷ đơn còn dưới 3 ngày, huỷ đơn không tồn tại).

```shell
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/health"
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/orders?page=5&size=5"
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/orders?page=6&size=5"
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/orders?page=0"
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/orders?ticketType=VIP&status=PAID"
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/orders?ticketType=GOLD"
curl.exe -s -w "`nHTTP %{http_code}`n" -X PATCH "http://localhost:8080/api/orders/1/cancel"
curl.exe -s -w "`nHTTP %{http_code}`n" -X PATCH "http://localhost:8080/api/orders/5/cancel"
curl.exe -s -w "`nHTTP %{http_code}`n" -X PATCH "http://localhost:8080/api/orders/999/cancel"
```

```text
=== HEALTH ===
{"ok":true,"today":"2026-12-19"}
HTTP 200
=== 4.1.1 page=5&size=5 ===
{"orders":[{"id":21,"event":{"id":5,"name":"Countdown Party 2027","eventDate":"2026-12-31","startTime":"21:00","standardPrice":500000,"vipPrice":1200000,"standardCapacity":25,"vipCapacity":6,"rescheduled":false},"customerName":"Quach Thi Mo","ticketType":"STANDARD","quantity":3,"ticketAmount":1500000,"status":"PAID","addCount":0,"addedFee":0,"discountCode":null,"discount":0,"finalAmount":1500000,"paidDate":"2026-12-17","refundAmount":0},{"id":22,"event":{"id":1,"name":"Hanoi Indie Night","eventDate":"2026-12-22","startTime":"19:30","standardPrice":300000,"vipPrice":700000,"standardCapacity":20,"vipCapacity":6,"rescheduled":false},"customerName":"Ung Van Kiet","ticketType":"STANDARD","quantity":2,"ticketAmount":600000,"status":"CANCELLED","addCount":0,"addedFee":0,"discountCode":null,"discount":0,"finalAmount":0,"paidDate":null,"refundAmount":0}],"page":5,"size":5,"totalItems":22,"totalPages":5}
HTTP 200
=== 4.1.2 page=6&size=5 ===
{"orders":[],"page":6,"size":5,"totalItems":22,"totalPages":5}
HTTP 200
=== 4.1.3 page=0 ===
{"error":"page must be >= 1"}
HTTP 400
=== 4.1.4 ticketType=VIP&status=PAID ===
{"orders":[{"id":10,"event":{"id":4,"name":"Comedy Open Mic","eventDate":"2026-12-21","startTime":"19:00","standardPrice":200000,"vipPrice":450000,"standardCapacity":12,"vipCapacity":4,"rescheduled":false},"customerName":"Ngo Bao Chau","ticketType":"VIP","quantity":2,"ticketAmount":900000,"status":"PAID","addCount":0,"addedFee":0,"discountCode":"TIX10","discount":90000,"finalAmount":810000,"paidDate":"2026-12-14","refundAmount":0},{"id":14,"event":{"id":5,"name":"Countdown Party 2027","eventDate":"2026-12-31","startTime":"21:00","standardPrice":500000,"vipPrice":1200000,"standardCapacity":25,"vipCapacity":6,"rescheduled":false},"customerName":"Cao Minh Tri","ticketType":"VIP","quantity":2,"ticketAmount":2400000,"status":"PAID","addCount":0,"addedFee":0,"discountCode":"TIX10","discount":150000,"finalAmount":2250000,"paidDate":"2026-12-16","refundAmount":0},{"id":15,"event":{"id":3,"name":"Startup Pitch Day","eventDate":"2026-12-19","startTime":"08:30","standardPrice":150000,"vipPrice":350000,"standardCapacity":30,"vipCapacity":8,"rescheduled":false},"customerName":"Phan Ngoc Han","ticketType":"VIP","quantity":4,"ticketAmount":1400000,"status":"PAID","addCount":0,"addedFee":0,"discountCode":null,"discount":0,"finalAmount":1400000,"paidDate":"2026-12-18","refundAmount":0},{"id":17,"event":{"id":6,"name":"UX Design Workshop","eventDate":"2026-12-17","startTime":"09:00","standardPrice":250000,"vipPrice":600000,"standardCapacity":20,"vipCapacity":5,"rescheduled":false},"customerName":"Kieu Anh Tuan","ticketType":"VIP","quantity":1,"ticketAmount":600000,"status":"PAID","addCount":0,"addedFee":0,"discountCode":null,"discount":0,"finalAmount":600000,"paidDate":"2026-12-09","refundAmount":0}],"page":1,"size":10,"totalItems":4,"totalPages":1}
HTTP 200
=== 4.1.5 ticketType=GOLD ===
{"error":"ticketType must be STANDARD or VIP"}
HTTP 400
=== 4.1.6 cancel #1 (valid, 3 days) ===
{"order":{"id":1,"event":{"id":1,"name":"Hanoi Indie Night","eventDate":"2026-12-22","startTime":"19:30","standardPrice":300000,"vipPrice":700000,"standardCapacity":20,"vipCapacity":6,"rescheduled":false},"customerName":"Nguyen Minh Anh","ticketType":"STANDARD","quantity":4,"ticketAmount":1200000,"status":"CANCELLED","addCount":0,"addedFee":0,"discountCode":null,"discount":0,"finalAmount":0,"paidDate":null,"refundAmount":0}}
HTTP 200
=== 4.1.7 cancel #5 (2 days < 3 -> 409) ===
{"error":"Orders can only be cancelled at least 3 days before the event"}
HTTP 409
=== 4.1.8 cancel #999 (not found -> 404) ===
{"error":"Order not found"}
HTTP 404
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Thêm vé và lịch sử)

Ghi các ca: thêm 1–2 vé, thêm từ 3 vé, vượt sức chứa, vừa đủ sức chứa, thêm vé lần 3, số vé thêm sai, sự kiện diễn ra hôm nay, xem lịch sử.

```shell
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/orders/8/add-tickets" -H "Content-Type: application/json" -d '{\"addedTickets\":1}'
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/orders/8/add-tickets" -H "Content-Type: application/json" -d '{\"addedTickets\":1}'
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/orders/7/add-tickets" -H "Content-Type: application/json" -d '{\"addedTickets\":4}'
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/orders/7/history"
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/orders/9/add-tickets" -H "Content-Type: application/json" -d '{\"addedTickets\":1}'
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/orders/7/add-tickets" -H "Content-Type: application/json" -d '{\"addedTickets\":0}'
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/orders/19/add-tickets" -H "Content-Type: application/json" -d '{\"addedTickets\":1}'
```

```text
=== 4.2.1 add 1 ticket to #8 (1-2 tickets + exact capacity 6/6) ===
{"order":{"id":8,"event":{"id":5,"name":"Countdown Party 2027","eventDate":"2026-12-31","startTime":"21:00","standardPrice":500000,"vipPrice":1200000,"standardCapacity":25,"vipCapacity":6,"rescheduled":false},"customerName":"Bui Thanh Mai","ticketType":"VIP","quantity":4,"ticketAmount":3600000,"status":"PENDING","addCount":1,"addedFee":1200000,"discountCode":null,"discount":0,"finalAmount":0,"paidDate":null,"refundAmount":0},"fee":1200000,"history":[{"id":1,"orderId":8,"quantityBefore":3,"quantityAfter":4,"addedTickets":1,"fee":1200000,"addedDate":"2026-12-19"}]}
HTTP 200
=== 4.2.2 add 1 more ticket to #8 (over capacity 7/6 -> 409) ===
{"error":"Not enough VIP seats left for this event"}
HTTP 409
=== 4.2.3 add 4 tickets to #7 (3+ tickets, 15% off from 3rd -> fee=1850000) ===
{"order":{"id":7,"event":{"id":5,"name":"Countdown Party 2027","eventDate":"2026-12-31","startTime":"21:00","standardPrice":500000,"vipPrice":1200000,"standardCapacity":25,"vipCapacity":6,"rescheduled":false},"customerName":"Hoang Duc Anh","ticketType":"STANDARD","quantity":10,"ticketAmount":3000000,"status":"PENDING","addCount":1,"addedFee":1850000,"discountCode":null,"discount":0,"finalAmount":0,"paidDate":null,"refundAmount":0},"fee":1850000,"history":[{"id":2,"orderId":7,"quantityBefore":6,"quantityAfter":10,"addedTickets":4,"fee":1850000,"addedDate":"2026-12-19"}]}
HTTP 200
=== 4.2.4 get history for #7 ===
{"orderId":7,"history":[{"id":2,"orderId":7,"quantityBefore":6,"quantityAfter":10,"addedTickets":4,"fee":1850000,"addedDate":"2026-12-19"}]}
HTTP 200
=== 4.2.5 add tickets 3rd time to #9 (addCount=2 -> 409) ===
{"error":"Tickets can be added at most 2 times per order"}
HTTP 409
=== 4.2.6 invalid addedTickets=0 -> 400 ===
{"error":"addedTickets must be an integer from 1 to 6"}
HTTP 400
=== 4.2.7 event takes place today (#19, 2026-12-19 == TODAY -> 409) ===
{"error":"Cannot add tickets on or after the event date"}
HTTP 409
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Thanh toán và báo cáo)

Ghi các ca: thanh toán không mã, dùng `TIX10`, giảm chạm mức tối đa, mã sai, `TIX10` cho đơn 1 vé, thanh toán đơn đã huỷ, huỷ đơn của sự kiện đổi giờ (theo quyết định của bạn), báo cáo một khoảng ngày, báo cáo sai tham số.

```shell
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/reports/ticket-sales?from=2026-12-09&to=2026-12-18"
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/reports/ticket-sales?from=2026-12-14&to=2026-12-16"
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/reports/ticket-sales?from=2026-12-20&to=2026-12-10"
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/orders/13/pay" -H "Content-Type: application/json" -d '{\"discountCode\":\"TIX10\"}'
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/orders/13/pay" -H "Content-Type: application/json" -d '{\"discountCode\":\"tix10\"}'
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/orders/13/pay" -H "Content-Type: application/json" -d '{}'
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/orders/20/pay" -H "Content-Type: application/json" -d '{\"discountCode\":\"TIX10\"}'
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/orders/7/pay" -H "Content-Type: application/json" -d '{\"discountCode\":\"TIX10\"}'
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/orders/12/pay" -H "Content-Type: application/json" -d '{}'
curl.exe -s -w "`nHTTP %{http_code}`n" -X PATCH "http://localhost:8080/api/orders/3/cancel"
curl.exe -s -w "`nHTTP %{http_code}`n" -X PATCH "http://localhost:8080/api/orders/6/cancel"
```

```text
=== 4.3.1 report 2026-12-09..2026-12-18 (init.sql baseline) ===
{"from":"2026-12-09","to":"2026-12-18","paidOrders":8,"discountedOrders":4,"discountRate":50,"revenue":9385000}
HTTP 200
=== 4.3.2 report 2026-12-14..2026-12-16 (2/3 -> 67%) ===
{"from":"2026-12-14","to":"2026-12-16","paidOrders":3,"discountedOrders":2,"discountRate":67,"revenue":3860000}
HTTP 200
=== 4.3.3 report invalid from > to -> 400 ===
{"error":"from must be before or equal to to"}
HTTP 400
=== 4.3.4 pay #13 with TIX10 (1 ticket -> 400) ===
{"error":"Discount code TIX10 requires at least 2 tickets"}
HTTP 400
=== 4.3.5 pay #13 with wrong code tix10 (case-sensitive -> 400) ===
{"error":"Invalid discount code"}
HTTP 400
=== 4.3.6 pay #13 no code (eventDate == TODAY -> 200) ===
{"order":{"id":13,"event":{"id":3,"name":"Startup Pitch Day","eventDate":"2026-12-19","startTime":"08:30","standardPrice":150000,"vipPrice":350000,"standardCapacity":30,"vipCapacity":8,"rescheduled":false},"customerName":"Mai Phuong Thao","ticketType":"VIP","quantity":1,"ticketAmount":350000,"status":"PAID","addCount":0,"addedFee":0,"discountCode":null,"discount":0,"finalAmount":350000,"paidDate":"2026-12-19","refundAmount":0},"subtotal":350000,"discount":0,"finalAmount":350000}
HTTP 200
=== 4.3.7 pay #20 with TIX10 (subtotal 800000 -> discount 80000, final 720000) ===
{"order":{"id":20,"event":{"id":4,"name":"Comedy Open Mic","eventDate":"2026-12-21","startTime":"19:00","standardPrice":200000,"vipPrice":450000,"standardCapacity":12,"vipCapacity":4,"rescheduled":false},"customerName":"To Gia Bao","ticketType":"STANDARD","quantity":4,"ticketAmount":400000,"status":"PAID","addCount":1,"addedFee":400000,"discountCode":"TIX10","discount":80000,"finalAmount":720000,"paidDate":"2026-12-19","refundAmount":0},"subtotal":800000,"discount":80000,"finalAmount":720000}
HTTP 200
=== 4.3.8 pay #7 with TIX10 (cap 150000) ===
{"order":{"id":7,"event":{"id":5,"name":"Countdown Party 2027","eventDate":"2026-12-31","startTime":"21:00","standardPrice":500000,"vipPrice":1200000,"standardCapacity":25,"vipCapacity":6,"rescheduled":false},"customerName":"Hoang Duc Anh","ticketType":"STANDARD","quantity":10,"ticketAmount":3000000,"status":"PAID","addCount":1,"addedFee":1850000,"discountCode":"TIX10","discount":150000,"finalAmount":4700000,"paidDate":"2026-12-19","refundAmount":0},"subtotal":4850000,"discount":150000,"finalAmount":4700000}
HTTP 200
=== 4.3.9 pay #12 (CANCELLED -> 409) ===
{"error":"Only PENDING orders can be paid"}
HTTP 409
=== 4.3.10 cancel #3 (PAID, event 2 rescheduled=1 -> 200, refundAmount=800000) ===
{"order":{"id":3,"event":{"id":2,"name":"Jazz by the Lake","eventDate":"2026-12-26","startTime":"20:00","standardPrice":400000,"vipPrice":900000,"standardCapacity":15,"vipCapacity":5,"rescheduled":true},"customerName":"Le Thu Ha","ticketType":"STANDARD","quantity":2,"ticketAmount":800000,"status":"CANCELLED","addCount":0,"addedFee":0,"discountCode":null,"discount":0,"finalAmount":800000,"paidDate":"2026-12-15","refundAmount":800000}}
HTTP 200
=== 4.3.11 cancel #6 (PAID, event 3 rescheduled=0 -> 409) ===
{"error":"Only PENDING orders can be cancelled"}
HTTP 409
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `TicketOrderService.java` (`listOrders`, dòng 245 trong diff): `int totalPages = (int) Math.ceil(totalItems / size);` | `totalItems` và `size` đều là kiểu `int` nên phép `totalItems / size` thực hiện chia nguyên (làm tròn xuống) trước khi gọi `Math.ceil`. Ví dụ với 22 đơn mẫu và `size = 5`: `22 / 5 = 4` → `totalPages = 4` thay vì `5` (và `size = 10` ra `2` thay vì `3`), khiến giao diện không chuyển được sang trang cuối để xem đơn `#21`, `#22`. | Ép kiểu sang số thực trước khi `Math.ceil` hoặc dùng công thức chia nguyên làm tròn lên: `int totalPages = totalItems == 0 ? 0 : (int) Math.ceil((double) totalItems / size);` (hoặc `(totalItems + size - 1) / size`). |
| 2 | `TicketOrderService.java` (`cancelOrder`, dòng 282 trong diff): `TicketOrder order = orderRepository.findById(orderId).get();` | Gọi `.get()` trực tiếp trên `Optional` rỗng khi không tìm thấy đơn sẽ ném `NoSuchElementException` (không được `GlobalExceptionHandler` xử lý) và trả về HTTP `500 Internal Server Error` thay vì `404 Not Found` với `{ "error": "..." }`. Ví dụ: huỷ đơn `#999` không tồn tại sẽ bị lỗi `500`. | Dùng hàm `findOrder(orderId)` (hoặc `.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"))`) để trả đúng mã `404` kèm JSON `{ "error": "..." }`. |
| 3 | `TicketOrderService.java` (`addTickets`, dòng 317–320 trong diff): `int fee = ticketPrice * addedTickets; if (addedTickets > FULL_PRICE_ADDED_TICKETS) { fee -= ticketPrice * ADDED_TICKET_DISCOUNT_PERCENT / 100; }` | Khi thêm từ 3 vé trở lên, mã chỉ trừ giảm giá 15% cho **đúng 1 vé** thay vì giảm 15% cho **mỗi vé từ vé thứ 3 trở đi** (`addedTickets - 2` vé). Ví dụ đơn `#7` (`STANDARD`, giá `500.000`) thêm `4` vé: mã lỗi tính `4 * 500.000 - 75.000 = 1.925.000` VND thay vì `2 * 500.000 + 2 * 425.000 = 1.850.000` VND (thu thừa `75.000` VND). | Tính riêng số vé đủ giá và số vé giảm 15%: `int fullCount = Math.min(addedTickets, FULL_PRICE_ADDED_TICKETS); int discCount = Math.max(0, addedTickets - FULL_PRICE_ADDED_TICKETS); int fee = fullCount * ticketPrice + discCount * (ticketPrice * (100 - ADDED_TICKET_DISCOUNT_PERCENT) / 100);`. |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
=== git log --oneline ===
1c8cb65 Step 7: implement React UI for ticketType filter, cancel, add-tickets/history, pay, and sales report
86c9cb2 Step 6: implement ticket sales report endpoint with strict date validation
20f3f5e Step 5: implement order payment with case-sensitive TIX10 discount and 150000 cap
5ca601c Step 4: implement add-tickets with 15% discount from 3rd ticket and ticket_order_history table
eb9a7be Step 3: implement order cancellation with 3-day rule and rescheduled event refund
abf5198 Step 2: add ticketType filter combined with status and pagination
8bc40fb Step 1: fix pagination calculation, validation 400, and remove hardcoded date fallback
a1187e1 Docs: add AGENTS.md, SPEC.md, and PLAN.md
52b0001 First

=== git diff --stat 52b0001..HEAD ===
 starter-kit/eventtix-orders/AGENTS.md              |  69 ++++
 starter-kit/eventtix-orders/PLAN.md                | 302 +++++++++++++++
 starter-kit/eventtix-orders/SPEC.md                | 188 ++++++++++
 .../com/eventtix/config/SchemaInitializer.java     |  32 ++
 .../com/eventtix/controller/ReportController.java  |  25 ++
 .../eventtix/controller/TicketOrderController.java |  34 +-
 .../java/com/eventtix/dto/AddTicketsRequest.java   |  10 +
 .../java/com/eventtix/dto/PayOrderRequest.java     |   8 +
 .../eventtix/exception/GlobalExceptionHandler.java |  14 +
 .../com/eventtix/model/TicketOrderHistory.java     |  51 +++
 .../repository/TicketOrderHistoryRepository.java   |   9 +
 .../eventtix/repository/TicketOrderRepository.java |   3 +
 .../com/eventtix/service/TicketOrderService.java   | 267 ++++++++++++-
 .../src/main/resources/application.properties      |   2 +-
 starter-kit/eventtix-orders/frontend/src/App.jsx   | 414 +++++++++++++++++++--
 .../eventtix-orders/frontend/src/api/ordersApi.js  |  43 ++-
 .../eventtix-orders/frontend/src/styles.css        |  14 +-
 17 files changed, 1433 insertions(+), 52 deletions(-)

=== git status ===
On branch main
nothing to commit, working tree clean

=== npm run build (trong frontend/) ===
> eventtix-frontend@1.0.0 build
> vite build

vite v5.4.21 building for production...
transforming...
✓ 32 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.42 kB │ gzip:  0.29 kB
dist/assets/index-CTIlD-gn.css    1.81 kB │ gzip:  0.74 kB
dist/assets/index-CI9O_j7M.js   154.06 kB │ gzip: 49.07 kB
✓ built in 454ms

Nhận xét phạm vi sửa: Không có tệp nào ngoài phạm vi bị sửa hoặc commit (database/init.sql, sample-agent.diff, .env, .env.example, .gitignore, backend/build/, backend/.gradle/, frontend/node_modules/ đều giữ nguyên/không bị commit).
```
