# SPEC.md — Đặc tả yêu cầu hệ thống EventTix Orders

Tài liệu đặc tả các quy tắc nghiệp vụ, API, lược đồ dữ liệu và ca kiểm thử cho dự án `eventtix-orders`.
Mọi triển khai phải tuân thủ đồng thời `AGENTS.md` và các quy tắc dưới đây:
- Mọi lỗi trả về dạng `{ "error": "..." }` với mã HTTP `400` (dữ liệu sai), `404` (không tìm thấy), `409` (vi phạm trạng thái hoặc quy tắc nghiệp vụ).
- Mọi giá trị tiền tệ là **số nguyên VND**, không dùng số thực.
- Ngày hệ thống `TODAY` lấy từ biến môi trường `EVENTTIX_TODAY` trong `.env` (không viết cứng ngày `2026-12-19` trong mã).

---

## Phần 1: Phân trang, lọc theo loại vé và huỷ đơn (Mục 4.1)

### 1.1. Lọc và phân trang danh sách đơn — `GET /api/orders`

| Hạng mục | Quy tắc chi tiết | Mã HTTP / Kết quả |
| --- | --- | --- |
| Tham số lọc `ticketType` | Tuỳ chọn. Chấp nhận `STANDARD` hoặc `VIP` (có thể kết hợp với `status`, `page`, `size`). Nếu truyền giá trị khác (không rỗng) → từ chối. | Hợp lệ: `200 OK`; Sai giá trị: `400 Bad Request` |
| Tham số lọc `status` | Giữ nguyên hành vi hiện có (`PENDING`, `PAID`, `CANCELLED`; sai → `400`). Kết hợp AND với `ticketType`. | Hợp lệ: `200 OK`; Sai giá trị: `400 Bad Request` |
| Kiểm tra `page` và `size` | `page` và `size` phải là số nguyên. `page >= 1`, `1 <= size <= 50`. Nếu không phải số nguyên, `page < 1`, hoặc `size` ngoài khoảng `1–50` → từ chối. | Sai: `400 Bad Request` |
| Tính `totalItems` và `totalPages` | Tính **sau khi lọc** theo `status` và `ticketType`. Công thức: `totalPages = ceil(totalItems / size)` (khi `totalItems = 0` thì `totalPages = 0`). | `200 OK` |
| Cắt dữ liệu theo trang | Trang `p` lấy từ đơn thứ `(p - 1) * size + 1` đến `min(p * size, totalItems)` (sắp xếp theo `id` tăng dần). | `200 OK` |
| Trang vượt quá `totalPages` | Nếu `page > totalPages` (bao gồm trường hợp không có đơn nào khớp bộ lọc) → trả về danh sách `orders: []`, giữ nguyên `page`, `size`, `totalItems`, `totalPages`. | `200 OK` |

### 1.2. Huỷ đơn đặt vé — `PATCH /api/orders/{id}/cancel`

> **Endpoint chọn dùng:** `PATCH /api/orders/{id}/cancel` (không cần request body).

| Hạng mục | Quy tắc chi tiết | Mã HTTP / Kết quả |
| --- | --- | --- |
| Tồn tại đơn | Không tìm thấy đơn theo `id`. | `404 Not Found` |
| Trạng thái đơn | Mặc định chỉ cho phép huỷ đơn ở trạng thái `PENDING`. Đơn `PAID` hoặc `CANCELLED` bị từ chối (ngoại lệ cho đơn `PAID` của sự kiện đổi giờ tuân theo **Phần 4**). | Sai trạng thái: `409 Conflict` |
| Điều kiện thời gian | Chỉ được huỷ khi `eventDate - TODAY >= 3` (ngày). Nếu `eventDate - TODAY < 3` → từ chối (ngoại lệ nếu có tuân theo **Phần 4**). | `< 3` ngày: `409 Conflict` |
| Hành động cập nhật | **Không xoá** dòng trong bảng `ticket_orders`. Chỉ cập nhật `status = CANCELLED` (và `refund_amount` nếu thuộc quy tắc ở Phần 4). | `200 OK`, trả về đơn đã cập nhật |

### 1.3. Ca kiểm thử Phần 1 (với `TODAY = 2026-12-19`)

| Ca kiểm | Yêu cầu | Dữ liệu đầu vào / Ngữ cảnh | Kết quả mong đợi |
| --- | --- | --- | --- |
| Huỷ đơn hợp lệ (đúng biên 3 ngày) | `PATCH /api/orders/1/cancel` | Đơn `#1`, sự kiện `1` (`2026-12-22`), `PENDING`. `2026-12-22 - 2026-12-19 = 3 >= 3`. | `200 OK`, `status = CANCELLED`, bản ghi vẫn tồn tại trong DB. |
| Huỷ đơn sát ngày (< 3 ngày) | `PATCH /api/orders/5/cancel` | Đơn `#5`, sự kiện `4` (`2026-12-21`), `PENDING`. `2026-12-21 - 2026-12-19 = 2 < 3`. | `409 Conflict`, `{ "error": "..." }`, đơn giữ nguyên `PENDING`. |
| Lọc `ticketType` sai | `GET /api/orders?ticketType=GOLD` | Giá trị không thuộc `{STANDARD, VIP}`. | `400 Bad Request`, `{ "error": "..." }`. |
| Phân trang sai tham số | `GET /api/orders?page=0&size=10` hoặc `size=51` hoặc `page=abc` | Tham số ngoài phạm vi hoặc không phải số nguyên. | `400 Bad Request`, `{ "error": "..." }`. |
| Trang vượt `totalPages` | `GET /api/orders?page=99&size=10` | `page > totalPages`. | `200 OK`, `orders: []`. |

---

## Phần 2: Thêm vé và lịch sử thêm vé (Mục 4.2)

### 2.1. Quy tắc thêm vé — `POST /api/orders/{id}/add-tickets`

Request body: `{ "addedTickets": n }`

| Hạng mục | Quy tắc chi tiết | Mã HTTP / Kết quả |
| --- | --- | --- |
| Kiểm tra `addedTickets` | Bắt buộc có, phải là **số nguyên** trong khoảng `1–6`. Thiếu trường, `null`, không phải số nguyên, `< 1`, hoặc `> 6` → từ chối. | Sai: `400 Bad Request` |
| Tồn tại đơn | Không tìm thấy đơn theo `id`. | `404 Not Found` |
| Trạng thái đơn | Chỉ áp dụng cho đơn `PENDING`. Đơn `PAID` hoặc `CANCELLED` → từ chối. | Sai: `409 Conflict` |
| Điều kiện ngày sự kiện | Chỉ thêm vé khi sự kiện chưa diễn ra: `eventDate > TODAY`. Nếu `eventDate <= TODAY` → từ chối. | `<= TODAY`: `409 Conflict` |
| Giới hạn số lần thêm | Mỗi đơn chỉ được thêm tối đa 2 lần (`addCount < 2`). Nếu `addCount >= 2` → từ chối lần thứ 3. | `addCount >= 2`: `409 Conflict` |
| Kiểm tra sức chứa | `(tổng quantity các đơn PENDING và PAID cùng event_id và cùng ticket_type, đã gồm đơn hiện tại) + addedTickets <= capacity` của loại vé đó (`standard_capacity` hoặc `vip_capacity`). Bằng đúng `capacity` được phép. Đơn `CANCELLED` **không** tính vào sức chứa. Nếu vượt → từ chối, giữ nguyên đơn. | Vượt sức chứa: `409 Conflict` |
| Công thức tính phí (`fee`) | Trong **mỗi lần thêm**: 2 vé đầu tính 100% đơn giá loại vé (`unitPrice`); từ vé thứ 3 trở đi của lần đó mỗi vé giảm 15%. | Số nguyên VND |
| Quy định làm tròn phí | Làm tròn **xuống** đến đồng nguyên (chia nguyên): giá mỗi vé giảm 15% = `(unitPrice * 85) / 100`. Tổng `fee = min(n, 2) * unitPrice + max(n - 2, 0) * ((unitPrice * 85) / 100)`. | Số nguyên VND |
| Cập nhật đơn & ghi lịch sử | Khi thành công (trong cùng giao dịch): `quantity += addedTickets`, `addCount += 1`, `addedFee += fee`, và thêm 1 bản ghi vào `ticket_order_history`. | `200 OK` |
| Cấu trúc Response | Trả về JSON gồm: `order` (đơn sau khi cập nhật), `fee` (phí của lần thêm này), và `history` (danh sách lịch sử thêm vé của đơn này). | `200 OK` |

### 2.2. Lược đồ bảng lịch sử — `ticket_order_history`

Bảng phải được tự động tạo khi backend khởi động bằng `CREATE TABLE IF NOT EXISTS ticket_order_history (...)` (theo quy ước mục 8 trong `AGENTS.md`).

| Tên cột | Kiểu dữ liệu | Ràng buộc & Ý nghĩa |
| --- | --- | --- |
| `id` | `BIGINT` | `AUTO_INCREMENT PRIMARY KEY` |
| `order_id` | `BIGINT` | `NOT NULL`, khoá ngoại (`FOREIGN KEY`) tham chiếu `ticket_orders(id)` |
| `quantity_before` | `INT` | `NOT NULL` — Số vé của đơn trước khi thêm |
| `quantity_after` | `INT` | `NOT NULL` — Số vé của đơn sau khi thêm (`quantity_before + added_tickets`) |
| `added_tickets` | `INT` | `NOT NULL` — Số vé thêm trong lần này (`1–6`) |
| `fee` | `INT` | `NOT NULL` — Phí phát sinh của lần thêm này (số nguyên VND) |
| `added_date` | `DATE` | `NOT NULL` — Ngày thực hiện thêm vé (`TODAY`) |

### 2.3. Ca kiểm thử Phần 2 (với `TODAY = 2026-12-19`)

| Ca kiểm | Yêu cầu | Dữ liệu đầu vào / Ngữ cảnh | Kết quả mong đợi |
| --- | --- | --- | --- |
| Thêm 4 vé có giảm 15% từ vé thứ 3 | `POST /api/orders/7/add-tickets` body `{ "addedTickets": 4 }` | Đơn `#7`, sự kiện `5` (`2026-12-31`, `STANDARD`, đơn giá `500.000`, `capacity = 25`), `PENDING`, `quantity = 6`, `addCount = 0`. Sức chứa đang giữ: `#7(6) + #21(3) = 9`, `9 + 4 = 13 <= 25`. | `200 OK`, `fee = 2 * 500.000 + 2 * 425.000 = 1.850.000`, `order.quantity = 10`, `order.addCount = 1`, `order.addedFee = 1.850.000`, `history` có 1 dòng mới. |
| Đã thêm đủ 2 lần | `POST /api/orders/9/add-tickets` body `{ "addedTickets": 1 }` | Đơn `#9`, `PENDING`, `addCount = 2`. | `409 Conflict`, `{ "error": "..." }`. |
| Sự kiện diễn ra hôm nay (`eventDate == TODAY`) | `POST /api/orders/19/add-tickets` body `{ "addedTickets": 1 }` | Đơn `#19`, sự kiện `3` (`2026-12-19 == TODAY`), `PENDING`. | `409 Conflict`, `{ "error": "..." }`. |
| Vượt sức chứa | Thêm số vé vượt quá `capacity` còn lại của loại vé | Tổng vé `PENDING + PAID + addedTickets > capacity`. | `409 Conflict`, đơn giữ nguyên. |
| `addedTickets` không hợp lệ | Body `{ "addedTickets": 0 }`, `{ "addedTickets": 7 }`, `{}` | Ngoài khoảng `1–6` hoặc thiếu. | `400 Bad Request`, `{ "error": "..." }`. |

---

## Phần 3: Thanh toán và báo cáo doanh thu (Mục 4.3)

### 3.1. Thanh toán đơn — `POST /api/orders/{id}/pay`

Request body (tuỳ chọn): `{ "discountCode": "..." }` (có thể bỏ trống chuỗi, `null`, hoặc không gửi body).

| Hạng mục | Quy tắc chi tiết | Mã HTTP / Kết quả |
| --- | --- | --- |
| Tồn tại đơn | Không tìm thấy đơn theo `id`. | `404 Not Found` |
| Trạng thái đơn | Chỉ áp dụng cho đơn `PENDING`. Đơn `PAID` hoặc `CANCELLED` → từ chối (đơn `PAID` không thanh toán lại, không thêm vé, không huỷ). | Sai: `409 Conflict` |
| Điều kiện ngày sự kiện | Chỉ thanh toán khi `eventDate >= TODAY`. Nếu `eventDate < TODAY` → từ chối. Khi `eventDate == TODAY` **vẫn được phép** thanh toán. | `< TODAY`: `409 Conflict` |
| Tính `subtotal` | `subtotal = ticketAmount + addedFee` (số nguyên VND). | Số nguyên VND |
| Kiểm tra `discountCode` | Phân biệt hoa thường (case-sensitive). Nếu không gửi, `null`, hoặc chuỗi rỗng `""` → không áp mã (`discount = 0`, `discountCode = null`). Nếu là `"TIX10"` nhưng `quantity < 2` → từ chối. Nếu là bất kỳ mã nào khác (kể cả `"tix10"`) → từ chối. | Mã sai hoặc không đủ điều kiện: `400 Bad Request` |
| Công thức tính `discount` | Với mã `"TIX10"` và `quantity >= 2`: giảm 10% `subtotal`, làm tròn **xuống** đến đồng nguyên (`subtotal * 10 / 100`), tối đa `150.000` VND: `discount = min((subtotal * 10) / 100, 150000)`. | Số nguyên VND |
| Cập nhật đơn | `finalAmount = subtotal - discount`. Lưu `discountCode` (`"TIX10"` hoặc `null`), `discount`, `final_amount`, `status = PAID`, `paid_date = TODAY`. | `200 OK` |
| Cấu trúc Response | Trả về JSON gồm: `order` (đơn đã cập nhật), `subtotal`, `discount`, `finalAmount`. | `200 OK` |

### 3.2. Báo cáo bán vé — `GET /api/reports/ticket-sales?from=YYYY-MM-DD&to=YYYY-MM-DD`

| Hạng mục | Quy tắc chi tiết | Mã HTTP / Kết quả |
| --- | --- | --- |
| Tham số `from`, `to` | Bắt buộc có cả hai, định dạng hợp lệ `YYYY-MM-DD`, và `from <= to`. Thiếu tham số, ngày không hợp lệ (ví dụ `2026-02-30`), hoặc `from > to` → từ chối. | Sai: `400 Bad Request` |
| Phạm vi lọc đơn | Chỉ tính các đơn có `status = PAID` và `from <= paid_date <= to` (**tính cả hai ngày biên**). | `200 OK` |
| `paidOrders` | Tổng số đơn `PAID` thoả mãn điều kiện. | Số nguyên (`>= 0`) |
| `discountedOrders` | Số đơn trong tập trên có `discount > 0`. | Số nguyên (`>= 0`) |
| `discountRate` | Tỷ lệ phần trăm đơn có giảm giá, làm tròn đến **số nguyên gần nhất**: `Math.round(discountedOrders * 100.0 / paidOrders)`. Nếu `paidOrders == 0` → `discountRate = 0`. | Số nguyên (`0–100`) |
| `revenue` | Tổng `final_amount` của các đơn trong tập trên (số nguyên VND). Nếu `paidOrders == 0` → `revenue = 0`. | Số nguyên VND |

### 3.3. Ca kiểm thử Phần 3 (với `TODAY = 2026-12-19`)

| Ca kiểm | Yêu cầu | Dữ liệu đầu vào / Ngữ cảnh | Kết quả mong đợi |
| --- | --- | --- | --- |
| Thanh toán có mã `TIX10` chưa chạm trần | `POST /api/orders/20/pay` body `{ "discountCode": "TIX10" }` | Đơn `#20`, `quantity = 4`, `ticketAmount = 400.000`, `addedFee = 400.000` (`subtotal = 800.000`), sự kiện `4` (`2026-12-21`). | `200 OK`, `subtotal = 800.000`, `discount = 80.000`, `finalAmount = 720.000`, `status = PAID`, `paidDate = 2026-12-19`. |
| Thanh toán có mã `TIX10` chạm trần 150.000 | `POST /api/orders/7/pay` body `{ "discountCode": "TIX10" }` (trước khi thêm vé) | Đơn `#7`, `quantity = 6`, `ticketAmount = 3.000.000`, `addedFee = 0` (`subtotal = 3.000.000`). | `200 OK`, `subtotal = 3.000.000`, `discount = 150.000`, `finalAmount = 2.850.000`. |
| Mã `TIX10` cho đơn 1 vé | `POST /api/orders/13/pay` body `{ "discountCode": "TIX10" }` | Đơn `#13`, `quantity = 1`, sự kiện `3` (`2026-12-19 == TODAY`). | `400 Bad Request`, `{ "error": "..." }`. |
| Thanh toán đúng ngày sự kiện (`eventDate == TODAY`) | `POST /api/orders/13/pay` body `{}` | Đơn `#13`, `quantity = 1`, sự kiện `3` (`2026-12-19 == TODAY`). | `200 OK`, `discount = 0`, `finalAmount = 350.000`, `status = PAID`. |
| Thanh toán sự kiện đã qua (`eventDate < TODAY`) | `POST /api/orders/11/pay` body `{}` | Đơn `#11`, sự kiện `6` (`2026-12-17 < 2026-12-19`). | `409 Conflict`, `{ "error": "..." }`. |
| Báo cáo khoảng không có đơn | `GET /api/reports/ticket-sales?from=2026-01-01&to=2026-01-31` | Không có đơn `PAID` nào trong khoảng. | `200 OK`, `paidOrders = 0`, `discountedOrders = 0`, `discountRate = 0`, `revenue = 0`. |
| Báo cáo `from > to` | `GET /api/reports/ticket-sales?from=2026-12-20&to=2026-12-10` | Khoảng ngày đảo ngược. | `400 Bad Request`, `{ "error": "..." }`. |

---

## Phần 4: Quy tắc tự quyết cho sự kiện đổi giờ (`rescheduled = 1`, ví dụ sự kiện 2)

| Hạng mục | Nội dung quyết định |
| --- | --- |
| **Câu hỏi** | Khi sự kiện bị ban tổ chức đổi giờ (`rescheduled = 1`), khách hàng đã thanh toán (`PAID`) hoặc chưa thanh toán (`PENDING`) có được huỷ đơn không, được hoàn bao nhiêu vào `refund_amount`, và có còn bị ràng buộc điều kiện trước 3 ngày không? |
| **Quyết định** | - **Cho phép huỷ đơn `PAID`** của sự kiện đổi giờ (`rescheduled = 1`), chuyển `status = CANCELLED` và **hoàn 100% `final_amount`** vào `refund_amount` (`refund_amount = final_amount`). Đơn `PENDING` của sự kiện đổi giờ vẫn huỷ được với `refund_amount = 0`. Đơn `CANCELLED` vẫn trả `409`.<br>- **Bỏ điều kiện `eventDate - TODAY >= 3`** đối với sự kiện đổi giờ (`rescheduled = 1`): chỉ cần sự kiện chưa qua (`eventDate >= TODAY`) là được huỷ; nếu `eventDate < TODAY` thì vẫn trả `409`. |
| **Lý do** | Lỗi đổi lịch thuộc về ban tổ chức nên khách hàng cần được bảo vệ quyền lợi hoàn 100% tiền vé và không bị ràng buộc mốc 3 ngày miễn sự kiện chưa kết thúc. |
| **Ca kiểm** | - Đơn `#3` (sự kiện `2` — *Jazz by the Lake*, `rescheduled = 1`, `eventDate = 2026-12-26`, `status = PAID`, `finalAmount = 800.000`): gọi `PATCH /api/orders/3/cancel` → `200 OK`, `status = CANCELLED`, `refundAmount = 800000`.<br>- Huỷ lại đơn `#3` lần 2 → `409 Conflict`.<br>- Đơn `#6` (sự kiện `3`, `rescheduled = 0`, `status = PAID`): gọi `PATCH /api/orders/6/cancel` → `409 Conflict`. |

---

## Phần 5: Phạm vi không làm

| Hạng mục ngoài phạm vi | Ghi chú |
| --- | --- |
| Không xoá dòng trong MySQL | Huỷ đơn chỉ đổi `status = CANCELLED`, tuyệt đối không chạy `DELETE`. |
| Không làm đăng nhập / phân quyền | Không thêm authentication, JWT hay user accounts. |
| Không tích hợp hoàn tiền thật | Chỉ ghi nhận giá trị số nguyên vào cột `refund_amount` (nếu có). |
| Không thêm loại vé mới | Chỉ hỗ trợ `STANDARD` và `VIP`. |
| Không sửa `database/init.sql` | Giữ nguyên tệp khởi tạo dữ liệu mẫu; bảng mới tự tạo bằng `CREATE TABLE IF NOT EXISTS`. |
| Không sửa các API có sẵn ngoài phần yêu cầu | Bảo toàn hành vi hiện có của `GET /api/events`, `GET /api/orders` (các tham số cũ), `POST /api/orders`. |

---

## Danh sách các trường hợp biên cần kiểm tra lại trước khi bắt đầu

| STT | Nhóm | Trường hợp biên | Hành vi mong đợi |
| --- | --- | --- | --- |
| 1 | Phần 1 — Phân trang & lọc | `ticketType` khác `STANDARD`/`VIP` (ví dụ `vip`, `GOLD`) | `400 Bad Request` |
| 2 | Phần 1 — Phân trang & lọc | `page` hoặc `size` không phải số nguyên, `page < 1`, `size < 1`, `size > 50` | `400 Bad Request` |
| 3 | Phần 1 — Phân trang & lọc | `page = 1`, `size = 1` và `size = 50` (biên hợp lệ) | `200 OK` |
| 4 | Phần 1 — Phân trang & lọc | `page > totalPages` hoặc kết quả lọc có `0` đơn (`totalItems = 0`, `totalPages = 0`) | `200 OK`, `orders: []` |
| 5 | Phần 1 — Huỷ đơn | `eventDate - TODAY == 3` (đúng biên 3 ngày, ca `#1`) | `200 OK`, đổi thành `CANCELLED` |
| 6 | Phần 1 — Huỷ đơn | `eventDate - TODAY == 2` (dưới biên 3 ngày, ca `#5`) hoặc sự kiện đã qua | `409 Conflict` |
| 7 | Phần 1 — Huỷ đơn | Huỷ đơn không tồn tại | `404 Not Found` |
| 8 | Phần 1 — Huỷ đơn | Huỷ đơn `CANCELLED` hoặc đơn `PAID` của sự kiện không đổi giờ | `409 Conflict` |
| 9 | Phần 2 — Thêm vé | `addedTickets` thiếu, `null`, không phải số nguyên, `< 1`, `> 6` | `400 Bad Request` |
| 10 | Phần 2 — Thêm vé | `addedTickets = 1` và `addedTickets = 6` (biên hợp lệ) | `200 OK` (nếu thoả các điều kiện khác) |
| 11 | Phần 2 — Thêm vé | `addedTickets = 2` (chưa áp giảm 15%) vs `addedTickets >= 3` (giảm 15% từ vé thứ 3, làm tròn xuống đến đồng) | Tính đúng `fee` nguyên VND |
| 12 | Phần 2 — Thêm vé | `eventDate == TODAY` hoặc `eventDate < TODAY` | `409 Conflict` |
| 13 | Phần 2 — Thêm vé | `addCount == 2` (thêm lần thứ 3, ca `#9`) | `409 Conflict` |
| 14 | Phần 2 — Thêm vé | Tổng vé `PENDING + PAID + addedTickets == capacity` (chạm đúng sức chứa) | `200 OK` (được phép) |
| 15 | Phần 2 — Thêm vé | Tổng vé `PENDING + PAID + addedTickets > capacity` (đơn `CANCELLED` không tính) | `409 Conflict`, đơn giữ nguyên |
| 16 | Phần 2 — Thêm vé | Thêm vé cho đơn `PAID` hoặc `CANCELLED`, hoặc đơn không tồn tại | `409 Conflict` / `404 Not Found` |
| 17 | Phần 3 — Thanh toán | `eventDate == TODAY` (ca `#13`, `#19`) | `200 OK` (vẫn cho thanh toán) |
| 18 | Phần 3 — Thanh toán | `eventDate < TODAY` (ca `#11`) | `409 Conflict` |
| 19 | Phần 3 — Thanh toán | `discountCode` không gửi, `null`, hoặc chuỗi rỗng `""` | `200 OK`, `discount = 0` |
| 20 | Phần 3 — Thanh toán | `discountCode = "tix10"` (sai hoa thường) hoặc mã lạ | `400 Bad Request` |
| 21 | Phần 3 — Thanh toán | `discountCode = "TIX10"` với `quantity == 1` (ca `#13`) vs `quantity >= 2` | `quantity == 1` → `400`; `quantity >= 2` → `200` |
| 22 | Phần 3 — Thanh toán | `10% subtotal <= 150.000` (ca `#20`) vs `10% subtotal > 150.000` (chạm trần `150.000`, ca `#7`) | Tính đúng `discount`, làm tròn xuống đến đồng |
| 23 | Phần 3 — Thanh toán | Thanh toán lại đơn `PAID`, hoặc thanh toán đơn `CANCELLED`, hoặc đơn không tồn tại | `409 Conflict` / `404 Not Found` |
| 24 | Phần 3 — Báo cáo | Thiếu `from` hoặc `to`, sai định dạng ngày, ngày không tồn tại, hoặc `from > to` | `400 Bad Request` |
| 25 | Phần 3 — Báo cáo | `from == to` và đơn có `paid_date == from` hoặc `paid_date == to` (tính cả 2 biên) | `200 OK`, được tính vào báo cáo |
| 26 | Phần 3 — Báo cáo | Không có đơn `PAID` nào trong khoảng | `200 OK`, `paidOrders = 0`, `discountedOrders = 0`, `discountRate = 0`, `revenue = 0` |
| 27 | Phần 4 — Sự kiện đổi giờ | Chờ người dùng tự điền quyết định và ca kiểm cho `rescheduled = 1` | Theo quyết định tại Phần 4 |
