# Quy ước dự án FitSlot Booking (`fitslot-booking`)

Tài liệu này quy định các chuẩn kỹ thuật, quy tắc nghiệp vụ nền và tiêu chí kiểm chứng áp dụng xuyên suốt quá trình phát triển bằng AI Agent cho Đề bài 03 – Hackathon 01.

---

## 1. Cấu trúc mã nguồn & Ngôn ngữ đặt tên

1. **Ngôn ngữ đặt tên:** Tất cả tên tệp, lớp, phương thức, biến, bảng, cột CSDL, enum và đường dẫn API mới phải dùng **tiếng Anh có nghĩa**, theo đúng convention hiện có:
   - Java Backend (`fitslot-booking/backend/src/main/java/com/fitslot/`):
     - `controller/`: chỉ xử lý nhận HTTP request, trả response (`ResponseEntity` / `Map`), không chứa logic nghiệp vụ.
     - `service/`: chứa toàn bộ validate nghiệp vụ, tính phí, kiểm tra trùng giờ và transaction.
     - `repository/`: giao tiếp Spring Data JPA (`JpaRepository`).
     - `model/`: JPA `@Entity` và `enum`.
     - `dto/`: Request/Response DTO tách biệt rõ ràng.
     - `exception/`: sử dụng `ApiException` và `GlobalExceptionHandler`.
   - React Frontend (`fitslot-booking/frontend/src/`):
     - `src/api/bookingsApi.js`: tập trung toàn bộ hàm gọi `fetch("/api/...")` qua `parseResponse`.
     - `src/App.jsx` (và các component con trong `src/components/` nếu tách): xử lý state, form, hiển thị dữ liệu và thông báo lỗi bằng tiếng Việt thân thiện với nhân viên lễ tân.
2. **Định danh CSDL:** Tên bảng và cột MySQL dùng `snake_case` (ví dụ: `reschedule_history`, `booking_id`, `old_date`, `old_start_time`, `new_date`, `new_start_time`, `rescheduled_date`).

---

## 2. Quy ước kỹ thuật & Nghiệp vụ kiểm chứng được

| Hạng mục | Quy ước bắt buộc | Cách kiểm chứng |
|---|---|---|
| **Ngày hệ thống (`TODAY`)** | Luôn lấy qua `BookingService.getToday()` (đọc từ `FITSLOT_TODAY` trong `.env`, mặc định `2026-12-22`). Tuyệt đối **không** dùng `LocalDate.now()` và không sửa `FITSLOT_TODAY`. | Tìm kiếm trong `backend/src/` đảm bảo không xuất hiện `LocalDate.now()`. Gọi `GET /api/health` trả về `"today": "2026-12-22"`. |
| **Tiền tệ & Làm tròn** | Tiền là số nguyên `int` (đơn vị VND). Mọi phép tính phí % phải làm tròn đến hàng nghìn: phần lẻ $\ge 500$ làm tròn lên, $< 500$ bỏ (công thức `((amount + 500) / 1000) * 1000` hoặc tương đương cho số không âm). | Kiểm tra hàm helper dùng chung `roundToThousand(long)` với các ca biên: `18500 -> 19000`, `18499 -> 18000`, `37000 -> 37000`. |
| **Định dạng lỗi HTTP** | Mọi lỗi nghiệp vụ ném `ApiException(HttpStatus, message)` để trả JSON chuẩn `{"error": "..."}` với mã `400` (dữ liệu đầu vào sai/thiếu), `404` (không tìm thấy thực thể), `409` (vi phạm trạng thái hoặc quy tắc nghiệp vụ). | Gọi API bằng `curl.exe -i` cho các ca lỗi, kiểm tra HTTP status code đúng `400`/`404`/`409` và JSON body có khóa `"error"`. |
| **Khung giờ & Trùng lịch** | Giờ mở cửa `06:00` – `22:00`, phút bắt đầu `00` hoặc `30`, kết thúc `= startTime + trainer.sessionMinutes <= 22:00`. Dùng lại `BookingService.parseStrictDate`, `parseStartTime`, `timesOverlap`. Chỉ `BOOKED` và `CHECKED_IN` giữ giờ HLV. | Đặt hoặc đổi lịch nối tiếp đúng giờ kết thúc (`09:00–10:30` và `10:30–12:00`) thành công; trùng 30 phút trả `409`; buổi `CANCELLED` không chặn. |
| **Không hardcode dữ liệu mẫu** | Không viết cứng `id`, ngày, giờ, giá tiền hay danh sách HLV cố định trong mã nguồn. Mọi tính toán lấy động từ DB (`trainers`, `bookings`). | Code review & chạy thử với dữ liệu mới tự tạo (HLV/giá/ngày khác `init.sql`). |
| **Tự động khởi tạo schema MySQL** | `database/init.sql` sẽ xóa toàn bộ `fitslot_db` mỗi lần nạp lại. Bảng mới bắt buộc khai báo bằng JPA `@Entity` kết hợp `spring.jpa.hibernate.ddl-auto=update` để tự tạo lại khi Backend khởi động. | Dừng Backend → nạp lại `database/init.sql` → chạy `.\gradlew.bat bootRun` → bảng mới tự tồn tại và thao tác được ngay. |

---

## 3. Quy tắc bảo vệ tệp, Git và phạm vi sửa đổi

1. **Tệp cấm sửa:**
   - `sample-agent.diff` (chỉ đọc để phản biện ở Mục 4.4).
   - `fitslot-booking/database/init.sql` (giữ nguyên dữ liệu gốc).
   - Giá trị `FITSLOT_TODAY=2026-12-22` trong `.env` và `.env.example`.
2. **Tệp cấm đưa lên Git:** `.env`, `fitslot-booking/backend/build/`, `fitslot-booking/backend/.gradle/`, `fitslot-booking/frontend/node_modules/`.
3. **Quy trình làm việc theo bước:**
   - Thực hiện từng chặng nhỏ (4.1 → 4.2 → 4.3), kiểm chứng thật bằng `curl.exe` và trình duyệt trước khi commit.
   - Sau mỗi chặng phải chạy được `npm run build` ở `frontend/` không lỗi và `git status` sạch các tệp không liên quan.

