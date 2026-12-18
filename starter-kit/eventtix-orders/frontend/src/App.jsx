import { useEffect, useState } from "react";
import {
  addTickets,
  cancelOrder,
  createOrder,
  fetchEvents,
  fetchHealth,
  fetchOrderHistory,
  fetchOrders,
  fetchTicketSalesReport,
  payOrder,
} from "./api/ordersApi";

const STATUS_LABELS = {
  PENDING: "Chờ thanh toán",
  PAID: "Đã thanh toán",
  CANCELLED: "Đã huỷ",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [events, setEvents] = useState([]);
  const [orders, setOrders] = useState([]);
  const [paging, setPaging] = useState({ page: 1, totalPages: 0, totalItems: 0 });
  const [form, setForm] = useState({
    eventId: "",
    customerName: "",
    ticketType: "STANDARD",
    quantity: "1",
  });
  const [filters, setFilters] = useState({ status: "", ticketType: "", page: 1, size: 10 });
  const [banner, setBanner] = useState(null);

  // Add-tickets modal/panel state
  const [addingOrder, setAddingOrder] = useState(null);
  const [addedTicketsInput, setAddedTicketsInput] = useState("1");

  // History panel state
  const [historyPanel, setHistoryPanel] = useState(null);

  // Payment panel state
  const [payingOrder, setPayingOrder] = useState(null);
  const [discountCodeInput, setDiscountCodeInput] = useState("");

  // Sales report state
  const [reportRange, setReportRange] = useState({ from: "", to: "" });
  const [reportData, setReportData] = useState(null);

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, ordersData] = await Promise.all([fetchHealth(), fetchOrders(nextFilters)]);
      setToday(healthData.today);
      setOrders(ordersData.orders);
      setPaging({ page: ordersData.page, totalPages: ordersData.totalPages, totalItems: ordersData.totalItems });
      setReportRange((prev) =>
        prev.from || prev.to ? prev : { from: healthData.today, to: healthData.today }
      );
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshList();
    fetchEvents()
      .then((data) => {
        setEvents(data.events);
        if (data.events.length > 0) {
          setForm((prev) => (prev.eventId ? prev : { ...prev, eventId: String(data.events[0].id) }));
        }
      })
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createOrder({ ...form, eventId: Number(form.eventId), quantity: Number(form.quantity) });
      setBanner({ type: "ok", text: `Đã tạo đơn #${data.order.id}` });
      setForm({
        eventId: events.length > 0 ? String(events[0].id) : "",
        customerName: "",
        ticketType: "STANDARD",
        quantity: "1",
      });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    const next = { ...filters, [field]: value, page: field === "page" ? value : 1 };
    setFilters(next);
    refreshList(next);
  }

  async function handleCancel(order) {
    try {
      const data = await cancelOrder(order.id);
      const refundNote =
        data.order.refundAmount > 0 ? ` · Hoàn tiền: ${money(data.order.refundAmount)}` : "";
      setBanner({ type: "ok", text: `Đã huỷ đơn #${data.order.id}${refundNote}` });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleAddTicketsSubmit(event) {
    event.preventDefault();
    if (!addingOrder) return;
    try {
      const data = await addTickets(addingOrder.id, Number(addedTicketsInput));
      setBanner({
        type: "ok",
        text: `Đơn #${data.order.id} đã thêm ${addedTicketsInput} vé · Phí lần này: ${money(data.fee)}`,
      });
      setHistoryPanel({ orderId: data.order.id, customerName: data.order.customerName, items: data.history });
      setAddingOrder(null);
      setAddedTicketsInput("1");
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleViewHistory(order) {
    try {
      const data = await fetchOrderHistory(order.id);
      setHistoryPanel({ orderId: order.id, customerName: order.customerName, items: data.history });
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handlePaySubmit(event) {
    event.preventDefault();
    if (!payingOrder) return;
    try {
      const data = await payOrder(payingOrder.id, discountCodeInput.trim());
      setBanner({
        type: "ok",
        text: `Đã thanh toán đơn #${data.order.id} · Tạm tính: ${money(data.subtotal)} · Giảm: ${money(data.discount)} · Thực thu: ${money(data.finalAmount)}`,
      });
      setPayingOrder(null);
      setDiscountCodeInput("");
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleFetchReport(event) {
    event.preventDefault();
    try {
      const data = await fetchTicketSalesReport(reportRange.from, reportRange.to);
      setReportData(data);
      setBanner(null);
    } catch (err) {
      setReportData(null);
      setBanner({ type: "err", text: err.message });
    }
  }

  return (
    <div>
      <h1>EventTix</h1>
      <div className="meta">Quản lý đơn vé sự kiện · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo đơn vé</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.eventId} onChange={(e) => setForm({ ...form, eventId: e.target.value })}>
            {events.map((item) => (
              <option key={item.id} value={item.id}>
                {item.name} ({item.eventDate}){item.rescheduled ? " [Đổi giờ]" : ""}
              </option>
            ))}
          </select>
          <input
            placeholder="Tên khách"
            value={form.customerName}
            onChange={(e) => setForm({ ...form, customerName: e.target.value })}
          />
          <span />
          <select value={form.ticketType} onChange={(e) => setForm({ ...form, ticketType: e.target.value })}>
            <option value="STANDARD">STANDARD</option>
            <option value="VIP">VIP</option>
          </select>
          <label>
            Số vé{" "}
            <input
              type="number"
              min="1"
              max="6"
              value={form.quantity}
              onChange={(e) => setForm({ ...form, quantity: e.target.value })}
            />
          </label>
          <button type="submit">Tạo đơn</button>
        </form>
      </div>

      <div className="card">
        <div className="filter-row">
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
          <select value={filters.ticketType} onChange={(e) => changeFilter("ticketType", e.target.value)}>
            <option value="">Tất cả loại vé</option>
            <option value="STANDARD">STANDARD</option>
            <option value="VIP">VIP</option>
          </select>
          <label>
            Số đơn mỗi trang{" "}
            <select value={filters.size} onChange={(e) => changeFilter("size", Number(e.target.value))}>
              <option value={5}>5</option>
              <option value={10}>10</option>
              <option value={20}>20</option>
            </select>
          </label>
        </div>

        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>ID</th>
                <th>Sự kiện</th>
                <th>Ngày</th>
                <th>Khách</th>
                <th>Loại vé</th>
                <th>Số vé</th>
                <th>Tạm tính / Thực thu</th>
                <th>Trạng thái</th>
                <th>Thao tác</th>
              </tr>
            </thead>
            <tbody>
              {orders.length === 0 ? (
                <tr>
                  <td colSpan="9" style={{ textAlign: "center", color: "#64748b" }}>
                    Không có đơn nào phù hợp.
                  </td>
                </tr>
              ) : (
                orders.map((order) => (
                  <tr key={order.id}>
                    <td>{order.id}</td>
                    <td>
                      {order.event?.name}
                      {order.event?.rescheduled && <span className="badge warn">Đổi giờ</span>}
                    </td>
                    <td>{order.event?.eventDate}</td>
                    <td>{order.customerName}</td>
                    <td>{order.ticketType}</td>
                    <td>
                      {order.quantity}
                      {order.addCount > 0 && <div className="sub">Đã thêm: {order.addCount} lần</div>}
                    </td>
                    <td>
                      {order.status === "PAID" ? (
                        <>
                          <div>{money(order.finalAmount)}</div>
                          {order.discount > 0 && (
                            <div className="sub">
                              Mã {order.discountCode} (-{money(order.discount)})
                            </div>
                          )}
                        </>
                      ) : (
                        <>
                          <div>{money(order.ticketAmount + order.addedFee)}</div>
                          {order.refundAmount > 0 && <div className="sub">Hoàn: {money(order.refundAmount)}</div>}
                        </>
                      )}
                    </td>
                    <td>{STATUS_LABELS[order.status] || order.status}</td>
                    <td>
                      <div className="actions">
                        <button
                          type="button"
                          className="secondary small"
                          disabled={order.status !== "PENDING"}
                          onClick={() => {
                            setAddingOrder(order);
                            setAddedTicketsInput("1");
                            setPayingOrder(null);
                          }}
                        >
                          Thêm vé
                        </button>
                        <button
                          type="button"
                          className="secondary small"
                          onClick={() => handleViewHistory(order)}
                        >
                          Lịch sử
                        </button>
                        <button
                          type="button"
                          className="small"
                          disabled={order.status !== "PENDING"}
                          onClick={() => {
                            setPayingOrder(order);
                            setDiscountCodeInput("");
                            setAddingOrder(null);
                          }}
                        >
                          Thanh toán
                        </button>
                        <button
                          type="button"
                          className="danger small"
                          disabled={order.status === "CANCELLED"}
                          onClick={() => handleCancel(order)}
                        >
                          Huỷ
                        </button>
                      </div>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        <div className="filter-row pager">
          <button
            className="secondary"
            disabled={paging.page <= 1}
            onClick={() => changeFilter("page", paging.page - 1)}
          >
            Trang trước
          </button>
          <span>
            Trang {paging.page}/{paging.totalPages} · {paging.totalItems} đơn
          </span>
          <button
            className="secondary"
            disabled={paging.page >= paging.totalPages}
            onClick={() => changeFilter("page", paging.page + 1)}
          >
            Trang sau
          </button>
        </div>
      </div>

      {addingOrder && (
        <div className="card">
          <h3>
            Thêm vé cho đơn #{addingOrder.id} — {addingOrder.customerName} ({addingOrder.ticketType})
          </h3>
          <form className="filter-row" onSubmit={handleAddTicketsSubmit}>
            <label>
              Số vé thêm (1–6){" "}
              <input
                type="number"
                min="1"
                max="6"
                value={addedTicketsInput}
                onChange={(e) => setAddedTicketsInput(e.target.value)}
              />
            </label>
            <button type="submit">Xác nhận thêm vé</button>
            <button type="button" className="secondary" onClick={() => setAddingOrder(null)}>
              Đóng
            </button>
          </form>
        </div>
      )}

      {payingOrder && (
        <div className="card">
          <h3>
            Thanh toán đơn #{payingOrder.id} — {payingOrder.customerName} (Tạm tính:{" "}
            {money(payingOrder.ticketAmount + payingOrder.addedFee)})
          </h3>
          <form className="filter-row" onSubmit={handlePaySubmit}>
            <input
              placeholder="Mã giảm giá (vd: TIX10, tuỳ chọn)"
              value={discountCodeInput}
              onChange={(e) => setDiscountCodeInput(e.target.value)}
            />
            <button type="submit">Xác nhận thanh toán</button>
            <button type="button" className="secondary" onClick={() => setPayingOrder(null)}>
              Đóng
            </button>
          </form>
        </div>
      )}

      {historyPanel && (
        <div className="card">
          <div className="panel-header">
            <h3>
              Lịch sử thêm vé — Đơn #{historyPanel.orderId} ({historyPanel.customerName})
            </h3>
            <button type="button" className="secondary small" onClick={() => setHistoryPanel(null)}>
              Đóng
            </button>
          </div>
          {historyPanel.items.length === 0 ? (
            <div className="meta">Đơn này chưa có bản ghi lịch sử thêm vé nào trong bảng lịch sử.</div>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Ngày thêm</th>
                  <th>Số vé trước</th>
                  <th>Số vé thêm</th>
                  <th>Số vé sau</th>
                  <th>Phí thêm</th>
                </tr>
              </thead>
              <tbody>
                {historyPanel.items.map((item) => (
                  <tr key={item.id}>
                    <td>{item.id}</td>
                    <td>{item.addedDate}</td>
                    <td>{item.quantityBefore}</td>
                    <td>+{item.addedTickets}</td>
                    <td>{item.quantityAfter}</td>
                    <td>{money(item.fee)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      <div className="card">
        <h3>Báo cáo bán vé theo ngày thanh toán</h3>
        <form className="filter-row" onSubmit={handleFetchReport}>
          <label>
            Từ ngày{" "}
            <input
              type="date"
              value={reportRange.from}
              onChange={(e) => setReportRange({ ...reportRange, from: e.target.value })}
            />
          </label>
          <label>
            Đến ngày{" "}
            <input
              type="date"
              value={reportRange.to}
              onChange={(e) => setReportRange({ ...reportRange, to: e.target.value })}
            />
          </label>
          <button type="submit">Xem báo cáo</button>
        </form>

        {reportData && (
          <div className="stats-grid">
            <div className="stat-box">
              <div className="stat-label">Đơn đã thanh toán</div>
              <div className="stat-value">{reportData.paidOrders}</div>
            </div>
            <div className="stat-box">
              <div className="stat-label">Đơn dùng mã giảm giá</div>
              <div className="stat-value">{reportData.discountedOrders}</div>
            </div>
            <div className="stat-box">
              <div className="stat-label">Tỷ lệ dùng mã</div>
              <div className="stat-value">{reportData.discountRate}%</div>
            </div>
            <div className="stat-box">
              <div className="stat-label">Doanh thu</div>
              <div className="stat-value">{money(reportData.revenue)}</div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
