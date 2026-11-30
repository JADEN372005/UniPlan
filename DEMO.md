# 🎬 Hướng dẫn demo UniPlan – từng chức năng

Tài liệu này dùng khi **thuyết trình / bảo vệ**. Mỗi chức năng gồm:

- **Mục đích:** chức năng này để làm gì.
- **Các bước:** bấm vào đâu, nhập gì.
- **Kết quả mong đợi:** màn hình sẽ hiện gì.
- **💬 Nói gì:** câu giải thích ngắn khi trình bày, nhất là phần kỹ thuật khó.

> Thứ tự bên dưới đã được sắp để **dữ liệu của bước trước dùng lại cho bước sau**. Nên demo theo đúng thứ tự.

---

## 0. Chuẩn bị trước buổi demo (làm trước ở nhà)

### 0.1. Máy ảo

1. Android Studio → **Device Manager** → tạo máy ảo **Pixel 8, API 34 hoặc 35**.
2. Bật máy ảo, vào **Settings → System → Date & time**, kiểm tra múi giờ **GMT+7 (Bangkok/Hà Nội)**.
3. Chạy app (**Run ▶**). Nếu máy ảo từng cài bản cũ: gỡ app hoặc *Wipe Data* để bắt đầu sạch.
4. Khi app hỏi quyền **thông báo** → chọn **Cho phép**.

### 0.2. Dữ liệu mẫu để nhập nhanh thời khoá biểu

Nếu muốn demo cách dán từ Excel ở bước 2, chép sẵn đoạn sau vào ghi chú máy tính. **Đổi `T6` thành thứ của ngày demo**, và đổi giờ dòng đầu sao cho **đang diễn ra lúc demo**. Ví dụ demo lúc 9:15 thì để 09:00–10:30.

```
Lập trình Android, T6, 09:00, 10:30, A2-301
Cơ sở dữ liệu, T6, 13:00, 15:00, B1-204
Giải tích 1, T2, 07:30, 09:30, A101
Tiếng Anh 3, T4, 15:00, 17:00, C3-105
```

> Định dạng mỗi dòng: `Tên môn, Thứ (T2…CN), Giờ bắt đầu, Giờ kết thúc, Phòng`. Cách nhau bằng dấu phẩy hoặc Tab.

### 0.3. Mẹo dán chữ vào máy ảo

Copy trên máy tính rồi **nhấn giữ ô nhập trong máy ảo → Paste**. Clipboard của máy tính và máy ảo dùng chung.

---

## 1. Onboarding – thiết lập lần đầu

**Mục đích:** hướng dẫn người dùng mới tạo học kỳ, khung giờ tiết học và môn đầu tiên trong 3 bước.

**Các bước:**

1. Mở app lần đầu → màn **"Chào mừng đến UniPlan"**.
2. **Bước 1:** nhập *Tên học kỳ* (ví dụ `HK1 2026-2027`), chọn **ngày bắt đầu trước hôm nay** và **ngày kết thúc sau hôm nay** → **Tiếp**.
3. **Bước 2:** xem khung giờ tiết học mặc định → **Tiếp**.
4. **Bước 3:** có thể bỏ qua (môn học sẽ được tạo tự động ở bước 2 khi nhập TKB) → **Hoàn tất**.

**Kết quả mong đợi:** vào màn **Hôm nay**, thấy lời chào theo giờ ("Chào buổi sáng ☀️"…) và dòng *"Tuần X · HK1 2026-2027"*.

**💬 Nói gì:** *"Ngày bắt đầu học kỳ được dùng để tính 'tuần thứ mấy', là nền tảng cho quy tắc học tuần chẵn/lẻ ở phần sau."*

---

## 2. Nhập thời khoá biểu

**Mục đích:** nhập cả thời khoá biểu một lần, mỗi buổi học là một thẻ có ô nhập riêng.

**Các bước – cách 1: nhập từng ô**

1. Thanh dưới → tab **Lịch** → bấm biểu tượng **Nhập TKB** trên thanh tiêu đề.
2. Ở chế độ **📝 Nhập từng ô**, điền thẻ số 1:
   - **Tên môn học:** `Lập trình Android` (có thể chạm vào gợi ý môn đã có bên dưới ô);
   - **Thứ:** chạm vào vòng tròn **T6**;
   - **Bắt đầu / Kết thúc:** chạm vào ô giờ → chọn giờ trên đồng hồ;
   - **Phòng:** `A2-301`.
3. Bấm **Thêm buổi học**: thẻ mới tự lấy cùng thứ và bắt đầu ngay sau buổi trước.
4. Bấm biểu tượng **nhân bản** trên một thẻ để chép môn đó sang thứ khác (ví dụ môn học 2 buổi/tuần).
5. Thử để trống tên một thẻ rồi bấm **Nhập N buổi**: thẻ lỗi được viền đỏ và danh sách tự cuộn tới đó.
6. Sửa lại → bấm **Nhập N buổi**.

**Các bước – cách 2: dán từ Excel/CSV**

1. Chọn **📋 Dán CSV / Excel**, dán đoạn dữ liệu mẫu ở mục 0.2.
2. App báo "Đọc được N buổi học hợp lệ" → bấm **Chuyển sang từng ô** để kiểm tra lại từng buổi, hoặc bấm **Nhập** luôn.

**Kết quả mong đợi:**

- Hiện thông báo "Đã nhập N buổi học"; lịch tuần hiện đủ các môn, mỗi môn một màu.
- Vào **Cài đặt → Danh sách môn học**: thấy các môn được **tạo tự động**.

**💬 Nói gì:** *"Mỗi trường là một ô riêng, chọn thứ bằng một chạm và chọn giờ bằng đồng hồ nên không thể gõ sai định dạng. Đổi giờ bắt đầu thì giờ kết thúc tự dời theo, giữ nguyên thời lượng. Vẫn giữ chế độ dán từ Excel, và dữ liệu dán vào có thể chuyển thành từng thẻ để soát lại trước khi lưu."*

---

## 3. Thêm buổi học & phát hiện trùng lịch ⭐

**Mục đích:** trình bày kỹ thuật **quy tắc lặp tuần chẵn/lẻ** và **thuật toán phát hiện trùng lịch**.

### 3a. Trùng lịch thật

1. Tab **Lịch** (hoặc nút **Thêm → Buổi học** ở màn Hôm nay).
2. Chọn môn **Giải tích 1**, *Thứ trong tuần* = **cùng thứ với "Lập trình Android"**, chọn tiết sao cho **giờ chồng lên** buổi đó, tuần học **Mọi tuần**.
3. Bấm **Lưu buổi học**.

**Kết quả mong đợi:** hộp thoại **"Trùng lịch học"** liệt kê buổi bị trùng, có hai lựa chọn **Sửa lại** / **Vẫn lưu**. Bấm **Sửa lại**.

### 3b. Cùng giờ nhưng KHÔNG trùng (tuần chẵn/lẻ)

1. Sửa buổi "Lập trình Android" thành **Tuần lẻ**.
2. Thêm buổi mới cùng thứ, cùng giờ, chọn **Tuần chẵn** → **Lưu**.

**Kết quả mong đợi:** **không** báo trùng. Ở lịch tuần, bấm **Tuần sau / Tuần trước** để thấy hai môn **thay phiên nhau**.

**💬 Nói gì:** *"Thuật toán không chỉ so giờ mà còn duyệt từng tuần trong khoảng giao nhau và kiểm tra mẫu chẵn/lẻ của cả hai môn, bỏ qua cả những buổi đã bị nghỉ. Độ phức tạp O(N × số tuần), chạy tức thì."*

---

## 4. Lịch Tuần / Ngày / Tháng & chia sẻ ảnh TKB

**Mục đích:** xem lịch theo nhiều góc nhìn, chia sẻ TKB cho bạn bè.

**Các bước:**

1. Tab **Lịch** → chuyển lần lượt **Tuần**, **Ngày**, **Tháng**. Chế độ **Ngày** là lưới giờ có vạch "bây giờ"; chế độ **Tháng** là lịch tháng có chấm màu theo môn, chạm một ngày để xem các tiết bên dưới.
2. Dùng **‹ ›** để chuyển tuần, bấm **Hôm nay** để quay về.
3. Bấm biểu tượng **Chia sẻ ảnh TKB**.

**Kết quả mong đợi:**

- Chế độ **Ngày**: các buổi **chồng giờ** được chia thành **cột song song** (thấy rõ nếu ở bước 3a đã bấm *Vẫn lưu*).
- Chia sẻ: hiện bảng chia sẻ của Android với một **ảnh PNG thời khoá biểu** do app vẽ ra.

**💬 Nói gì:** *"Ảnh được vẽ bằng Canvas rồi chia sẻ qua FileProvider. Ở chế độ Ngày, thuật toán xếp cột gom các sự kiện giao nhau thành cụm rồi xếp tham lam vào cột trống đầu tiên."*

---

## 5. Màn Hôm nay – timeline thời gian thực ⭐

**Mục đích:** trình bày timeline trực quan kiểu Tiimo, cập nhật theo thời gian.

**Các bước:**

1. Tab **Hôm nay**.
2. Chỉ vào thẻ **"ĐANG DIỄN RA"** (buổi Lập trình Android đặt trùng giờ demo ở mục 0.2).
3. Cuộn xuống **Lịch trình**.
4. Ở **dải ngày** phía trên, bấm sang **ngày mai**, rồi bấm **"Về hôm nay"**.

**Kết quả mong đợi:**

- Thẻ "Đang diễn ra" có **vòng tiến độ + thanh tiến độ** và dòng "còn X phút".
- Timeline: mỗi mục là một **ô màu pastel có emoji**, ô **cao theo thời lượng**; mục đã qua **mờ đi**; có **vạch đỏ "Bây giờ"** nằm đúng vị trí.
- Đổi ngày: timeline đổi ngay theo ngày được chọn.

**💬 Nói gì:** *"Màn này gộp 4 nguồn (buổi học, khối thời gian, lịch thi, hạn nộp) bằng Kotlin Flow. Khi đổi ngày, `flatMapLatest` huỷ truy vấn cũ ngay. Cứ 30 giây đồng hồ nội bộ cập nhật một lần nên vạch 'Bây giờ' và tiến độ tự chạy, không cần tải lại."*

> **Mẹo:** để thẻ chuyển từ "Đang diễn ra" sang "Tiếp theo", vào **Settings máy ảo → Date & time**, tắt *Set time automatically*, đổi giờ sang sau 10:30 rồi quay lại app.

---

## 6. Khối thời gian (tự lên kế hoạch)

**Mục đích:** người dùng tự xếp thời gian tự học, nghỉ ngơi, thể dục vào lịch.

**Các bước:**

1. Màn Hôm nay → nút **+ Thêm** (góc dưới) → **Khối thời gian**.
2. Tên: `Tự học Android`, danh mục **Tự học**, chọn giờ trống trong hôm nay → **Lưu khối thời gian**.

**Kết quả mong đợi:** timeline Hôm nay có thêm ô **📚 Tự học Android** đúng vị trí giờ.

---

## 7. Nhiệm vụ & ma trận Eisenhower ⭐

**Mục đích:** quản lý bài tập, tự phân loại mức độ ưu tiên.

**Chuẩn bị 4 nhiệm vụ** (nút **+ Thêm → Nhiệm vụ**, hoặc tab **Việc → Thêm việc**):

| Tiêu đề | Mức ưu tiên | Hạn nộp | Sẽ vào nhóm |
|---|---|---|---|
| Nộp báo cáo Android | Cao | **ngày mai** | 🔥 Làm ngay |
| Ôn thi Giải tích | Cao | **10 ngày sau** | 🗓️ Lên kế hoạch |
| Nộp phiếu khảo sát | Thấp | **hôm nay**, vài giờ nữa | ⚡ Xử lý nhanh |
| Đọc sách Clean Code | Thấp | không đặt hạn | 🌙 Để sau |

Với nhiệm vụ đầu tiên, bấm **Thêm việc con** và thêm 2–3 việc con.

**Các bước:**

1. Tab **Việc** → xem danh sách được **chia 4 nhóm** có màu và emoji.
2. Bấm biểu tượng **lưới** góc phải → xem dạng **ma trận 2×2**.

**Kết quả mong đợi:** 4 nhiệm vụ nằm đúng 4 ô như bảng trên.

**💬 Nói gì:** *"'Gấp' là hạn trong 48 giờ tới, 'Quan trọng' là ưu tiên Cao. App tự xếp vào 4 nhóm, trong mỗi nhóm sắp theo hạn gần nhất, người dùng không phải tự phân loại."*

---

## 8. Hoàn thành việc → thắp sao (và thu hồi) ⭐

**Mục đích:** trình bày tính nhất quán dữ liệu của hệ thống thưởng.

**Các bước:**

1. Tab **Việc** → bấm **vòng tròn** bên trái "Nộp báo cáo Android".
2. Mở **Hôm nay → thẻ "Trời sao tháng này"**: thấy **1 ngôi sao vàng** mới (đang nhấp nháy).
3. Quay lại tab **Việc → Đã xong**, bấm vòng tròn để **bỏ tick** việc đó.
4. Mở lại Trời sao.

**Kết quả mong đợi:**

- Tick: hiệu ứng gạch ngang rồi việc rời danh sách; sao **vàng** xuất hiện (ưu tiên Cao → sao vàng).
- Bỏ tick: ngôi sao **biến mất**. Tick lại: chỉ có **1 sao**, không bị cộng trùng.

**💬 Nói gì:** *"Đánh dấu hoàn thành và cộng sao nằm trong cùng một transaction của Room. Bỏ tick thì sao bị thu hồi, tick nhiều lần cũng không cộng trùng. Nếu xoá một việc đã xong thì sao vẫn được giữ, vì thành tích không nên mất."*

---

## 9. Trời sao tháng này ⭐

**Mục đích:** gamification trực quan thay cho đếm điểm khô khan.

**Chuẩn bị:** hoàn thành thêm 3–4 nhiệm vụ thuộc **cùng một môn** và vài nhiệm vụ khác môn/độ ưu tiên.

**Các bước:**

1. Hôm nay → thẻ **🌌 Trời sao tháng này** (hoặc tab **Thống kê → Trời sao tháng này**).
2. Chỉ vào các **chòm sao** (sao cùng môn được nối với nhau).
3. **Chạm vào một ngôi sao**.
4. Bấm **Đổi mục tiêu** → nhập `5` → **Lưu**.
5. Bấm **‹** để xem tháng trước.

**Kết quả mong đợi:**

- Sao 4 cánh lấp lánh, màu theo loại (đồng / bạc / vàng / tập trung); thỉnh thoảng có **sao băng**.
- Chạm sao: bảng chi tiết gồm *tên việc, chòm sao (môn), nguồn, thời điểm, đúng hạn hay trễ*.
- Đổi mục tiêu nhỏ: **mặt trăng tròn hơn**; đạt mục tiêu → **trăng tròn 🌕**.
- Thoát rồi mở lại: **sao vẫn ở đúng vị trí cũ**.

**💬 Nói gì:** *"Toàn bộ vẽ bằng Canvas, không dùng ảnh. Mỗi sao có một seed lưu trong cơ sở dữ liệu nên vị trí luôn cố định. Thuật toán gom sao cùng môn quanh một tâm, thử nhiều vị trí để sao không đè lên nhau. Mặt trăng là một hình tròn bóng tối được cắt (clip) và dịch dần theo phần trăm mục tiêu."*

---

## 10. Đồng hồ tập trung & Pomodoro ⭐

**Mục đích:** hỗ trợ tập trung, âm thanh nền tự tổng hợp.

**Các bước:**

1. Tab **Việc** → bấm nút **▶** trên nhiệm vụ "Ôn thi Giải tích" (vào đồng hồ, tên việc hiện ở trên).
2. Chọn **5p** → bấm **▶** lớn.
3. Ở mục *Âm thanh nền* chọn **🌧️ Mưa nhẹ**, rồi **🌊 Ồn trắng** (bật loa máy tính).
4. Bấm **+5 phút**, rồi **⏸ Tạm dừng** và **■ Kết thúc**.
5. Chọn **🍅 Pomodoro 4 × 25p** để cho xem chấm chu kỳ.

**Kết quả mong đợi:**

- Vòng thời gian lớn **co dần** theo thời gian còn lại.
- Có tiếng mưa / tiếng ồn trắng phát liên tục.
- Chế độ Pomodoro hiện 4 chấm chu kỳ và chữ "Chu kỳ 1/4"; giờ nghỉ thì vòng chuyển màu xanh mint.

**💬 Nói gì:** *"Âm thanh không dùng file mp3. App tự sinh tín hiệu PCM bằng AudioTrack: ồn trắng là số ngẫu nhiên, còn tiếng mưa là ồn trắng cho qua bộ lọc thông thấp `y = 0.92·y_trước + 0.08·x`. Pomodoro là một máy trạng thái: 4 phiên tập trung xen nghỉ ngắn, sau đó nghỉ dài."*

> **Lưu ý:** chỉ phiên **từ 25 phút trở lên** mới được thắp sao "Tập trung". Khi demo với 5 phút, màn hoàn thành sẽ ghi rõ điều này. Muốn cho xem màn **"🎉 Tuyệt vời!"** mà không chờ lâu: chọn **5p** rồi để chạy hết (có thể nói tiếp phần khác trong lúc chờ).

---

## 11. Lịch thi

**Các bước:**

1. Tab **Việc → Lịch thi → Lịch thi** (nút dưới).
2. Môn thi **Giải tích 1**, loại `Cuối kỳ`, chọn ngày **3 ngày sau**, phòng `A101` → **Lưu lịch thi**.
3. Thêm một lịch thi nữa vào **hôm nay**, vài giờ sau.

**Kết quả mong đợi:**

- Thẻ có **ô ngày** màu hồng và nhãn đếm ngược **"còn 3 ngày"**.
- Lịch thi hôm nay xuất hiện trên **timeline Hôm nay** với biểu tượng 📝.

---

## 12. Mục tiêu tuần

**Các bước:**

1. Hôm nay → mục **Mục tiêu tuần → + Thêm**.
2. Tên `Hoàn thành 5 bài tập`, số lượng `5`, chọn **✅ Nhiệm vụ** → **Thêm**.
3. Bấm nút **+** trên thẻ mục tiêu vài lần.

**Kết quả mong đợi:** thanh tiến độ tăng dần; đủ 5/5 thì biểu tượng đổi thành **🏆**.

---

## 13. Check-in tâm trạng & cảnh báo kiệt sức

**Các bước:**

1. Hôm nay → khung **"Hôm nay bạn thấy thế nào?"** → chọn **😴 Mệt mỏi**.
2. Bấm **Lịch sử** để xem thống kê 30 ngày.

**Demo cảnh báo kiệt sức (cần đổi ngày máy ảo):**

1. Settings máy ảo → Date & time → tắt tự động → **lùi về 2 ngày trước** → mở app, chọn 😴.
2. Đổi sang **hôm qua** → chọn 😴.
3. Trả về **hôm nay** → chọn 😴.

**Kết quả mong đợi:** màn Hôm nay hiện thẻ **🫖 "Nhẹ nhàng thôi nhé – 3 ngày liền bạn thấy mệt…"**.

**💬 Nói gì:** *"Mỗi ngày lưu một bản ghi tâm trạng (ràng buộc UNIQUE theo ngày). Nếu 3 bản ghi gần nhất liên tiếp là 'Mệt mỏi', app nhắc người dùng giảm tải."*

> Nhớ **bật lại giờ tự động** sau khi demo xong phần này.

---

## 14. Thành tựu & huy hiệu

**Các bước:**

1. Tạo nhiệm vụ có hạn **3 ngày sau** rồi **tick hoàn thành ngay**.
2. **Cài đặt → Thành tựu & Huy hiệu** (hoặc **Thống kê → Huy hiệu thành tích**).

**Kết quả mong đợi:** đã mở khoá **Hoàn thành nhiệm vụ đầu tiên** và **Early Bird** (xong sớm hơn hạn từ 2 ngày); các huy hiệu khác còn khoá.

**💬 Nói gì:** *"Có 14 huy hiệu, được xét lại mỗi khi hoàn thành việc hoặc check-in. Mỗi huy hiệu chỉ mở một lần nhờ ràng buộc UNIQUE."*

---

## 15. Ghi chú bài giảng (Markdown)

**Các bước:**

1. **Cài đặt → Ghi chú bài giảng** (hoặc **+ Thêm → Ghi chú bài giảng**).
2. Tiêu đề `Bài 3 – Room Database`, chọn môn **Lập trình Android**.
3. Dùng thanh công cụ: **# Tiêu đề**, **B Đậm**, **☑ Checklist** → lưu.
4. Ở danh sách, gõ vào ô **"Tìm kiếm ghi chú..."**.

**Kết quả mong đợi:** ghi chú gắn đúng môn, các nút chèn đúng cú pháp Markdown, tìm kiếm lọc ngay khi gõ.

---

## 16. Tìm kiếm toàn cục

**Các bước:** Hôm nay → biểu tượng **🔍** → gõ `Android`.

**Kết quả mong đợi:** kết quả chia 3 nhóm **Nhiệm vụ / Ghi chú / Môn học**; bấm vào một kết quả để mở chi tiết.

---

## 17. Thống kê & phân tích

**Các bước:** tab **Thống kê**, cuộn từ trên xuống.

**Kết quả mong đợi:**

- **⏱️ Thời gian Focus theo môn:** biểu đồ cột.
- **📊 Phân bổ khối thời gian:** biểu đồ tròn theo danh mục.
- **🟩 Heatmap hoạt động 28 ngày:** kiểu GitHub, ô càng đậm càng nhiều việc xong.
- **📈 Xu hướng năng lượng & tâm trạng.**

**💬 Nói gì:** *"Các biểu đồ tự vẽ bằng Canvas của Compose, không dùng thư viện biểu đồ ngoài."*

---

## 18. Widget màn hình chính

**Các bước:**

1. Về màn hình chính máy ảo → **nhấn giữ vùng trống → Widgets**.
2. Tìm **UniPlan** → kéo widget ra màn hình.

**Kết quả mong đợi:** widget **"🎓 UniPlan Hôm nay"** hiện tiết học đang diễn ra / sắp tới và nhiệm vụ ưu tiên; bấm vào widget để mở app.

---

## 19. Giao diện: Dark Mode, màu nhấn, Material You

**Các bước:**

1. Tab **Cài đặt → Chế độ hiển thị** → chọn **Tối**.
2. Ở **Màu chủ đạo (Tiimo Pastel)** đổi lần lượt Coral / Teal / Lavender / Mint / Blue.
3. Bật **Dynamic Color (Material You)** (Android 12+).

**Kết quả mong đợi:** toàn app đổi màu ngay. Ở chế độ tối, các ô pastel vẫn **đọc rõ chữ**.

**💬 Nói gì:** *"Nhóm tự xây design system theo Tiimo: bảng màu, chữ, bo góc và bộ component dùng chung như dải ngày, tick tròn, vòng tiến độ, thanh điều hướng dạng viên thuốc."*

---

## 20. Sao lưu & khôi phục

**Các bước:**

1. **Cài đặt → Sao lưu & Khôi phục → Tạo tệp sao lưu** → lưu vào *Downloads*.
2. Xoá vài nhiệm vụ cho thấy dữ liệu đã thay đổi.
3. **Chọn tệp JSON khôi phục** → chọn tệp vừa tạo.

**Kết quả mong đợi:** các nhiệm vụ vừa xoá **quay trở lại**, toàn bộ dữ liệu y như lúc sao lưu.

**💬 Nói gì:** *"Khôi phục chạy trong một transaction: xoá dữ liệu cũ rồi chèn lại theo đúng thứ tự khoá ngoại. Nếu tệp lỗi giữa chừng thì rollback toàn bộ, dữ liệu cũ không bị mất. Tệp có ghi schemaVersion để chặn tệp từ phiên bản mới hơn."*

---

## 21. Trợ lý AI (Google Gemini) ⭐

**Chuẩn bị:** máy ảo có Internet; có API key Gemini (aistudio.google.com/apikey → *Create API key*). Đặt sẵn trong `local.properties` (`GEMINI_API_KEY=...`) trước khi build, hoặc dán trong app ở lần mở đầu.

**Các bước:**

1. Màn Hôm nay → chạm ô **"Hỏi trợ lý…"** ngay dưới lời chào (hoặc nút **+ → Nhờ trợ lý**).
2. Lần đầu: dán API key → **Lưu và bắt đầu**.
3. Bấm gợi ý **"Mai mình học những môn gì, mấy giờ?"** → trợ lý trả lời đúng theo thời khoá biểu đã nhập.
4. Gõ: `Nhắc mình nộp báo cáo Android tối thứ 6` → hiện thẻ **Nhiệm vụ** có hạn → bấm **Thêm** → mở tab **Việc** thấy việc mới.
5. Gõ: `Lên lịch tự học tối nay giúp mình` → hiện 2–4 thẻ **Khối thời gian** nằm ở giờ trống → **Thêm tất cả** → về màn Hôm nay thấy chúng trên timeline.
6. Vào một nhiệm vụ (tab Việc → chạm việc) → bấm **Chia nhỏ bằng trợ lý AI** → danh sách việc con được điền tự động kèm số phút.

**💬 Nói gì:** *"Mỗi lần hỏi, app gửi kèm lịch 7 ngày tới, nhiệm vụ và lịch thi thật của người dùng vào ngữ cảnh, nên AI không bịa. AI bị ép trả về JSON theo schema gồm câu trả lời và danh sách hành động; app hiển thị hành động thành thẻ và chỉ lưu khi người dùng bấm Thêm. Key nằm trong local.properties nên không bị đưa lên git."*

> Nếu báo "hết lượt miễn phí", đợi khoảng 1 phút rồi thử lại.

---

## ⚠️ Những phần KHÔNG nên demo trực tiếp

| Phần | Lý do | Cách trình bày thay thế |
|---|---|---|
| **Thông báo nhắc hạn nộp / lịch thi** | Bộ lập lịch AlarmManager đã cài đặt, nhưng khi lưu nhiệm vụ/lịch thi **app chưa tạo bản ghi nhắc nhở** nên thông báo chưa phát | Trình bày bằng **code + sơ đồ** ở README mục 3.4 (cửa sổ 7 ngày, xử lý chế độ Doze, BootReceiver) |
| **Nhắc buổi học, giờ không làm phiền** (trong *Cài đặt nhắc nhở*) | Mới có công tắc trên giao diện, chưa có xử lý phía sau | Không bật/tắt khi demo |
| **Ngoại lệ buổi học** (nghỉ, học bù, đổi phòng, đổi giờ) | Logic xử lý đã có trong `OccurrenceGenerator`, nhưng **chưa có màn hình nhập ngoại lệ** | Trình bày bằng **sơ đồ + code** ở README mục 3.1 |

---

## ⏱️ Kịch bản rút gọn 7 phút

Nếu thời gian ít, demo theo thứ tự sau (dữ liệu đã chuẩn bị sẵn từ trước):

| Thời gian | Nội dung | Mục |
|---|---|---|
| 0:00 – 1:00 | Màn Hôm nay: thẻ "Đang diễn ra", timeline, vạch "Bây giờ", đổi ngày | 5 |
| 1:00 – 2:00 | Thêm buổi học trùng giờ → cảnh báo; tuần chẵn/lẻ không trùng | 3 |
| 2:00 – 3:00 | Tab Việc: 4 nhóm Eisenhower, xem dạng lưới | 7 |
| 3:00 – 4:00 | Tick hoàn thành → sao vàng; bỏ tick → sao biến mất | 8 |
| 4:00 – 5:00 | Trời sao: chòm sao, chạm sao, trăng tròn theo mục tiêu | 9 |
| 5:00 – 6:00 | Đồng hồ tập trung + âm thanh mưa tự tổng hợp | 10 |
| 6:00 – 7:00 | Dark Mode + sao lưu/khôi phục | 19, 20 |

---

## 🛠️ Xử lý sự cố khi demo

| Hiện tượng | Cách xử lý |
|---|---|
| Timeline trống | Kiểm tra học kỳ có **bao gồm hôm nay** không (Cài đặt → Quản lý học kỳ → *Đặt làm học kỳ hiện tại*) |
| Không thấy thẻ "Đang diễn ra" | Giờ buổi học chưa bao trùm giờ hiện tại; sửa giờ buổi học hoặc giờ máy ảo |
| Không có tiếng âm thanh nền | Bật âm lượng máy ảo (nút âm lượng bên cạnh máy ảo) và loa máy tính |
| App văng khi mở | Gỡ app trên máy ảo rồi Run lại (dữ liệu từ bản cũ có thể không tương thích) |
| Widget không có trong danh sách | Chạy app ít nhất một lần sau khi cài, rồi mở lại danh sách Widgets |
