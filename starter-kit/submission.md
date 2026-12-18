# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 11
- **Họ và tên:**
- **Lớp:**
- **Link repository GitHub:**
- **Hệ điều hành:** (Windows / macOS)
- **Phiên bản Java, Node.js:**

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
(Lệnh hoặc thao tác đã chạy)
```

```text
(Kết quả)
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Thêm vé và lịch sử)

Ghi các ca: thêm 1–2 vé, thêm từ 3 vé, vượt sức chứa, vừa đủ sức chứa, thêm vé lần 3, số vé thêm sai, sự kiện diễn ra hôm nay, xem lịch sử.

```shell
(Lệnh hoặc thao tác đã chạy)
```

```text
(Kết quả)
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Thanh toán và báo cáo)

Ghi các ca: thanh toán không mã, dùng `TIX10`, giảm chạm mức tối đa, mã sai, `TIX10` cho đơn 1 vé, thanh toán đơn đã huỷ, huỷ đơn của sự kiện đổi giờ (theo quyết định của bạn), báo cáo một khoảng ngày, báo cáo sai tham số.

```shell
(Lệnh hoặc thao tác đã chạy)
```

```text
(Kết quả)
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
