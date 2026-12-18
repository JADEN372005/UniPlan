# 🎓 UniPlan – Ứng dụng quản lý học tập & thời gian cho sinh viên

> Ứng dụng Android giúp sinh viên **nhìn thấy thời gian của mình**: thời khoá biểu, nhiệm vụ, lịch thi, phiên tập trung và cảm xúc mỗi ngày gom về một timeline trực quan, theo phong cách thiết kế của **Tiimo** (iPhone App of the Year 2025).

![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B-3DDC84)
![Kotlin](https://img.shields.io/badge/Kotlin-100%25-7F52FF)
![Compose](https://img.shields.io/badge/UI-Jetpack%20Compose%20M3-4285F4)
![Architecture](https://img.shields.io/badge/Architecture-MVVM%20%2B%20Clean-orange)

**Nhóm thực hiện:** Trịnh Quốc Toản (nhóm trưởng) · Chu Ngọc Giang · Đoàn Phan Anh
**Mã nguồn:** https://github.com/phananhh2805/UniPlan

---

## Mục lục

1. [Tóm tắt kết quả](#1-tóm-tắt-kết-quả)
2. [Các tính năng chính](#2-các-tính-năng-chính)
3. [Kỹ thuật khó & phức tạp](#3-kỹ-thuật-khó--phức-tạp) ⭐ *phần trọng tâm*
4. [Kiến trúc hệ thống](#4-kiến-trúc-hệ-thống)
5. [Công nghệ sử dụng](#5-công-nghệ-sử-dụng)
6. [Hướng dẫn cài đặt & chạy trên máy ảo](#6-hướng-dẫn-cài-đặt--chạy-trên-máy-ảo)
7. [Hạn chế & hướng phát triển](#7-hạn-chế--hướng-phát-triển)

---

## 1. Tóm tắt kết quả

| Hạng mục | Kết quả |
|---|---|
| Số file mã nguồn Kotlin | **118 file**, khoảng **17.000 dòng** (chưa tính test) |
| Cơ sở dữ liệu | Room, **17 bảng** (entity), có migration 1 → 2, schema mỗi phiên bản lưu trong `app/schemas/` |
| Kiểm thử | **62 unit test** (logic lịch học, nhắc nhở, ưu tiên, nhập TKB) + **8 instrumented test** (migration, sao lưu, mã hoá key); CI GitHub Actions |
| Số màn hình | **22 màn hình** Jetpack Compose |
| Kiến trúc | MVVM + Repository + UseCase, tiêm phụ thuộc bằng Hilt |
| Chạy nền | AlarmManager (báo thức chính xác), WorkManager (làm mới lịch nhắc định kỳ), khôi phục sau khởi động lại máy |
| Thành phần ngoài app | Home Screen Widget, thông báo có nút hành động "Hoãn 10 phút" |
| Thiết bị hỗ trợ | Android 8.0 (API 26) trở lên, đã chạy trên máy ảo Android Studio |

**Điểm nổi bật nhóm muốn trình bày:**

1. **Thời khoá biểu có quy tắc lặp + ngoại lệ** (tuần chẵn/lẻ, nghỉ, học bù, đổi phòng, đổi giờ) và **phát hiện trùng lịch** trước khi lưu.
2. **Timeline "Hôm nay" thời gian thực** gộp 4 nguồn dữ liệu (buổi học, khối thời gian, lịch thi, hạn nộp), có vạch "Bây giờ" và thanh tiến độ chạy theo phút.
3. **Hệ thống nhắc nhở chính xác** cho buổi học, hạn nộp, lịch thi và khối thời gian: AlarmManager, cửa sổ lập lịch 7 ngày trượt bằng WorkManager, tự khôi phục sau khi khởi động lại máy.
4. **Gamification "Trời sao tháng này"**: mỗi việc hoàn thành thắp một ngôi sao; thuật toán tự đặt sao thành chòm theo môn học, mặt trăng tròn dần theo mục tiêu tháng.
5. **Đồng hồ tập trung Pomodoro** với **âm thanh nền tự tổng hợp** bằng `AudioTrack` (không dùng file âm thanh).
6. **Sao lưu/khôi phục toàn bộ dữ liệu** bằng JSON trong một giao dịch (transaction) an toàn.

---

## 2. Các tính năng chính

| # | Tính năng | Mô tả ngắn |
|---|---|---|
| 1 | **Hôm nay** | Lời chào theo giờ, dải chọn ngày, check-in tâm trạng, thẻ "Đang diễn ra / Tiếp theo", timeline dọc, việc cần làm, mục tiêu tuần |
| 2 | **Thời khoá biểu** | 3 chế độ xem Tuần / Ngày / Tháng; lặp theo tuần chẵn/lẻ; ngoại lệ từng buổi; cảnh báo trùng lịch |
| 3 | **Nhập/xuất TKB** | Nhập nhanh từ CSV hoặc văn bản dán vào; xuất TKB ra ảnh PNG để chia sẻ |
| 4 | **Nhiệm vụ** | Việc con (subtask), hạn nộp, độ ưu tiên; tự chia 4 nhóm theo **ma trận Eisenhower**; xem dạng danh sách hoặc lưới 2×2 |
| 5 | **Lịch thi** | Quản lý lịch thi, đếm ngược số ngày, nhắc trước giờ thi |
| 6 | **Đồng hồ tập trung** | Chọn nhanh 5/15/25/45 phút hoặc Pomodoro 4×25; âm thanh nền Mưa / Ồn trắng; thống kê phút tập trung trong ngày |
| 7 | **Trời sao tháng này** | Mỗi việc xong = 1 ngôi sao; chòm sao theo môn; trăng tròn theo mục tiêu; xem lại các tháng trước |
| 8 | **Thành tựu** | 14 huy hiệu tự mở khoá (Early Bird, Focus Master, Perfect Week…) |
| 9 | **Tâm trạng & năng lượng** | Check-in mỗi ngày, lịch sử 30 ngày, **cảnh báo kiệt sức** khi 3 ngày liền chọn "Mệt mỏi" |
| 10 | **Mục tiêu tuần** | Đặt mục tiêu số việc / số giờ tập trung, thanh tiến độ trên màn Hôm nay |
| 11 | **Ghi chú bài giảng** | Ghi chú gắn theo môn, thanh công cụ Markdown nhanh |
| 12 | **Tìm kiếm toàn cục** | Tìm nhiệm vụ, ghi chú, môn học từ một ô tìm kiếm |
| 13 | **Thống kê** | Biểu đồ thời gian tập trung theo môn, phân bổ thời gian theo danh mục, heatmap hoạt động 28 ngày |
| 14 | **Nhắc nhở** | Thông báo hạn nộp & lịch thi, nút "Hoãn 10 phút", tự khôi phục sau khởi động lại |
| 15 | **Widget màn hình chính** | Xem nhanh tiết học sắp tới và việc ưu tiên mà không cần mở app |
| 16 | **Giao diện** | Phong cách Tiimo pastel, Dark Mode, 5 màu nhấn, Dynamic Color (Material You) |
| 17 | **Sao lưu & khôi phục** | Xuất/nhập toàn bộ dữ liệu ra tệp JSON |
| 18 | **Trợ lý AI (Google Gemini)** | Hỏi đáp về lịch, tạo việc bằng một câu nói, gợi ý lịch tự học, chia nhỏ việc lớn thành các bước |

---

## 3. Kỹ thuật khó & phức tạp

### 3.1. Sinh buổi học từ quy tắc lặp và ngoại lệ

**Bài toán.** Thời khoá biểu đại học không phải "thứ 2 hằng tuần" đơn giản: một môn có thể chỉ học **từ tuần 3 đến tuần 12**, chỉ **tuần lẻ**, có buổi **nghỉ**, buổi **học bù** vào ngày khác, **đổi phòng** hoặc **đổi giờ**. Nếu lưu từng buổi học thành một bản ghi thì dữ liệu rất lớn, và sửa một môn phải sửa hàng chục bản ghi.

**Giải pháp.** Tách thành 2 loại dữ liệu:

- `ClassSessionEntity` – **quy tắc lặp**: thứ trong tuần, giờ bắt đầu/kết thúc, `weekFrom..weekTo`, `weekPattern` (ALL / ODD / EVEN).
- `ClassExceptionEntity` – **ngoại lệ** cho một ngày cụ thể: `CANCELED`, `MAKEUP`, `ROOM_CHANGED`, `TIME_CHANGED`.

Các buổi học cụ thể (`Occurrence`) **không được lưu** mà được **tính ra khi cần** bởi `OccurrenceGenerator`:

```mermaid
flowchart LR
    A[Ngày cần xem] --> B[WeekCalculator.weekIndex<br/>Tuần thứ mấy của học kỳ?]
    B --> C{Lọc quy tắc lặp:<br/>đúng thứ, trong khoảng tuần,<br/>khớp chẵn/lẻ}
    C --> D{Có ngoại lệ<br/>ngày này?}
    D -- Không --> E[Buổi học bình thường]
    D -- CANCELED --> F[Đánh dấu Nghỉ]
    D -- ROOM_CHANGED --> G[Thay phòng mới]
    D -- TIME_CHANGED --> H[Thay giờ mới]
    A --> I[Ngoại lệ MAKEUP<br/>của ngày này] --> J[Thêm buổi học bù]
    E & F & G & H & J --> K[Danh sách Occurrence]
```

Cách tính tuần học (tuần bắt đầu từ thứ Hai của tuần khai giảng):

```kotlin
fun weekIndex(startDate: LocalDate, endDate: LocalDate, d: LocalDate): Int? {
    if (d.isBefore(startDate) || d.isAfter(endDate)) return null
    val days = ChronoUnit.DAYS.between(weekStart(startDate), d)
    return Math.floorDiv(days, 7L).toInt() + 1
}

fun matchesPattern(p: WeekPattern, w: Int) = when (p) {
    WeekPattern.ALL -> true
    WeekPattern.ODD -> w % 2 == 1
    WeekPattern.EVEN -> w % 2 == 0
}
```

**Kết quả:** một môn học 15 tuần chỉ cần **1 bản ghi quy tắc** thay vì 15 bản ghi; sửa giờ học của cả môn chỉ cần sửa 1 dòng.

---

### 3.2. Phát hiện trùng lịch học

**Bài toán.** Khi thêm một môn mới, cần báo ngay nếu nó trùng với môn khác, kể cả trường hợp khó: hai môn cùng thứ, cùng giờ nhưng một môn học **tuần chẵn**, một môn học **tuần lẻ** thì **không** trùng; còn nếu buổi trùng đã bị **nghỉ** thì cũng không tính.

**Giải pháp** (`CheckConflictUseCase`) lọc qua 2 tầng:

1. **Lọc nhanh:** cùng thứ và khoảng giờ giao nhau (`aStart < bEnd && bStart < aEnd`).
2. **Lọc chính xác theo tuần:** chỉ duyệt phần giao của hai khoảng tuần `max(weekFrom)..min(weekTo)`; với mỗi tuần, kiểm tra cả hai môn đều khớp mẫu chẵn/lẻ và buổi kia không bị nghỉ.

```kotlin
allSessions.filter { t ->
    t.id != draft.id && t.isActive && t.dayOfWeek == draft.dayOfWeek &&
    overlap(draftStart, draftEnd, t.start, t.end)
}.filter { t ->
    val lo = max(draft.weekFrom, t.weekFrom)
    val hi = min(draft.weekTo, t.weekTo)
    (lo..hi).any { w ->
        matchesPattern(draft.weekPattern, w) && matchesPattern(t.weekPattern, w) &&
        !isCanceled(t, WeekCalculator.dateOf(semStart, w, t.dayOfWeek), exceptions)
    }
}
```

**Độ phức tạp:** O(N × W), với N là số buổi học và W là số tuần giao nhau (W ≤ khoảng 20), chạy tức thì trên điện thoại.

---

### 3.3. Timeline "Hôm nay" thời gian thực, gộp nhiều nguồn dữ liệu

**Bài toán.** Màn Hôm nay phải hiển thị cùng lúc **buổi học, khối thời gian tự lập, lịch thi và hạn nộp nhiệm vụ** của ngày đang chọn. Dữ liệu phải **tự cập nhật** khi người dùng sửa ở màn khác, khi đổi ngày trên dải lịch, và khi thời gian trôi (thẻ "Đang diễn ra" chuyển sang "Tiếp theo").

**Giải pháp – luồng dữ liệu phản ứng (reactive) bằng Kotlin Flow:**

```mermaid
flowchart TB
    S[currentSemesterFlow] --> X((combine))
    D[selectedDate<br/>dải chọn ngày] --> X
    X --> F[flatMapLatest<br/>huỷ luồng cũ khi đổi ngày/học kỳ]
    F --> C1((combine 5 luồng))
    O[Buổi học - Occurrence] --> C1
    B[Khối thời gian] --> C1
    E[Lịch thi] --> C1
    T[Nhiệm vụ] --> C1
    M[Môn học] --> C1
    C1 --> C2((combine))
    G[Mục tiêu tuần] --> C2
    MO[Tâm trạng] --> C2
    N[nowTick<br/>cập nhật mỗi 30 giây] --> C2
    C2 --> U[TodayUiState → giao diện Compose]
```

- `flatMapLatest` đảm bảo khi người dùng bấm sang ngày khác, các truy vấn của ngày cũ **bị huỷ ngay**, không bị dữ liệu cũ ghi đè dữ liệu mới.
- Room trả về `Flow`, nên sửa một nhiệm vụ ở bất kỳ màn nào thì timeline **tự vẽ lại** mà không cần tải lại thủ công.
- Một bộ đếm `nowTick` chạy mỗi 30 giây để cập nhật vạch "Bây giờ" và tiến độ; khi qua nửa đêm mà người dùng đang xem "hôm nay", app **tự chuyển sang ngày mới**.

**Trên giao diện:** 4 loại dữ liệu được chuẩn hoá thành một kiểu chung `DayAgendaItem` (emoji, màu, giờ bắt đầu/kết thúc), sắp xếp theo giờ rồi vẽ thành timeline dọc:

- ô hoạt động **cao tỉ lệ với thời lượng** (việc dài → ô cao hơn);
- mục đã qua mờ đi, mục đang diễn ra có viền và **thanh tiến độ tính theo giây**;
- **vạch "Bây giờ"** được chèn đúng vị trí giữa các mục.

Ở màn Lịch (chế độ Ngày), các sự kiện **chồng giờ** được xếp thành nhiều cột song song bằng thuật toán `TimelineColumnLayout`: gom các sự kiện giao nhau thành một cụm, rồi trong mỗi cụm xếp tham lam vào cột đầu tiên còn trống.

---

### 3.4. Nhắc nhở chính xác bằng AlarmManager

**Bài toán.** Thông báo nhắc buổi học / hạn nộp / lịch thi / khối thời gian phải đến **đúng giờ**, kể cả khi app đã bị tắt, máy đang ở chế độ tiết kiệm pin (Doze), hoặc vừa **khởi động lại**. Android cũng giới hạn số báo thức một app được đặt, và từ Android 12 cần quyền riêng cho báo thức chính xác.

**Giải pháp** (`ReminderPlanner`, `ReminderScheduler`, `AlarmReceiver`, `BootReceiver`, `ReminderRefreshWorker`):

- `ReminderPlanner` (Kotlin thuần, có unit test) tính *cần nhắc gì, lúc nào*: hạn nộp và lịch thi theo các mốc trong Cài đặt; buổi học được sinh bằng `OccurrenceGenerator` nên **bỏ buổi nghỉ, nhắc theo giờ/phòng mới, nhắc cả buổi học bù**; khối thời gian lặp được sinh bằng `TimeBlockExpander`.
- `ReminderScheduler` chỉ lo lưu xuống bảng `reminder`/`scheduled_alarm` và đặt/huỷ `PendingIntent`. Mỗi lần lập lịch đều huỷ báo thức cũ trước, nên gọi bao nhiêu lần cũng không bị trùng.

| Vấn đề | Cách xử lý |
|---|---|
| Không thể đặt hàng trăm báo thức | Chỉ đặt báo thức trong **cửa sổ 7 ngày** tới; `ReminderRefreshWorker` (WorkManager, 12 giờ/lần) trượt cửa sổ kể cả khi người dùng không mở app |
| Doze mode | `setExactAndAllowWhileIdle(RTC_WAKEUP, …)` |
| Android 12+ không cấp quyền báo thức chính xác | Chỉ xin `SCHEDULE_EXACT_ALARM` (không dùng `USE_EXACT_ALARM` vì Google Play giới hạn). Kiểm tra `canScheduleExactAlarms()`, nếu không có thì **tự chuyển sang** `setAndAllowWhileIdle`; màn Cài đặt nhắc nhở có thẻ hướng dẫn cấp quyền |
| Android 13+ chặn thông báo | Xin quyền `POST_NOTIFICATIONS` một lần khi vào màn Hôm nay |
| Khởi động lại máy làm mất báo thức | `BootReceiver` lắng nghe `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED` và sự kiện vừa được cấp quyền báo thức chính xác, rồi đặt lại toàn bộ |
| Receiver chỉ được chạy vài giây | Dùng `goAsync()` + coroutine để truy vấn cơ sở dữ liệu ngoài luồng chính |
| Nhắc lặp / nhắc nhầm | Mỗi báo thức có **trạng thái** lưu trong bảng `scheduled_alarm` |

Vòng đời một báo thức:

```mermaid
stateDiagram-v2
    [*] --> SCHEDULED: Đặt báo thức (trong 7 ngày tới)
    SCHEDULED --> FIRED: Đến giờ → hiện thông báo
    SCHEDULED --> CANCELED: Xoá/hoàn thành việc trước giờ
    CANCELED --> [*]
    FIRED --> [*]
```

Thông báo có **nút hành động** "Hoãn 10 phút": đặt thẳng một báo thức sau 10 phút (không lưu vào `scheduled_alarm`), nên không bị huỷ nếu người dùng mở app và lịch nhắc được lập lại trong lúc chờ.

---

### 3.5. Gamification "Trời sao tháng này"

#### a) Đảm bảo dữ liệu thưởng luôn đúng

Mỗi lần hoàn thành nhiệm vụ, người dùng được **1 ngôi sao**; loại sao theo độ ưu tiên (Thấp → Đồng, Trung bình → Bạc, Cao → Vàng). Phiên tập trung **từ 25 phút trở lên** cho 1 sao "Tập trung". Nhóm đặt ra các quy tắc nghiệp vụ và cài đặt chúng **trong cùng một transaction** với thao tác chính:

| Mã | Quy tắc | Cài đặt |
|---|---|---|
| BR-J01 | Hoàn thành việc → cộng 1 sao, **không cộng trùng** nếu tick nhiều lần | Kiểm tra `findBySource(TASK, taskId)` trước khi thêm |
| BR-J03 | Bỏ tick (mở lại việc) → **thu hồi** sao đã cộng | `deleteBySource(TASK, taskId)` |
| BR-J04 | Xoá việc đã xong → **giữ lại** sao (thành tích không mất) | `detachSource` trước khi xoá |
| — | Ghi nhận đúng hạn / trễ hạn | So sánh thời điểm hoàn thành với `dueAt` |

```kotlin
suspend fun markTaskDone(taskId: Long) = db.withTransaction {
    db.taskDao().update(task.copy(status = DONE, completedAt = nowMs))
    if (db.coinDao().findBySource(CoinSource.TASK, taskId) == null) {
        db.coinDao().insert(CoinEntity(tier = tierOf(task.priority), seed = Random.nextInt(), …))
    }
}
```

Nhờ `withTransaction`, nếu một bước lỗi thì **cả thao tác được hoàn tác**: không bao giờ có trường hợp việc đã xong mà không có sao, hoặc có sao mà việc chưa xong.

#### b) Vẽ bầu trời bằng Canvas

Toàn bộ bầu trời được vẽ bằng `Canvas` của Compose, **không dùng ảnh**:

- **Thuật toán đặt sao không chồng nhau và cố định:** mỗi sao có một `seed` ngẫu nhiên lưu sẵn trong cơ sở dữ liệu, nên **mở lại app sao vẫn ở đúng chỗ cũ**. Sao cùng môn được rải quanh một **tâm chòm sao** (tâm các chòm được chọn sao cho cách xa nhau và xa mặt trăng). Với mỗi sao, thuật toán thử tối đa 14 vị trí và chọn vị trí đầu tiên cách các sao khác ≥ 26dp (nếu không có thì lấy vị trí thoáng nhất).
- **Chòm sao:** các sao cùng môn được nối theo **thứ tự thời gian hoàn thành** bằng nét mảnh màu của môn.
- **Mặt trăng đổi pha theo tiến độ:** vẽ đĩa trăng, rồi `clipPath` một hình tròn bóng tối dịch dần sang trái khi tiến độ tăng → lưỡi liềm (0%) đến trăng tròn (100%).
- **Hiệu ứng:** sao lấp lánh lệch pha nhau (`sin(2π(t + phase))`), sao mới nhận nhấp nháy mạnh trong vài giây đầu, sao băng bay qua mỗi 9 giây, bụi sao nền.
- **Chạm vào sao:** `detectTapGestures` tìm sao gần nhất trong bán kính 32dp và mở bảng chi tiết (việc gì, môn nào, lúc nào, đúng hạn hay không).

---

### 3.6. Đồng hồ tập trung: Pomodoro & âm thanh nền tự tổng hợp

**Pomodoro** được cài đặt như một máy trạng thái:

```mermaid
stateDiagram-v2
    direction LR
    [*] --> Focus1
    Focus1 --> Short1: 25 phút
    Short1 --> Focus2: 5 phút
    Focus2 --> Short2
    Short2 --> Focus3
    Focus3 --> Short3
    Short3 --> Focus4
    Focus4 --> Long: 25 phút
    Long --> Focus1: 15 phút, quay lại chu kỳ 1
```

Mỗi phiên **tập trung** kết thúc được lưu vào bảng `focus_session` (phiên dưới 1 phút bị bỏ qua) để làm thống kê và xét huy hiệu.

**Âm thanh nền không dùng file mp3.** App **tự sinh tín hiệu âm thanh** theo thời gian thực bằng `AudioTrack` (PCM 16-bit, 16 kHz) trên luồng IO:

- **Ồn trắng (white noise):** mẫu ngẫu nhiên đều trong khoảng [-1, 1].
- **Mưa nhẹ:** cho ồn trắng đi qua **bộ lọc thông thấp bậc 1** `y[n] = 0.92·y[n-1] + 0.08·x[n]`, giữ lại tần số trầm nên nghe giống tiếng mưa rơi.

```kotlin
val white = (Random.nextFloat() * 2f - 1f) * 0.15f
val sample = if (sound == RAIN) {
    lastSample = lastSample * 0.92f + white * 0.08f   // low-pass filter
    lastSample * 2.5f
} else white * 0.4f
buffer[i] = (sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
```

**Lợi ích:** dung lượng app không tăng, âm thanh lặp vô hạn, không bị "giật" ở điểm nối như khi phát lặp file.

---

### 3.7. Ma trận Eisenhower tự động & hệ thống huy hiệu

**Ma trận Eisenhower** (`GroupTasksByPriorityUseCase`) tự phân loại nhiệm vụ theo 2 tiêu chí:

- **Gấp:** hạn nộp trong vòng 48 giờ tới.
- **Quan trọng:** độ ưu tiên Cao.

|  | Gấp | Chưa gấp |
|---|---|---|
| **Quan trọng** | 🔥 Làm ngay | 🗓️ Lên kế hoạch |
| **Ít quan trọng** | ⚡ Xử lý nhanh | 🌙 Để sau |

Trong mỗi nhóm, việc được sắp theo hạn gần nhất, việc không có hạn xếp sau.

**14 huy hiệu** (`AchievementChecker`) được xét lại mỗi khi hoàn thành việc / chọn tâm trạng, ví dụ:

- **Early Bird:** hoàn thành việc sớm hơn hạn nộp từ 2 ngày trở lên.
- **Perfect Week:** hoàn thành đúng hạn 5 việc.
- **Focus Master:** 100 giờ tập trung.
- **Streak King:** check-in tâm trạng 30 ngày.

Mỗi huy hiệu chỉ mở khoá **một lần** nhờ ràng buộc `UNIQUE` trên cột `achievement_type`.

**Cảnh báo kiệt sức:** nếu 3 lần check-in gần nhất liên tiếp là "Mệt mỏi", màn Hôm nay hiện lời nhắc giảm tải công việc.

---

### 3.8. Cơ sở dữ liệu: Migration & Sao lưu/Khôi phục an toàn

**Migration 1 → 2.** Phiên bản 2 thêm 4 bảng (`mood_entry`, `weekly_goal`, `note`, `achievement`). Để người dùng cập nhật app **không mất dữ liệu**, nhóm viết `MIGRATION_1_2` tạo bảng bằng SQL (`data/local/db/Migrations.kt`).

- Room xuất cấu trúc từng phiên bản ra `app/schemas/<version>.json` (đã commit). `MigrationTest` dùng các file này để kiểm tra migration giữ nguyên dữ liệu cũ và SQL khớp đúng schema.
- **Không** dùng `fallbackToDestructiveMigration()`: nếu quên viết migration, app báo lỗi ngay khi phát triển thay vì âm thầm xoá dữ liệu người dùng.

> **Bài học thực tế:** Room so sánh schema sau migration với entity đến từng chi tiết. Phiên bản đầu của migration có `DEFAULT 0` mà entity không khai báo `defaultValue`, khiến app **crash ngay khi mở** trên máy đã cài bản cũ (`Migration didn't properly handle…`). Nhóm đã phát hiện và sửa bằng cách cho SQL migration khớp chính xác với schema Room sinh ra.

**Sao lưu & khôi phục** (`BackupManager`):

- **Xuất:** `BackupDao` đọc **toàn bộ 16 bảng** trong một transaction (dữ liệu nhất quán tại một thời điểm), chuyển thành JSON bằng `kotlinx.serialization` kèm `schemaVersion`, rồi ghi ra tệp người dùng chọn (Storage Access Framework).
- **Nhập:**
  1. Đọc và kiểm tra tệp **trước** khi đụng vào dữ liệu hiện tại; tệp hỏng → báo lỗi, không xoá gì. Kiểm tra `schemaVersion` (tệp từ bản mới hơn → từ chối, báo người dùng cập nhật). Tệp cũ (v1) vẫn đọc được: trường thiếu lấy giá trị mặc định.
  2. Trong **một transaction**: xoá sạch dữ liệu cũ, rồi chèn lại theo **đúng thứ tự khoá ngoại** (học kỳ → môn → buổi học → ngoại lệ → nhiệm vụ → việc con → …).
  3. Nếu có lỗi giữa chừng → **rollback toàn bộ**, dữ liệu cũ còn nguyên.
  4. Lập lại lịch nhắc từ dữ liệu vừa khôi phục.

---

### 3.9. Trợ lý AI tích hợp Google Gemini

**Bài toán.** Sinh viên muốn hỏi nhanh "mai học gì?", hoặc nói "nhắc mình nộp báo cáo tối thứ 6" thay vì điền form. AI phải trả lời **đúng theo dữ liệu thật** của người dùng và không được tự ý ghi vào lịch.

**Giải pháp** (`data/ai/GeminiClient`, `AssistantRepository`, `ui/assistant`):

1. **Đưa dữ liệu thật vào ngữ cảnh:** mỗi lần hỏi, app tổng hợp lịch học 7 ngày tới (sinh từ quy tắc lặp), khối thời gian, nhiệm vụ chưa xong, lịch thi, danh sách môn → đặt vào `systemInstruction`.
2. **Ép AI trả lời có cấu trúc:** gọi REST `generateContent` với `responseMimeType = application/json` và `responseSchema`; AI trả về `{ reply, actions[] }`, trong đó mỗi action là `CREATE_TASK` (tên, hạn, ưu tiên, môn) hoặc `CREATE_BLOCK` (ngày, giờ bắt đầu/kết thúc, danh mục).
3. **Người dùng xác nhận:** action hiện thành thẻ có nút **Thêm**; chỉ khi bấm mới được lưu vào Room. AI không bao giờ tự ghi dữ liệu.
4. **Chia nhỏ việc lớn:** ở form nhiệm vụ, nút *Chia nhỏ bằng trợ lý AI* gửi tên/mô tả/hạn, nhận về 3–7 bước kèm số phút ước tính và thêm thành việc con.
5. **Không cần thư viện ngoài:** dùng `HttpURLConnection` + `org.json`; tự thử lần lượt nhiều model Flash nếu model cấu hình bị ngừng; lỗi được đổi thành thông báo tiếng Việt dễ hiểu (sai key, hết lượt miễn phí, mất mạng).
6. **Bảo mật key:** key dán trong app được **mã hoá AES-256-GCM bằng khoá trong Android Keystore** (`KeystoreCipher`) trước khi lưu. Key trong `local.properties` (đã nằm trong `.gitignore`) chỉ được nhúng vào **bản debug**; bản release không chứa key vì mọi chuỗi trong APK đều có thể bị giải nén đọc ra.

```mermaid
sequenceDiagram
    participant U as Người dùng
    participant VM as AssistantViewModel
    participant R as AssistantRepository
    participant DB as Room
    participant G as Gemini API
    U->>VM: "Lên lịch tự học tối nay giúp mình"
    VM->>R: chat(lịch sử, câu hỏi)
    R->>DB: Lấy lịch 7 ngày, nhiệm vụ, lịch thi
    R->>G: generateContent(systemInstruction + responseSchema)
    G-->>R: { reply, actions: [CREATE_BLOCK x3] }
    R-->>VM: Câu trả lời + 3 đề xuất
    U->>VM: Bấm "Thêm"
    VM->>R: execute(action)
    R->>DB: Lưu khối thời gian
```

### 3.10. Hệ thống thiết kế phong cách Tiimo

Nhóm nghiên cứu Tiimo (Apple Design Award 2024, iPhone App of the Year 2025) và xây dựng **design system riêng** trong `ui/theme` và `ui/components`:

- **Bảng màu:**
  - nền kem ấm `#F7F3EE`, chữ mực tím than `#26233A`;
  - 8 tông pastel cho ô hoạt động; hàm `Color.toPastel()` tự làm dịu màu môn học quá đậm;
  - chữ trên ô pastel luôn dùng màu mực đậm nên **đọc rõ cả ở Dark Mode**.
- **Thành phần dùng chung:** `TiimoHeader`, `DayStrip` (dải chọn ngày), `EmojiTile`, `SoftCheck` (tick tròn có hiệu ứng), `PillChip`, `ProgressRing`, `SoftProgressBar`, `FriendlyEmptyState`, `TiimoBottomBar` (thanh điều hướng dạng viên thuốc nổi).
- **Edge-to-edge:** xử lý `WindowInsets` thủ công cho Android 15 (bắt buộc edge-to-edge với targetSdk 35), tránh lỗi khoảng trống kép ở đầu màn hình.
- **Tương tác nhẹ nhàng:** tick hoàn thành có hiệu ứng ~0,4 giây rồi việc mới rời danh sách; bấm ▶ trên bất kỳ việc nào để vào đồng hồ tập trung ngay.

---

### 3.11. Kết nối S-Link PTIT & Trợ lý học vụ

**Bài toán:** nhập tay thời khoá biểu cả năm rất mất công, và sinh viên thường không biết kịp khi lớp đổi phòng, nghỉ, học bù hay khi có điểm mới.

**Cách làm:**
- **Phân tích API của hệ thống có sẵn.** Dùng Playwright để quan sát các request của S-Link (`slink.ptit.edu.vn`), tìm ra các endpoint mà chính web dùng:
  - thời khoá biểu: `/qldt/thoi-khoa-bieu/sv/from/{ISO}/to/{ISO}`
  - lịch thi: `/khao-thi/lich-thi/...`
  - điểm học phần: `/qldt/diem-hp-sv-hk/sinh-vien/me`
  - GPA theo kỳ: `/qldt/kqht-hoc-ky/...`
- **Đăng nhập SSO Keycloak (OIDC) trong WebView.** Người dùng đăng nhập trên trang của PTIT; app chỉ đọc token OIDC từ `sessionStorage` và không bao giờ thấy mật khẩu.
  - Access token (sống 5 giờ) chỉ nằm trong RAM.
  - Refresh token (sống 30 ngày, xoay vòng) được mã hoá AES-GCM bằng khoá trong Android Keystore.
  - Khi access token hết hạn, app tự làm mới qua endpoint `token` chuẩn OIDC.
- **Chuyển buổi học có ngày thành lịch lặp hàng tuần.**
  - Gộp các bản ghi bị S-Link tách tiết (ví dụ 07:00–08:50 và 09:00–09:50 thành 07:00–09:50).
  - Bỏ các bài tự học online trên LMS.
  - Thuật toán `weekRuns` chia danh sách tuần thành các đoạn liên tiếp hoặc cách tuần (lẻ/chẵn). Với dữ liệu thật, 152 buổi học gom lại còn khoảng 20 dòng lịch.
- **Đồng bộ ngầm và phát hiện thay đổi.** `DailySyncWorker` (WorkManager, 12 giờ một lần, chỉ chạy khi có mạng) lưu ảnh chụp dữ liệu và so sánh theo `_id` từng buổi để phát hiện:
  - đổi phòng, đổi giờ, nghỉ học, học bù;
  - lịch thi mới hoặc thay đổi;
  - điểm thành phần mới, thay đổi điều kiện dự thi.

  Các thay đổi được tự ghi thành **ngoại lệ** (ROOM_CHANGED / TIME_CHANGED / CANCELED / MAKEUP) vào thời khoá biểu, kèm thông báo đẩy.
- **Tính "cần bao nhiêu điểm thi".** Từ điểm thành phần và trọng số thật của từng môn, app tính điểm thi tối thiểu để đạt từng mức chữ A+ … D theo thang PTIT, làm tròn theo bước chấm 0,25.

**Hạn chế:** S-Link không có API cho sinh viên xem mình vắng buổi nào, nên app dùng điểm chuyên cần và trạng thái dự thi làm tín hiệu cảnh báo.

### 3.12. Kế hoạch ôn thi tự điều chỉnh

`StudyPlanner` (`data/plan`) hoạt động như sau:
1. **Mục tiêu:** mỗi kỳ thi có số phút cần ôn, mặc định 3 giờ cho mỗi tín chỉ.
2. **Tìm giờ trống:** `BusyTimeProvider` gom lịch bận thật (tiết học đã tính ngoại lệ, khối thời gian, lịch thi). `FreeTimeMath` gộp các khoảng bận rồi lấy phần bù trong khung 08:00–22:00, chừa 15 phút đệm.
3. **Rải buổi ôn:** chia đều các buổi 30–90 phút từ hôm nay tới hôm trước ngày thi, mỗi buổi cách nhau 30 phút, không vượt giới hạn phút mỗi ngày.
4. **Tự chữa lành:** khi mở app và trong worker, mỗi buổi ôn đã qua được đối chiếu với bảng `focus_session`. Có phiên Tập trung ≥ 50% thời lượng thì tính là **đã ôn**; nếu không thì là **lỡ**, và phần còn thiếu được xếp bù vào chỗ trống mới, có thông báo cho người dùng.
5. **Theo sức khoẻ:** hôm nào người dùng báo "Mệt" thì giới hạn của hôm đó và hôm sau tự giảm một nửa.

### 3.13. Tìm giờ rảnh chung cho nhóm qua mã QR

- **Tạo mã:** mỗi người tạo mã `UNIPLAN1:` gồm **chỉ các khoảng bận** của 14 ngày tới (không có tên môn hay phòng). Dữ liệu là JSON được nén GZIP, mã hoá Base64 URL-safe rồi vẽ thành QR bằng ZXing.
- **Thêm bạn:** quét QR bằng Google Code Scanner (không cần xin quyền camera), hoặc dán mã nhận qua Zalo/Messenger.
- **Tìm giờ chung:** `CommonFreeTime` hợp lịch bận của mọi người theo từng ngày, rồi lấy phần bù trong khung 07:00–22:00 với độ dài tối thiểu tuỳ chọn. Ngày nào có người chưa chia sẻ thì bỏ qua.
- **Đặt họp:** bấm "Đặt họp" để thêm khối "Họp nhóm" vào lịch.

## 4. Kiến trúc hệ thống

```mermaid
flowchart TB
    subgraph UI["UI Layer – Jetpack Compose"]
        S[Screens] <--> VM[ViewModels<br/>StateFlow]
    end
    subgraph Domain["Domain Layer"]
        UC[UseCases<br/>OccurrenceGenerator · CheckConflict<br/>NextClass · GroupTasksByPriority<br/>AchievementChecker · GlobalSearch]
    end
    subgraph Data["Data Layer"]
        R[Repositories] --> DB[(Room<br/>17 bảng)]
        R --> DS[(DataStore<br/>cài đặt)]
    end
    subgraph System["Android System"]
        AM[AlarmManager] --> AR[AlarmReceiver]
        BR[BootReceiver]
        W[Widget]
    end
    VM --> UC --> R
    VM --> R
    AR --> DB
    BR --> AM
    W --> R
    H{{Hilt DI}} -.tiêm phụ thuộc.-> VM & R & AR & W
```

**Nguyên tắc:**

- **MVVM một chiều:** View chỉ đọc `StateFlow<UiState>` và gửi sự kiện lên ViewModel; ViewModel không biết gì về View.
- **Logic nghiệp vụ tách khỏi giao diện:** đặt trong `UseCase`, không phụ thuộc Android, dễ kiểm thử.
- **Thời gian được tiêm qua** `DateTimeProvider`, nên khi kiểm thử có thể "giả" ngày giờ.
- **Mọi thao tác ghi nhiều bảng** đều bọc trong `db.withTransaction { }`.

### Cấu trúc thư mục

```
com.uniplan.app/
├── UniPlanApp.kt              # Application (@HiltAndroidApp), tạo kênh thông báo, đặt lại báo thức
├── data/
│   ├── local/db/              # Room: Entities (17), DAOs, Converters, AppDatabase
│   ├── local/prefs/           # DataStore: cài đặt, khung tiết học
│   └── repository/            # 12 repository
├── domain/
│   ├── model/                 # Enums, Occurrence, TimelineItem + TimelineColumnLayout
│   └── usecase/               # OccurrenceGenerator, CheckConflict, NextClass, Eisenhower, Achievement, Search
├── notification/              # ReminderScheduler, AlarmReceiver, BootReceiver, ReminderActionReceiver
├── backup/                    # BackupManager, BackupDto
├── di/                        # Hilt modules + MIGRATION_1_2
├── util/                      # WeekCalculator, DateTimeProvider, ScheduleImporter/Exporter, VietnameseText
├── widget/                    # UniPlanWidgetProvider
└── ui/
    ├── theme/  components/    # Design system Tiimo
    ├── main/  navigation/     # MainActivity, NavHost, thanh điều hướng
    ├── today/                 # Màn Hôm nay + timeline
    ├── schedule/              # Lịch Tuần/Ngày/Tháng, form buổi học, nhập/xuất TKB
    ├── tasks/                 # Nhiệm vụ, ma trận Eisenhower, lịch thi
    ├── focus/                 # Đồng hồ tập trung, Pomodoro, âm thanh nền
    ├── coinjar/               # Trời sao tháng này
    ├── achievements/  mood/  notes/  search/  stats/  timeline/  settings/  onboarding/
```

---

## 5. Công nghệ sử dụng

| Nhóm | Công nghệ |
|---|---|
| Ngôn ngữ | Kotlin 2.2 (100%) |
| Giao diện | Jetpack Compose, Material Design 3, Canvas API |
| Kiến trúc | MVVM, Repository, UseCase (Clean Architecture) |
| Bất đồng bộ | Kotlin Coroutines, Flow / StateFlow (`combine`, `flatMapLatest`) |
| Cơ sở dữ liệu | Room 2.8 (KSP), migration, transaction |
| Lưu cài đặt | Jetpack DataStore Preferences |
| Tiêm phụ thuộc | Hilt (Dagger) 2.60 |
| Điều hướng | Navigation Compose (route có tham số) |
| Chạy nền | AlarmManager, BroadcastReceiver (`goAsync`) |
| Âm thanh | AudioTrack (tổng hợp PCM) |
| Chạy nền định kỳ | WorkManager |
| Khác | kotlinx.serialization (sao lưu JSON), FileProvider (chia sẻ ảnh TKB), AppWidgetProvider |
| Bản phát hành | R8 rút gọn mã + tài nguyên (APK release ~2 MB) |
| Kiểm thử & CI | JUnit, Room `MigrationTestHelper`, GitHub Actions |
| Build | Gradle 9 (Kotlin DSL), Version Catalog, AGP 9 |

---

## 6. Hướng dẫn cài đặt & chạy trên máy ảo

**Yêu cầu:**

- Android Studio bản mới (hỗ trợ AGP 9) với JDK đi kèm (JBR 17+)
- Android SDK Platform 37
- Máy ảo (AVD) hoặc điện thoại Android 8.0 (API 26) trở lên

**Các bước:**

```bash
git clone https://github.com/phananhh2805/UniPlan.git
```

1. Mở thư mục `UniPlan` bằng Android Studio → chờ **Gradle Sync** xong.
2. Mở **Device Manager** → tạo máy ảo (ví dụ Pixel 8, API 34/35) nếu chưa có.
3. Chọn máy ảo trên thanh công cụ → bấm **Run ▶** (`Shift + F10`).
4. (Tuỳ chọn, để dùng trợ lý AI) thêm vào file `local.properties` ở thư mục gốc dự án:
   ```
   GEMINI_API_KEY=AIza...   # lấy miễn phí tại aistudio.google.com/apikey
   ```
   Hoặc bỏ qua bước này và dán key trực tiếp trong màn **Trợ lý** của app.
5. Lần đầu mở app: làm theo 3 bước **Onboarding** → tạo **học kỳ** → thêm **môn học** và **buổi học** để timeline có dữ liệu.

**Chạy kiểm thử:**

```bash
./gradlew testDebugUnitTest          # unit test (không cần máy ảo)
./gradlew connectedDebugAndroidTest  # instrumented test (cần máy ảo đang chạy)
```

> Nếu dùng VS Code/Antigravity cùng extension Java, extension có thể tự bật một Gradle daemon bằng JRE riêng (thiếu `jlink`) và build báo lỗi `androidJdkImage … jlink.exe does not exist`. Khi đó chạy lệnh với `--no-daemon`, hoặc đặt `java.import.gradle.java.home` của extension trỏ tới JDK của Android Studio (`…/Android Studio/jbr`).

**Lưu ý khi chạy trên máy ảo:**

- Android 13+ sẽ hỏi quyền **thông báo**, hãy chọn *Cho phép* để nhận nhắc nhở. Android 14+ mặc định tắt *Báo thức & lời nhắc*; vào **Cài đặt → Cài đặt nhắc nhở** để bật.
- Âm thanh nền cần máy ảo bật âm thanh (*Extended controls → Microphone/Audio*).
- Nếu từng cài bản cũ bị lỗi, có thể *Wipe Data* máy ảo hoặc gỡ app rồi chạy lại.

---

## 7. Hạn chế & hướng phát triển

**Hạn chế hiện tại:**

- Chưa có màn hình để tạo **ngoại lệ buổi học** (nghỉ, đổi phòng, đổi giờ, học bù); logic sinh lịch và nhắc nhở đã hỗ trợ đầy đủ nhưng hiện chưa có giao diện để nhập.
- Sửa khối thời gian lặp lại áp dụng cho **cả chuỗi**, chưa sửa riêng được một ngày.
- Dữ liệu chỉ lưu trên máy, chưa đồng bộ đa thiết bị.
- Trợ lý AI cần Internet và API key Gemini; gói miễn phí có giới hạn số lượt gọi mỗi phút/ngày.

**Hướng phát triển:**

- Màn hình quản lý ngoại lệ buổi học.
- Đồng bộ đám mây (Firebase / Supabase) và đăng nhập.
- Nhập thời khoá biểu trực tiếp từ cổng đào tạo của trường.
- Kéo-thả để sắp xếp lại khối thời gian trên timeline.

---

<p align="center"><i>UniPlan – Nhìn thấy thời gian, học tập nhẹ nhàng hơn.</i></p>
