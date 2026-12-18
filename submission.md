# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 03
- **Họ và tên: Hoàng Minh Quang**
- **Lớp: CNTT2**
- **Link repository GitHub: https://github.com/Quang-1310/HN-KS24-CNTT2_AIDD_Hackathon03**
- **Hệ điều hành:** (Windows)
- **Phiên bản Java, Node.js:**

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp học viên vắng mặt (mục 4.3):

```text
- Quy ước dự án: docs/conventions.md
- Đặc tả nghiệp vụ (có trường hợp biên, phạm vi không làm): docs/spec.md
- Quy tắc tự quyết cho trường hợp học viên vắng mặt (mục 4.3): docs/spec.md (Mục "3.3.B. Quy tắc tự quyết – Học viên vắng mặt (No-show)")
- Kế hoạch thực hiện từng bước kèm cách kiểm chứng: docs/plan.md
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Thứ tự danh sách, lọc theo loại lớp, check-in)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: thứ tự danh sách sau khi sửa, lọc loại lớp, loại sai, check-in đúng ngày, check-in khác ngày, check-in buổi không tồn tại).

```shell
# 1. Kiểm tra thứ tự danh sách sau khi sửa (kèm lọc kết hợp status=BOOKED & category=YOGA)
(Invoke-RestMethod "http://localhost:8080/api/bookings").bookings | Select-Object -First 4 id,sessionDate,startTime,status
(Invoke-RestMethod "http://localhost:8080/api/bookings?status=BOOKED&category=YOGA").bookings | Select-Object id,sessionDate,startTime,status

# 2. Lọc loại lớp không hợp lệ -> 400
curl.exe -s -w "`nHTTP:%{http_code}`n" "http://localhost:8080/api/bookings?category=INVALID"

# 3. Check-in buổi #1 (BOOKED, ngày 2026-12-22 == TODAY) -> 200
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/1/check-in"

# 4. Check-in lại buổi #1 (đã CHECKED_IN) -> 409
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/1/check-in"

# 5. Check-in buổi #2 (ngày 2026-12-24 != TODAY) -> 409
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/2/check-in"

# 6. Check-in buổi không tồn tại #999 -> 404
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/999/check-in"
```

```text
# 1. Thứ tự danh sách (4 buổi đầu):
id=18 | 2026-11-12 | 08:00 | CHECKED_IN
id=17 | 2026-11-20 | 18:00 | CANCELLED
id=16 | 2026-11-28 | 09:00 | CHECKED_IN
id=22 | 2026-12-05 | 19:30 | CHECKED_IN
(Lọc status=BOOKED & category=YOGA: id=1 [2026-12-22 07:00], id=8 [2026-12-25 19:00], id=9 [2026-12-27 08:00], id=21 [2026-12-30 12:00])

# 2. Lọc category=INVALID:
{"error":"Invalid category filter"}
HTTP:400

# 3. Check-in buổi #1:
{"booking":{"id":1,"trainer":{"id":1,"name":"Nguyen Thu Ha","category":"YOGA","sessionPrice":185000,"sessionMinutes":60},"memberName":"Nguyen Minh Anh","sessionDate":"2026-12-22","startTime":"07:00","price":185000,"status":"CHECKED_IN","rescheduleCount":0,"rescheduleFee":0,"cancelFee":0,"refundAmount":0,"cancelledBy":null,"cancelledDate":null,"endTime":"08:00"}}
HTTP:200

# 4. Check-in lại #1:
{"error":"Only BOOKED sessions can be checked in"}
HTTP:409

# 5. Check-in buổi #2 khác ngày:
{"error":"Can only check in on the session date"}
HTTP:409

# 6. Check-in #999:
{"error":"Booking not found"}
HTTP:404
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Đổi lịch và lịch sử)

Ghi các ca: đổi sang từng khung giờ (có ca làm tròn phí), trùng giờ HLV, buổi nối tiếp đúng giờ kết thúc, đổi lần 3, ngày hoặc giờ mới sai, buổi hôm nay, xem lịch sử.

```shell
# 1. Đổi sang trước 12:00 (có làm tròn phí: #8 giá 185.000 -> 07:00 = 18.500 -> 19.000)
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/8/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-26\",\"newStartTime\":\"07:00\"}'

# 2. Đổi sang 12:00..16:30 (20%) & từ 17:00 (30%): #8 -> 12:00, #10 -> 16:30 rồi 17:00
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/8/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-26\",\"newStartTime\":\"12:00\"}'
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/10/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-25\",\"newStartTime\":\"16:30\"}'
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/10/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-25\",\"newStartTime\":\"17:00\"}'

# 3. Trùng giờ HLV (#4 ngày 12-23 09:00-10:30) và nối tiếp đúng giờ kết thúc (10:30)
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/5/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-23\",\"newStartTime\":\"10:00\"}'
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/5/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-23\",\"newStartTime\":\"10:30\"}'

# 4. Đổi lần 3 (#9 đã đổi 2 lần) -> 409; buổi hôm nay (#3) -> 409; đã CHECKED_IN (#11) -> 409; không tồn tại (#999) -> 404
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/9/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-28\",\"newStartTime\":\"08:00\"}'
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/3/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-24\",\"newStartTime\":\"10:00\"}'
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/11/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-24\",\"newStartTime\":\"10:00\"}'
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/999/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-24\",\"newStartTime\":\"10:00\"}'

# 5. Ngày quá 7 ngày / trùng ngày giờ cũ / giờ kết thúc sau 22:00 -> 400
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/2/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2027-01-01\",\"newStartTime\":\"10:00\"}'
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/2/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-24\",\"newStartTime\":\"18:00\"}'
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/2/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-25\",\"newStartTime\":\"21:30\"}'

# 6. Xem lịch sử đổi lịch đã lưu trong MySQL của buổi #8
curl.exe -s -w "`nHTTP:%{http_code}`n" "http://localhost:8080/api/bookings/8/reschedules"
```

```text
# 1. #8 -> 2026-12-26 07:00 (10% + làm tròn):
HTTP:200 | fee=19000 | rescheduleCount=1 | rescheduleFee=19000 | history length=1

# 2. #8 -> 12:00 (20%) và #10 -> 16:30 (20%), #10 -> 17:00 (30%):
#8 -> 12:00: HTTP:200 | fee=37000 | rescheduleCount=2 | rescheduleFee=56000
#10 -> 16:30: HTTP:200 | fee=50000 | rescheduleCount=1 | rescheduleFee=50000
#10 -> 17:00: HTTP:200 | fee=75000 | rescheduleCount=2 | rescheduleFee=125000

# 3. Trùng giờ & nối tiếp:
#5 -> 12-23 10:00: {"error":"The trainer already has a session at this time"} (HTTP:409)
#5 -> 12-23 10:30: HTTP:200 | fee=22000 | startTime=10:30, endTime=12:00

# 4. Chặn đổi lần 3, buổi hôm nay, sai trạng thái, không tồn tại:
#9 (lần 3): {"error":"A session can be rescheduled at most 2 times"} (HTTP:409)
#3 (hôm nay): {"error":"Must reschedule at least 1 day before the session date"} (HTTP:409)
#11 (CHECKED_IN): {"error":"Only BOOKED sessions can be rescheduled"} (HTTP:409)
#999: {"error":"Booking not found"} (HTTP:404)

# 5. Ngày/giờ mới sai hoặc trùng cũ:
#2 -> 2027-01-01: {"error":"newDate cannot be more than 7 days after the current session date"} (HTTP:400)
#2 -> 2026-12-24 18:00: {"error":"New date and time must differ from the current schedule"} (HTTP:400)
#2 -> 2026-12-25 21:30: {"error":"The session must start at 06:00 or later and end by 22:00"} (HTTP:400)

# 6. GET /api/bookings/8/reschedules:
{"history":[{"id":1,"oldDate":"2026-12-25","oldStartTime":"19:00","newDate":"2026-12-26","newStartTime":"07:00","fee":19000,"rescheduledDate":"2026-12-22","bookingId":8},{"id":2,"oldDate":"2026-12-26","oldStartTime":"07:00","newDate":"2026-12-26","newStartTime":"12:00","fee":37000,"rescheduledDate":"2026-12-22","bookingId":8}]}
HTTP:200
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Huỷ buổi và báo cáo)

Ghi các ca: MEMBER huỷ báo trước 1–2 ngày, huỷ đúng ngày tập, báo trước từ 3 ngày, GYM huỷ buổi đã đổi lịch, bên huỷ sai, huỷ buổi đã check-in, học viên vắng mặt (theo quyết định của bạn), báo cáo một tháng, báo cáo sai tham số.

```shell
# 1. MEMBER huỷ báo trước 1 ngày (#4, giá 220.000), đúng ngày (#3, giá 300.000), báo trước >= 3 ngày (#7, giá 175.000)
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/4/cancel" -H "Content-Type: application/json" -d '{\"cancelledBy\":\"MEMBER\"}'
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/3/cancel" -H "Content-Type: application/json" -d '{\"cancelledBy\":\"MEMBER\"}'
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/7/cancel" -H "Content-Type: application/json" -d '{\"cancelledBy\":\"MEMBER\"}'

# 2. GYM huỷ buổi đã đổi lịch (#9, giá 150.000 + phí đổi 45.000) & MEMBER huỷ buổi đã đổi lịch (#5, không hoàn phí đổi)
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/9/cancel" -H "Content-Type: application/json" -d '{\"cancelledBy\":\"GYM\"}'
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/5/cancel" -H "Content-Type: application/json" -d '{\"cancelledBy\":\"MEMBER\"}'

# 3. Bên huỷ sai (#21 -> 400), huỷ buổi đã CHECKED_IN (#11 -> 409), không tồn tại (#999 -> 404)
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/21/cancel" -H "Content-Type: application/json" -d '{\"cancelledBy\":\"STAFF\"}'
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/11/cancel" -H "Content-Type: application/json" -d '{\"cancelledBy\":\"MEMBER\"}'
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/999/cancel" -H "Content-Type: application/json" -d '{\"cancelledBy\":\"MEMBER\"}'

# 4. Sau khi CANCELLED: check-in (#3) & đổi lịch (#4) -> 409
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/3/check-in"
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/4/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-26\",\"newStartTime\":\"09:00\"}'

# 5. Học viên vắng mặt theo quy tắc tự quyết: #14 (sessionDate=2026-12-19 < TODAY) -> 200; #2 (tương lai) -> 409
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/14/no-show"
curl.exe -s -w "`nHTTP:%{http_code}`n" -X POST "http://localhost:8080/api/bookings/2/no-show"

# 6. Báo cáo theo tháng: 2026-11, tháng trống 2026-10, và tham số sai 2026-13 -> 400
curl.exe -s -w "`nHTTP:%{http_code}`n" "http://localhost:8080/api/reports/monthly?month=2026-11"
curl.exe -s -w "`nHTTP:%{http_code}`n" "http://localhost:8080/api/reports/monthly?month=2026-10"
curl.exe -s -w "`nHTTP:%{http_code}`n" "http://localhost:8080/api/reports/monthly?month=2026-13"
```

```text
# 1. MEMBER huỷ theo số ngày báo trước:
#4 (báo trước 1 ngày): HTTP:200 | status=CANCELLED | cancelFee=66000 | refundAmount=154000 | cancelledBy=MEMBER
#3 (đúng ngày tập): HTTP:200 | status=CANCELLED | cancelFee=150000 | refundAmount=150000 | cancelledBy=MEMBER
#7 (báo trước 6 ngày): HTTP:200 | status=CANCELLED | cancelFee=0 | refundAmount=175000 | cancelledBy=MEMBER

# 2. Buổi đã đổi lịch:
#9 (GYM huỷ): HTTP:200 | cancelFee=0 | refundAmount=195000 | cancelledBy=GYM
#5 (MEMBER huỷ, không hoàn phí đổi 22.000): HTTP:200 | cancelFee=66000 | refundAmount=154000 | cancelledBy=MEMBER

# 3. Ca lỗi huỷ:
#21 (cancelledBy=STAFF): {"error":"cancelledBy must be MEMBER or GYM"} (HTTP:400)
#11 (CHECKED_IN): {"error":"Only BOOKED sessions can be cancelled"} (HTTP:409)
#999: {"error":"Booking not found"} (HTTP:404)

# 4. Hậu huỷ (chặn check-in & đổi lịch):
#3 check-in: {"error":"Only BOOKED sessions can be checked in"} (HTTP:409)
#4 reschedule: {"error":"Only BOOKED sessions can be rescheduled"} (HTTP:409)

# 5. Học viên vắng mặt (no-show):
#14 (2026-12-19): HTTP:200 | status=CANCELLED | cancelledBy=MEMBER | cancelFee=250000 | refundAmount=0 | cancelledDate=2026-12-22
#2 (2026-12-24): {"error":"Can only mark no-show for past sessions"} (HTTP:409)

# 6. Báo cáo theo tháng:
2026-11: {"month":"2026-11","categories":[{"category":"YOGA","checkedInCount":1,"cancelledCount":0,"revenue":150000},{"category":"BOXING","checkedInCount":1,"cancelledCount":0,"revenue":220000},{"category":"FITNESS","checkedInCount":0,"cancelledCount":1,"revenue":150000}]} (HTTP:200)
2026-10: {"month":"2026-10","categories":[{"category":"YOGA","checkedInCount":0,"cancelledCount":0,"revenue":0},{"category":"BOXING","checkedInCount":0,"cancelledCount":0,"revenue":0},{"category":"FITNESS","checkedInCount":0,"cancelledCount":0,"revenue":0}]} (HTTP:200)
2026-13: {"error":"month is not a valid calendar month"} (HTTP:400)
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `BookingService.checkInBooking` (dòng 280–283 trong `sample-agent.diff`): `Booking booking = bookingRepository.findById(bookingId).orElse(null); if (booking == null \|\| booking.getStatus() != BookingStatus.BOOKED) { throw new ApiException(HttpStatus.CONFLICT, ...); }` | Buổi không tồn tại bị trả nhầm HTTP `409` thay vì `404` theo quy tắc mục 4.1. Ví dụ: gọi `POST /api/bookings/999/check-in` (mã `#999` không có trong `init.sql`) nhận về `409` `"Only BOOKED sessions can be checked in"` thay vì `404` `"Booking not found"`. | Tách riêng kiểm tra tồn tại trước: dùng `Booking booking = findBooking(bookingId);` (hoặc `.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"))`), sau đó mới kiểm tra `booking.getStatus() != BookingStatus.BOOKED` để ném `409`. |
| 2 | `BookingService.rescheduleBooking` (dòng 317–319 trong `sample-agent.diff`): `bookingRepository.findByTrainerIdAndSessionDate(trainer.getId(), newDate)` (dùng thêm hàm ở dòng 148) | Kiểm tra trùng giờ HLV trên tất cả buổi trong ngày đó, **bao gồm cả buổi đã `CANCELLED`** (vi phạm quy tắc mục 3: buổi `CANCELLED` không giữ giờ). Ví dụ: buổi `#12` (HLV 2, ngày `2026-12-23`, `06:00–07:30`) đã `CANCELLED`; nếu đổi lịch một buổi `BOOKED` của HLV 2 sang `2026-12-23 06:00`, hệ thống vẫn chặn nhầm và trả về `409`. | Thay bằng `bookingRepository.findByTrainerIdAndSessionDateAndStatusIn(trainer.getId(), newDate, ACTIVE_STATUSES)` để chỉ xét các buổi đang giữ giờ (`BOOKED` và `CHECKED_IN`). |
| 3 | `BookingService.rescheduleBooking` (dòng 325 trong `sample-agent.diff`): `int fee = Math.round(booking.getPrice() * percent / 100 / 1000) * 1000;` | Các toán hạng đều là `int` nên phép `/ 100 / 1000` bị **chia nguyên (cắt phần thập phân)** trước khi gọi `Math.round(int)`, làm mất quy tắc làm tròn lên từ `500` đồng (mục 3). Ví dụ: đổi buổi `#8` (giá `185.000`) sang `07:00` (`10%`): `185000 * 10 / 100 / 1000 = 18` → tính ra phí `18.000` VND thay vì kết quả đúng `19.000` VND. | Dùng phép tính chính xác trước khi làm tròn: `(int) (((long) booking.getPrice() * percent + 50_000L) / 100_000L * 1000L)` (hoặc `(int) Math.round(booking.getPrice() * percent / 100.0 / 1000.0) * 1000`). |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
(Dán kết quả tại đây)
```
