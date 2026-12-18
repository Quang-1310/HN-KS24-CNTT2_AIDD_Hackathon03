import { useEffect, useState } from "react";
import {
  cancelBooking,
  checkInBooking,
  createBooking,
  fetchBookings,
  fetchHealth,
  fetchMonthlyReport,
  fetchRescheduleHistory,
  fetchTrainers,
  markNoShow,
  rescheduleBooking,
} from "./api/bookingsApi";

const INITIAL_FORM = {
  trainerId: "1",
  memberName: "",
  sessionDate: "2026-12-24",
  startTime: "09:00",
};

const STATUS_LABELS = {
  BOOKED: "Đã đặt",
  CHECKED_IN: "Đã đến tập",
  CANCELLED: "Đã huỷ",
};

const CATEGORY_LABELS = {
  YOGA: "Yoga",
  BOXING: "Boxing",
  FITNESS: "Thể hình",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [trainers, setTrainers] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", category: "" });
  const [banner, setBanner] = useState(null);
  const [rescheduleTarget, setRescheduleTarget] = useState(null);
  const [rescheduleForm, setRescheduleForm] = useState({ newDate: "", newStartTime: "" });
  const [historyView, setHistoryView] = useState(null);
  const [cancelTarget, setCancelTarget] = useState(null);
  const [cancelledBy, setCancelledBy] = useState("MEMBER");
  const [reportMonth, setReportMonth] = useState("2026-12");
  const [monthlyReport, setMonthlyReport] = useState(null);

  async function refreshReport(targetMonth = reportMonth) {
    try {
      const data = await fetchMonthlyReport(targetMonth);
      setMonthlyReport(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, bookingsData] = await Promise.all([fetchHealth(), fetchBookings(nextFilters)]);
      setToday(healthData.today);
      setBookings(bookingsData.bookings);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshList();
    refreshReport("2026-12");
    fetchTrainers()
      .then((data) => setTrainers(data.trainers))
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createBooking({ ...form, trainerId: Number(form.trainerId) });
      setBanner({ type: "ok", text: `Đã đặt buổi #${data.booking.id}` });
      setForm(INITIAL_FORM);
      await Promise.all([refreshList(), refreshReport()]);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    const next = { ...filters, [field]: value };
    setFilters(next);
    refreshList(next);
  }

  async function handleCheckIn(bookingId) {
    try {
      await checkInBooking(bookingId);
      setBanner({ type: "ok", text: `Đã check-in buổi #${bookingId}` });
      await Promise.all([refreshList(), refreshReport()]);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openReschedule(booking) {
    setCancelTarget(null);
    setRescheduleTarget(booking);
    setRescheduleForm({ newDate: booking.sessionDate, newStartTime: booking.startTime });
  }

  async function handleRescheduleSubmit(event) {
    event.preventDefault();
    if (!rescheduleTarget) return;
    try {
      const data = await rescheduleBooking(rescheduleTarget.id, rescheduleForm);
      setBanner({ type: "ok", text: `Đã đổi lịch buổi #${rescheduleTarget.id} (phí: ${money(data.fee)})` });
      setHistoryView({ bookingId: rescheduleTarget.id, history: data.history });
      setRescheduleTarget(null);
      await Promise.all([refreshList(), refreshReport()]);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleViewHistory(bookingId) {
    try {
      const data = await fetchRescheduleHistory(bookingId);
      setHistoryView({ bookingId, history: data.history });
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openCancel(booking) {
    setRescheduleTarget(null);
    setCancelTarget(booking);
    setCancelledBy("MEMBER");
  }

  async function handleCancelSubmit(event) {
    event.preventDefault();
    if (!cancelTarget) return;
    try {
      const data = await cancelBooking(cancelTarget.id, cancelledBy);
      const b = data.booking;
      setBanner({
        type: "ok",
        text: `Đã huỷ buổi #${b.id} (${b.cancelledBy}) · Phạt ${money(b.cancelFee)} · Hoàn ${money(b.refundAmount)}`,
      });
      setCancelTarget(null);
      await Promise.all([refreshList(), refreshReport()]);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleNoShow(bookingId) {
    try {
      const data = await markNoShow(bookingId);
      const b = data.booking;
      setBanner({
        type: "ok",
        text: `Đã đánh dấu vắng mặt buổi #${b.id} · Phạt ${money(b.cancelFee)} · Hoàn ${money(b.refundAmount)}`,
      });
      await Promise.all([refreshList(), refreshReport()]);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleReportSubmit(event) {
    event.preventDefault();
    await refreshReport(reportMonth);
  }

  return (
    <div>
      <h1>FitSlot</h1>
      <div className="meta">Quản lý đặt buổi tập với huấn luyện viên · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Đặt buổi tập</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.trainerId} onChange={(e) => setForm({ ...form, trainerId: e.target.value })}>
            {trainers.map((trainer) => (
              <option key={trainer.id} value={trainer.id}>
                {trainer.name} - {CATEGORY_LABELS[trainer.category]} ({money(trainer.sessionPrice)}, {trainer.sessionMinutes} phút)
              </option>
            ))}
          </select>
          <input
            placeholder="Tên học viên"
            value={form.memberName}
            onChange={(e) => setForm({ ...form, memberName: e.target.value })}
          />
          <span />
          <label>
            Ngày tập <input type="date" value={form.sessionDate} onChange={(e) => setForm({ ...form, sessionDate: e.target.value })} />
          </label>
          <label>
            Giờ bắt đầu <input type="time" step="1800" value={form.startTime} onChange={(e) => setForm({ ...form, startTime: e.target.value })} />
          </label>
          <button type="submit">Đặt buổi</button>
        </form>
      </div>

      <div className="card">
        <div className="filter-row">
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select value={filters.category} onChange={(e) => changeFilter("category", e.target.value)}>
            <option value="">Tất cả loại lớp</option>
            {Object.entries(CATEGORY_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th><th>Huấn luyện viên</th><th>Loại</th><th>Học viên</th><th>Ngày</th><th>Giờ</th><th>Giá buổi</th><th>Đổi lịch</th><th>Trạng thái</th><th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {bookings.map((booking) => (
              <tr key={booking.id}>
                <td>{booking.id}</td>
                <td>{booking.trainer?.name}</td>
                <td>{CATEGORY_LABELS[booking.trainer?.category]}</td>
                <td>{booking.memberName}</td>
                <td>{booking.sessionDate}</td>
                <td>{booking.startTime} - {booking.endTime}</td>
                <td>{money(booking.price)}</td>
                <td>{booking.rescheduleCount > 0 ? `${booking.rescheduleCount} lần (${money(booking.rescheduleFee)})` : "0"}</td>
                <td>
                  <div>{STATUS_LABELS[booking.status] || booking.status}</div>
                  {booking.status === "CANCELLED" && (
                    <div className="sub-info">
                      Bên huỷ: {booking.cancelledBy} · Phạt {money(booking.cancelFee)} · Hoàn {money(booking.refundAmount)}
                    </div>
                  )}
                </td>
                <td>
                  <div className="actions-cell">
                    {booking.status === "BOOKED" && (
                      <>
                        <button type="button" onClick={() => handleCheckIn(booking.id)}>
                          Check-in
                        </button>
                        <button type="button" className="secondary" onClick={() => openReschedule(booking)}>
                          Đổi lịch
                        </button>
                        <button type="button" className="danger" onClick={() => openCancel(booking)}>
                          Huỷ buổi
                        </button>
                        {today !== "..." && booking.sessionDate < today && (
                          <button type="button" className="danger" onClick={() => handleNoShow(booking.id)}>
                            Vắng mặt
                          </button>
                        )}
                      </>
                    )}
                    <button type="button" className="secondary" onClick={() => handleViewHistory(booking.id)}>
                      Lịch sử
                    </button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {rescheduleTarget && (
        <div className="card">
          <h3>Đổi lịch buổi #{rescheduleTarget.id} ({rescheduleTarget.memberName} · {rescheduleTarget.trainer?.name})</h3>
          <form className="form-grid" onSubmit={handleRescheduleSubmit}>
            <label>
              Ngày mới{" "}
              <input
                type="date"
                value={rescheduleForm.newDate}
                onChange={(e) => setRescheduleForm({ ...rescheduleForm, newDate: e.target.value })}
              />
            </label>
            <label>
              Giờ mới{" "}
              <input
                type="time"
                step="1800"
                value={rescheduleForm.newStartTime}
                onChange={(e) => setRescheduleForm({ ...rescheduleForm, newStartTime: e.target.value })}
              />
            </label>
            <div className="actions-cell">
              <button type="submit">Xác nhận đổi lịch</button>
              <button type="button" className="secondary" onClick={() => setRescheduleTarget(null)}>
                Đóng
              </button>
            </div>
          </form>
        </div>
      )}

      {cancelTarget && (
        <div className="card">
          <h3>Huỷ buổi #{cancelTarget.id} ({cancelTarget.memberName} · {cancelTarget.sessionDate} {cancelTarget.startTime})</h3>
          <form className="form-grid" onSubmit={handleCancelSubmit}>
            <label>
              Bên huỷ{" "}
              <select value={cancelledBy} onChange={(e) => setCancelledBy(e.target.value)}>
                <option value="MEMBER">Học viên huỷ (MEMBER)</option>
                <option value="GYM">Phòng tập huỷ (GYM)</option>
              </select>
            </label>
            <div className="actions-cell">
              <button type="submit" className="danger">Xác nhận huỷ</button>
              <button type="button" className="secondary" onClick={() => setCancelTarget(null)}>
                Đóng
              </button>
            </div>
          </form>
        </div>
      )}

      {historyView && (
        <div className="card">
          <div className="filter-row" style={{ justifyContent: "space-between", alignItems: "center" }}>
            <h3 style={{ margin: 0 }}>Lịch sử đổi lịch – Buổi #{historyView.bookingId}</h3>
            <button type="button" className="secondary" onClick={() => setHistoryView(null)}>
              Đóng
            </button>
          </div>
          {historyView.history.length === 0 ? (
            <p className="meta" style={{ marginBottom: 0 }}>Chưa có lịch sử đổi lịch được lưu cho buổi này.</p>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Lần</th><th>Lịch cũ</th><th>Lịch mới</th><th>Phí đổi lịch</th><th>Ngày thực hiện</th>
                </tr>
              </thead>
              <tbody>
                {historyView.history.map((item, idx) => (
                  <tr key={item.id}>
                    <td>{idx + 1}</td>
                    <td>{item.oldDate} {item.oldStartTime}</td>
                    <td>{item.newDate} {item.newStartTime}</td>
                    <td>{money(item.fee)}</td>
                    <td>{item.rescheduledDate}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      <div className="card">
        <h3>Báo cáo theo tháng</h3>
        <form className="filter-row" onSubmit={handleReportSubmit}>
          <input
            type="month"
            value={reportMonth}
            onChange={(e) => {
              setReportMonth(e.target.value);
              if (/^\d{4}-\d{2}$/.test(e.target.value)) {
                refreshReport(e.target.value);
              }
            }}
          />
          <button type="submit">Xem báo cáo</button>
        </form>
        {monthlyReport && (
          <table>
            <thead>
              <tr>
                <th>Loại lớp</th><th>Số buổi đã tập (CHECKED_IN)</th><th>Số buổi bị huỷ (CANCELLED)</th><th>Doanh thu</th>
              </tr>
            </thead>
            <tbody>
              {monthlyReport.categories.map((row) => (
                <tr key={row.category}>
                  <td>{CATEGORY_LABELS[row.category] || row.category}</td>
                  <td>{row.checkedInCount}</td>
                  <td>{row.cancelledCount}</td>
                  <td>{money(row.revenue)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
}
