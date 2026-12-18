# Đặc tả nghiệp vụ & Thiết kế – FitSlot Booking

## 1. Phạm vi công việc

### Trong phạm vi (In-scope)
1. **Mục 4.1:** Sửa lỗi thứ tự danh sách `GET /api/bookings`, bổ sung lọc theo loại lớp (`category`), chức năng Check-in và giao diện tương ứng.
2. **Mục 4.2:** Chức năng Đổi lịch buổi tập có tính phí theo khung giờ mới, lưu lịch sử vào MySQL (`reschedule_history`) và xem lịch sử trên giao diện.
3. **Mục 4.3:** Chức năng Huỷ buổi tập (`MEMBER` / `GYM`) có tính phạt & hoàn tiền, **quy tắc tự quyết cho học viên vắng mặt**, báo cáo thống kê doanh thu theo tháng và giao diện tương ứng.

### Ngoài phạm vi (Out-of-scope – Không làm)
- Không xây dựng đăng nhập, phân quyền tài khoản hay quản lý hồ sơ học viên riêng.
- Không thêm CRUD (thêm/sửa/xoá) huấn luyện viên.
- Không cho phép đổi huấn luyện viên hoặc thay đổi giá gốc `price` của buổi tập khi đổi lịch.
- Không tích hợp cổng thanh toán trực tuyến; các khoản phí/hoàn tiền chỉ lưu và hiển thị trên hệ thống.
- Không chỉnh sửa `fitslot-booking/database/init.sql` và `sample-agent.diff`.

---

## 2. Thiết kế Cơ sở dữ liệu bổ sung

### Bảng `reschedule_history` (tự tạo qua JPA `@Entity`)
| Cột | Kiểu dữ liệu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| `id` | `BIGINT` | PK, `AUTO_INCREMENT` | Mã lịch sử |
| `booking_id` | `BIGINT` | `NOT NULL`, FK → `bookings(id)` | Buổi tập được đổi lịch |
| `old_date` | `DATE` | `NOT NULL` | Ngày tập trước khi đổi |
| `old_start_time` | `TIME` | `NOT NULL` | Giờ bắt đầu trước khi đổi |
| `new_date` | `DATE` | `NOT NULL` | Ngày tập mới |
| `new_start_time` | `TIME` | `NOT NULL` | Giờ bắt đầu mới |
| `fee` | `INT` | `NOT NULL` | Phí đổi lịch của lần đổi này (VND) |
| `rescheduled_date` | `DATE` | `NOT NULL` | Ngày thực hiện đổi (`TODAY`) |

---

## 3. Đặc tả chi tiết từng nhóm chức năng

### 3.1. Mục 4.1 – Thứ tự danh sách, lọc theo loại lớp và Check-in

#### A. Danh sách & Lọc buổi tập (`GET /api/bookings`)
- **Query params (tùy chọn):**
  - `status`: rỗng hoặc thuộc `{BOOKED, CHECKED_IN, CANCELLED}`. Khác → `400 Bad Request`.
  - `category`: rỗng hoặc thuộc `{YOGA, BOXING, FITNESS}` (loại lớp của HLV). Khác → `400 Bad Request`.
- **Thứ tự sắp xếp bắt buộc:** `sessionDate ASC`, cùng ngày thì `startTime ASC`, cùng ngày và cùng giờ thì `id ASC` (áp dụng cả khi có hoặc không có bộ lọc).
- **Trường hợp biên:**
  - Bộ lọc `status=BOOKED&category=YOGA`: chỉ trả buổi `BOOKED` của HLV loại `YOGA`, vẫn đúng thứ tự ngày → giờ → id.
  - Không truyền tham số hoặc truyền chuỗi rỗng `""`: không lọc trường đó.
  - Truyền `category=PILATES` → `400` `{"error": "Invalid category filter"}`.
- **Giao diện:** Thêm ô `<select>` chọn loại lớp (`Tất cả loại lớp`, `Yoga`, `Boxing`, `Thể hình`) cạnh ô chọn trạng thái; thay đổi một ô phải giữ nguyên giá trị lọc của ô còn lại.

#### B. Check-in buổi tập (`POST /api/bookings/{id}/check-in`)
- **Thứ tự kiểm tra & mã lỗi:**
  1. Không tìm thấy `id` → `404` (`Booking not found`).
  2. `booking.status != BOOKED` (`CHECKED_IN` hoặc `CANCELLED`) → `409`.
  3. `!booking.sessionDate.equals(TODAY)` (ngày tập khác `2026-12-22`, kể cả quá khứ hoặc tương lai) → `409`.
- **Kết quả thành công (`200 OK`):** Đổi `status` thành `CHECKED_IN`, lưu DB, trả về `{"booking": <Booking>}`.
- **Giao diện:** Nút **Check-in** trên dòng buổi tập `BOOKED` (hoặc hiển thị thông báo lỗi rõ ràng nếu gọi vào buổi khác ngày `TODAY`).

---

### 3.2. Mục 4.2 – Đổi lịch buổi tập có tính phí và lưu lịch sử

#### A. Đổi lịch (`POST /api/bookings/{id}/reschedule`)
- **Request Body:** `{ "newDate": "YYYY-MM-DD", "newStartTime": "HH:mm" }`
- **Thứ tự kiểm tra & mã lỗi:**
  1. Không tìm thấy `id` → `404`.
  2. `booking.status != BOOKED` (`CHECKED_IN` hoặc `CANCELLED`) → `409`.
  3. Hạn đổi: `!booking.sessionDate.isAfter(TODAY)` (tức `sessionDate <= TODAY`) → `409`.
  4. Số lần đổi: `booking.rescheduleCount >= 2` → `409`.
  5. Kiểm tra `newDate`: đúng định dạng `YYYY-MM-DD`, là ngày có thật, `newDate.isAfter(TODAY)` và `!newDate.isAfter(booking.sessionDate.plusDays(7))`. Sai → `400`.
  6. Kiểm tra `newStartTime`: đúng `HH:mm`, phút `00` hoặc `30`, bắt đầu $\ge$ `06:00` và kết thúc `= newStartTime + trainer.sessionMinutes <= 22:00`. Sai → `400`.
  7. Ngày và giờ mới trùng hệt ngày và giờ cũ (`newDate.equals(oldDate) && newStartTime.equals(oldStartTime)`) → `400`.
  8. Trùng giờ HLV: kiểm tra các buổi khác (`other.id != booking.id`) của cùng `trainer.id` vào `newDate` có trạng thái trong `{BOOKED, CHECKED_IN}`. Nếu `timesOverlap(newStart, newEnd, otherStart, otherEnd)` → `409`.
- **Công thức tính phí đổi lịch (trên `booking.price` gốc, theo `newStartTime`):**
  - `newStartTime < 12:00`: **10%**
  - `12:00 <= newStartTime < 17:00`: **20%**
  - `newStartTime >= 17:00`: **30%**
  - Làm tròn đến nghìn đồng ($\ge 500$ lên, $< 500$ bỏ).
- **Cập nhật khi thành công (`200 OK`, `@Transactional`):**
  - Lưu bản ghi mới vào `reschedule_history` (`oldDate`, `oldStartTime`, `newDate`, `newStartTime`, `fee`, `rescheduledDate = TODAY`).
  - Cập nhật `booking`: `sessionDate = newDate`, `startTime = newStartTime`, `rescheduleCount += 1`, `rescheduleFee += fee`.
  - Trả về `{"booking": <Booking>, "fee": <int>, "history": <List<RescheduleHistory>>}` (danh sách lịch sử của buổi đó xếp theo thứ tự thực hiện).
- **Xem lịch sử (`GET /api/bookings/{id}/reschedules`):**
  - Không tìm thấy `id` → `404`.
  - Trả về `{"history": <List<RescheduleHistory>>}` để giao diện hiển thị lại sau khi tải lại trang.
- **Trường hợp biên:**
  - `newStartTime = 12:00` áp mức 20% (không phải 10%); `16:30` áp mức 20%; `17:00` áp mức 30%.
  - HLV thời lượng 90 phút: `newStartTime = 20:30` → kết thúc `22:00` (hợp lệ); `21:00` → `22:30` (`400`).
  - HLV thời lượng 60 phút: `newStartTime = 21:00` → kết thúc `22:00` (hợp lệ); `21:30` → `22:30` (`400`).
  - `sessionDate = 2026-12-26`: `newDate = 2027-01-02` hợp lệ; `newDate = 2027-01-03` → `400`; `newDate = 2026-12-22` (`TODAY`) → `400`.
  - Buổi `#4` (`09:00–10:30` ngày `12-23`, HLV 4): đổi `#5` sang `12-23 10:00` → `409`; đổi `#5` sang `12-23 10:30` → hợp lệ (`200`).
  - Buổi `#12` (`CANCELLED` ngày `12-23 06:00`, HLV 2): không chặn đổi lịch sang `12-23 06:00` cho buổi khác của HLV 2.
- **Giao diện:** Nút **Đổi lịch** (mở form nhập `newDate`, `newStartTime`), nút **Lịch sử** để xem danh sách các lần đổi của buổi đó (vẫn còn sau F5).

---

### 3.3. Mục 4.3 – Huỷ buổi, Quy tắc tự quyết vắng mặt & Báo cáo theo tháng

#### A. Huỷ buổi tập (`POST /api/bookings/{id}/cancel`)
- **Request Body:** `{ "cancelledBy": "MEMBER" | "GYM" }`
- **Thứ tự kiểm tra & mã lỗi:**
  1. Không tìm thấy `id` → `404`.
  2. `booking.status != BOOKED` → `409`.
  3. `cancelledBy` thiếu, rỗng hoặc khác `MEMBER`/`GYM` → `400`.
- **Công thức tính phí phạt & hoàn tiền:**
  - `daysNotice = ChronoUnit.DAYS.between(TODAY, booking.sessionDate)`
  - Nếu `cancelledBy == MEMBER`:
    - `daysNotice >= 3`: phạt **0%**
    - `daysNotice == 1` hoặc `daysNotice == 2`: phạt **30%** trên `price`, làm tròn nghìn đồng.
    - `daysNotice <= 0` (huỷ đúng ngày tập; các buổi quá khứ `BOOKED` xử lý theo mục B bên dưới hoặc nếu gọi huỷ trực tiếp không nhầm lẫn): phạt **50%** trên `price`, làm tròn nghìn đồng.
    - `refundAmount = price - cancelFee` (phí đổi lịch `rescheduleFee` đã trả không hoàn).
  - Nếu `cancelledBy == GYM`:
    - `cancelFee = 0`
    - `refundAmount = price + rescheduleFee` (hoàn giá buổi + toàn bộ phí đổi lịch đã trả).
- **Cập nhật (`200 OK`):** `status = CANCELLED`, `cancelledBy`, `cancelFee`, `refundAmount`, `cancelledDate = TODAY`. Trả về `{"booking": <Booking>}`.
- **Hậu kiểm:** Buổi đã `CANCELLED` nếu gọi Check-in hoặc Đổi lịch hoặc Huỷ lại → `409`.

#### B. Quy tắc tự quyết – Học viên vắng mặt (No-show)
- **Câu hỏi đặt ra:** Với buổi tập đã qua ngày tập (`sessionDate < TODAY`) nhưng vẫn giữ trạng thái `BOOKED` và chưa check-in (ví dụ buổi `#14`: ngày `2026-12-19`, giá `250.000`, `BOOKED`): hệ thống có tính phí không, tính bao nhiêu, buổi chuyển sang trạng thái nào và xử lý bằng thao tác nào?
- **Quyết định nghiệp vụ:**
  - **Thao tác xử lý:** Lễ tân nhấn nút **"Đánh dấu vắng mặt"** trên giao diện (chỉ áp dụng với buổi `BOOKED` có `sessionDate < TODAY`), gọi API `POST /api/bookings/{id}/no-show`.
  - **Điều kiện & mã lỗi:** Không tồn tại → `404`; `status != BOOKED` → `409`; `sessionDate >= TODAY` (hôm nay hoặc tương lai chưa thể kết luận vắng mặt) → `409`.
  - **Trạng thái mới & Mức phí:** Phạt **100% giá buổi** (`cancelFee = price`, `refundAmount = 0`, phí đổi lịch trước đó nếu có không được hoàn), chuyển `status` thành `CANCELLED`, ghi `cancelledBy = MEMBER` và `cancelledDate = TODAY`.
- **Lý do lựa chọn:**
  - Học viên vắng mặt không báo trước đã chiếm dụng hoàn toàn slot của huấn luyện viên trong ngày đã qua nên phải chịu mức phạt 100% (cao hơn mức 50% khi chủ động báo huỷ đúng ngày tập).
  - Việc chuyển sang `CANCELLED` với `cancelledBy = MEMBER` và `refundAmount = 0` giúp giữ nguyên 3 trạng thái chuẩn của hệ thống (`BOOKED`, `CHECKED_IN`, `CANCELLED`), tự động chặn check-in/đổi lịch/huỷ lặp (`409`), và phản ánh đúng 100% doanh thu phòng tập thu được vào công thức báo cáo tháng (`CHECKED_IN` và `CANCELLED`).
- **Ca kiểm (Test case):**
  - Buổi `#14` (`sessionDate = 2026-12-19 < TODAY = 2026-12-22`, `status = BOOKED`, `price = 250000`, `rescheduleFee = 0`).
  - Gọi `POST /api/bookings/14/no-show` → HTTP `200`, `status = CANCELLED`, `cancelledBy = MEMBER`, `cancelFee = 250000`, `refundAmount = 0`, `cancelledDate = 2026-12-22`.
  - Sau đó gọi `POST /api/bookings/14/check-in` hoặc `POST /api/bookings/14/reschedule` → HTTP `409`.
  - Gọi `GET /api/reports/monthly?month=2026-12` → nhóm `BOXING` ghi nhận thêm 1 buổi `CANCELLED` và doanh thu tăng thêm `250000`.

#### C. Báo cáo theo tháng (`GET /api/reports/monthly?month=YYYY-MM`)
- **Kiểm tra tham số:** `month` bắt buộc, đúng định dạng `YYYY-MM` và là tháng hợp lệ (`YearMonth.parse(month)`). Thiếu hoặc sai (VD `2026-13`, `2026-1`, rỗng) → `400`.
- **Tính toán:**
  - Lọc các buổi có `sessionDate` thuộc tháng `month` (theo `YearMonth.from(sessionDate).equals(targetMonth)`).
  - Nhóm theo `trainer.category`, luôn trả đủ cả 3 loại theo thứ tự `YOGA`, `BOXING`, `FITNESS` (loại không có buổi nào thì các số đều `0`).
  - Với mỗi loại:
    - `checkedInCount`: số buổi có `status == CHECKED_IN`.
    - `cancelledCount`: số buổi có `status == CANCELLED`.
    - `revenue`: tổng `(price + rescheduleFee - refundAmount)` của các buổi `CHECKED_IN` và `CANCELLED` (buổi `BOOKED` **không** tính).
- **Trường hợp biên:**
  - Tháng `2026-10` (không có buổi nào): trả về 3 dòng `YOGA`, `BOXING`, `FITNESS` với `checkedInCount = 0`, `cancelledCount = 0`, `revenue = 0`.
  - Buổi `#15` (`FITNESS`, `CHECKED_IN`, `price=175000`, `rescheduleFee=35000`, `refund=0`) → `210000`.
  - Buổi `#12` (`YOGA`, `CANCELLED`, `price=150000`, `rescheduleFee=0`, `refund=105000`) → `45000`.
- **Giao diện:** Khu vực **Báo cáo theo tháng** cho phép chọn tháng (`input type="month"` hoặc ô `YYYY-MM`) và hiển thị bảng 3 loại lớp kèm số buổi đã tập, số buổi huỷ, doanh thu.

