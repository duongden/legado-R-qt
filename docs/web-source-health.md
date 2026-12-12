# Kiểm tra nguồn — Web Services LAN

Mở **Quản lý nguồn sách → Kiểm tra nguồn**. Nhập tên truyện thử, chọn tối đa 5 nguồn đã lưu rồi bấm **Kiểm tra lựa chọn**. Có thể bấm **Kiểm tra** trên một dòng. Chọn dòng nguồn để xem bốn bước: **Tìm kiếm → Chi tiết → Mục lục → Nội dung**. Nội dung thử lấy chương văn bản đọc được đầu tiên, bỏ qua tên tập và chương bị khóa chưa mua.

- Tìm kiếm hiển thị số kết quả hợp lệ trên trang đầu. Chi tiết cho biết các trường trống (tên, tác giả, giới thiệu, bìa), mục lục có số mục, nội dung có mẫu tối đa 160 ký tự, không phải log hoặc HTML gốc.
- Nếu một bước lỗi hoặc quá 12 giây, bỏ qua các bước sau. Một lượt hoàn tất từ 8 giây trở lên được đánh dấu **Chậm**. Trạng thái và thời gian xem được khi lọc theo **Đạt / Chậm / Lỗi / Chưa kiểm tra / Đã tắt**.
- **Dừng sau nguồn hiện tại** không gửi yêu cầu kiểm tra nguồn kế tiếp. Mỗi lần chỉ chạy một nguồn trên máy chủ. Không tự kiểm tra khi mở trang; việc này có gửi yêu cầu đọc tới website nguồn.
- Lịch sử tối đa 250 báo cáo lưu theo địa chỉ Web Service trên trình duyệt. Đoạn mẫu chỉ ở phiên hiện tại, không lưu vào lịch sử. Mẫu được chuyển thành văn bản và che chuỗi trông giống URL/thông tin xác thực; không coi đó là công cụ bảo đảm loại hết mọi dữ liệu nhạy cảm do rule nguồn tạo.
- Nguồn chỉ được đọc bằng engine preview. Tab này không gọi lưu nguồn, đổi nhóm, thay trạng thái bật/tắt, thêm sách vào kệ hay ghi tiến độ. Gỡ lỗi cũ và RSS giữ nguyên. Các route chẩn đoán mới chỉ thuộc Web Services LAN, không được thêm vào Relay và không phải MCP.

Kiểm thử: chạy `SourceHealthProbeTest` cho dữ liệu mẫu, bước lỗi/quá giờ, kiểm tra không chạy qua bước lỗi và không thử chương bị khóa; kiểm tra giao diện Web từ nguồn mẫu tới báo cáo, lọc và tải lại.
