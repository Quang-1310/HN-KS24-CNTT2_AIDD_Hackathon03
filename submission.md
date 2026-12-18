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
(Lệnh hoặc thao tác đã chạy)
```

```text
(Kết quả)
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Huỷ buổi và báo cáo)

Ghi các ca: MEMBER huỷ báo trước 1–2 ngày, huỷ đúng ngày tập, báo trước từ 3 ngày, GYM huỷ buổi đã đổi lịch, bên huỷ sai, huỷ buổi đã check-in, học viên vắng mặt (theo quyết định của bạn), báo cáo một tháng, báo cáo sai tham số.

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
| 1 | | | |
| 2 | | | |
| 3 | | | |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
(Dán kết quả tại đây)
```
