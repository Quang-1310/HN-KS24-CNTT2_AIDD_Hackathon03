# Kế hoạch thực hiện từng bước – FitSlot Booking

Kế hoạch chia nhỏ theo từng chặng nghiệp vụ. Chỉ chuyển bước khi đã chạy kiểm chứng thực tế thành công.

---

## Bước 1: Chuẩn bị tài liệu & Chốt kiến trúc (Chặng 1)
- **Công việc:** Hoàn thiện `docs/conventions.md`, `docs/spec.md`, `docs/plan.md`; điền đường dẫn tài liệu và vị trí quy tắc tự quyết vào Mục 1 của `submission.md`.
- **Cách kiểm chứng:** Đối chiếu lại với Mục 4.5 và Mục 6 thang điểm (đủ quy ước kiểm chứng được, đặc tả có biên + out-of-scope + quy tắc vắng mặt, kế hoạch có cách kiểm).
- **Git:** Commit mốc tài liệu (`docs: add project conventions, spec, and step plan`).

## Bước 2: Triển khai Mục 4.1 – Thứ tự danh sách, Lọc loại lớp & Check-in
- **Backend:**
  - Sửa `BookingRepository` để `GET /api/bookings` sắp xếp đúng `sessionDate ASC, startTime ASC, id ASC`.
  - Cập nhật `BookingService.listBookings(status, category)` và `BookingController.listBookings`: hỗ trợ lọc kết hợp `status` + `category`, validate `category` hợp lệ (`400` nếu sai).
  - Thêm `POST /api/bookings/{id}/check-in` trong `BookingController` & `BookingService.checkIn(id)`.
- **Frontend:**
  - Cập nhật `fetchBookings({ status, category })` và thêm `checkInBooking(id)` trong `frontend/src/api/bookingsApi.js`.
  - Thêm dropdown lọc loại lớp và nút **Check-in** trong `frontend/src/App.jsx`.
- **Cách kiểm chứng:**
  - `curl.exe` kiểm tra `GET /api/bookings` (buổi `#18` ngày `2026-11-12` đứng đầu, không còn `#12` ở đầu), lọc kết hợp `?status=BOOKED&category=YOGA`, lỗi `category=INVALID` (`400`).
  - `curl.exe -X POST` check-in buổi `#1` (`TODAY = 2026-12-22`, `BOOKED` → `200` `CHECKED_IN`), check-in lại `#1` (`409`), check-in buổi `#2` khác ngày (`409`), check-in `#999` (`404`).
  - Kiểm tra thao tác lọc và Check-in trên UI, F5 còn trạng thái mới.
- **Git:** Commit mốc 4.1 (`feat: fix booking order, add category filter and check-in`).

## Bước 3: Triển khai Mục 4.2 – Đổi lịch có tính phí & Lưu lịch sử
- **Backend & MySQL:**
  - Tạo entity `RescheduleHistory` (`@Table(name = "reschedule_history")`), `RescheduleHistoryRepository`, DTO `RescheduleRequest` và `RescheduleResponse`.
  - Thêm helper `roundToThousand(long)` và `calculateRescheduleFee(int price, LocalTime newStartTime)` trong `BookingService`.
  - Cài đặt `rescheduleBooking(id, request)` và `getRescheduleHistory(id)` cùng endpoint `POST /api/bookings/{id}/reschedule` và `GET /api/bookings/{id}/reschedules`.
- **Frontend:**
  - Thêm `rescheduleBooking(id, payload)` và `fetchRescheduleHistory(id)` trong `bookingsApi.js`.
  - Thêm nút **Đổi lịch** (form nhập `newDate`, `newStartTime`), nút **Lịch sử** (xem danh sách các lần đổi của buổi) trong `App.jsx`.
- **Cách kiểm chứng:**
  - `curl.exe` kiểm tra đủ các ca: đổi `#8` sang `07:00` (`18500 -> 19000`), đổi sang `12:00` và `16:30` (20%), đổi sang `17:00` (30%), đổi `#5` sang `12-23 10:00` trùng `#4` (`409`), đổi `#5` sang `12-23 10:30` nối tiếp (`200`), đổi `#9` lần 3 (`409`), đổi `#1` hôm nay (`409`), đổi `#11` đã check-in (`409`), `newDate`/`newStartTime` sai hoặc trùng cũ (`400`), `GET .../reschedules` trả đúng lịch sử sau khi lưu MySQL.
  - Thao tác trên UI và tải lại trang (F5) vẫn xem được lịch sử đổi lịch.
- **Git:** Commit mốc 4.2 (`feat: implement booking reschedule with fee and history`).

## Bước 4: Triển khai Mục 4.3 – Huỷ buổi, Vắng mặt & Báo cáo tháng
- **Backend:**
  - Tạo DTO `CancelBookingRequest`, `MonthlyCategoryReport`, `MonthlyReportResponse`.
  - Cài đặt `cancelBooking(id, request)` (`POST /api/bookings/{id}/cancel`), `markNoShow(id)` (`POST /api/bookings/{id}/no-show`), `getMonthlyReport(month)` (`GET /api/reports/monthly?month=YYYY-MM`).
- **Frontend:**
  - Thêm `cancelBooking(id, cancelledBy)`, `markNoShow(id)`, `fetchMonthlyReport(month)` trong `bookingsApi.js`.
  - Thêm thao tác **Huỷ buổi** (chọn `MEMBER`/`GYM`), nút **Vắng mặt** (cho buổi `BOOKED` có `sessionDate < TODAY`), và khu vực **Báo cáo theo tháng** hiển thị 3 loại lớp trong `App.jsx`.
- **Cách kiểm chứng:**
  - `curl.exe` kiểm tra: `MEMBER` huỷ trước 1–2 ngày (30%), đúng ngày (50%), $\ge 3$ ngày (0%), `GYM` huỷ buổi đã đổi lịch (hoàn `price + rescheduleFee`), `cancelledBy` sai (`400`), huỷ buổi đã `CHECKED_IN` (`409`), check-in/đổi lịch buổi đã `CANCELLED` (`409`), `no-show` buổi `#14` (`200`, phạt 100%, hoàn 0) và `no-show` buổi tương lai (`409`).
  - Kiểm tra `GET /api/reports/monthly?month=2026-12`, `2026-11`, tháng trống `2026-10`, và `month=bad` (`400`).
  - Kiểm tra toàn bộ trên giao diện React.
- **Git:** Commit mốc 4.3 (`feat: implement booking cancellation, no-show, and monthly report`).

## Bước 5: Phản biện mã agent (`sample-agent.diff`)
- **Công việc:** Đọc kỹ `sample-agent.diff` (không sửa file), đối chiếu mục 3 và mục 4 đề bài để tìm đúng 3 lỗi sai quy tắc nghiệp vụ; ghi bảng phân tích (đoạn mã lỗi, hậu quả + ví dụ dữ liệu mẫu, cách sửa đúng) vào Mục 5 của `submission.md`.
- **Cách kiểm chứng:** Kiểm tra từng lỗi có đủ 3 cột: trích đoạn chính xác từ `sample-agent.diff`, ví dụ tính toán đúng trên dữ liệu mẫu `init.sql`, và cách sửa khớp code chuẩn.

## Bước 6: Kiểm thử tổng thể trên dữ liệu gốc, Build & Bàn giao
- **Công việc:**
  - Dừng Backend → nạp lại `database/init.sql` gốc → chạy lại `.\gradlew.bat bootRun`.
  - Chạy lại toàn bộ kịch bản kiểm chứng (cả `curl.exe` và thao tác trên trình duyệt với DevTools Console mở để chắc chắn không có lỗi đỏ) và ghi kết quả thật vào Mục 2, 3, 4 của `submission.md`.
  - Chạy `npm run build` trong `frontend/`.
  - Kiểm tra `git log --oneline`, `git diff --stat <commit-đầu> HEAD`, `git status`, `git ls-files` (đảm bảo không có `.env`, `build/`, `.gradle/`, `node_modules/`), ghi vào Mục 6 của `submission.md` và commit hoàn tất.
- **Cách kiểm chứng:** `npm run build` thành công, `git status` sạch, đẩy lên GitHub và kiểm tra lại trực tuyến.

