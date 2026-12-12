# vBook – Legado Bridge (LAN)

Import nguồn JSON vào Legado-R, bật **Khám phá** cho nguồn truyện chữ, manga, phim hoặc audio, rồi bật **Web Service**. Cấu hình **Địa chỉ dịch vụ web Legado** trong extension **Legado Bridge**: mặc định `http://127.0.0.1:1122` khi cả hai app chạy trên cùng điện thoại; thiết bị khác dùng địa chỉ LAN và cổng hiện trên Legado. Không chuyển tiếp cổng lên Internet. Bật **Dùng bản dịch của Legado** nếu muốn áp dụng cấu hình dịch của máy chủ.

Trong vBook, mở **Nguồn Legado → nhóm nội dung → Danh mục**, hoặc **Tìm kiếm**. Tìm nhanh hỏi tối đa 8 nguồn có hỗ trợ tìm kiếm (4 đồng thời); dùng bộ lọc **Nguồn Legado** để tìm trong bất kỳ nguồn phù hợp nào, kể cả ngoài 8 nguồn đó (tìm nhanh ưu tiên có đủ các nhóm nội dung). Danh mục tương tác cần nhập liệu/chạy hành động không được đưa sang vBook. Nguồn mới xuất hiện khi tải lại danh sách, không cần rebuild extension.

Mở truyện → **Thêm vào tủ sách trong vBook** → đọc ở vBook. Bridge không thêm truyện, ghi tiến độ hay chuyển chương sang Tủ sách Legado. Không đồng bộ thư viện hai chiều. Legado vẫn phải chạy để tải chương chưa có trong bộ nhớ vBook.

Mã truyện Bridge phụ thuộc vào cặp nguồn/truyện, còn mã chương phụ thuộc vào mục lục thật của cuốn đó. Các định danh không chứa URL gốc. Legado lưu dữ liệu phân giải trong thư mục riêng của app và dựng lại mục lục khi mất cache hoặc khởi động lại; đổi IP/cổng cùng máy không đổi liên kết trên kệ vBook (chỉ cập nhật cấu hình extension). Nếu xóa dữ liệu Legado, tắt/xóa nguồn, hoặc nguồn đổi URL truyện/chương, có thể phải mở lại truyện từ Khám phá. Không sao chép kho phân giải sang máy khác hoặc đồng bộ các cấu hình đăng nhập.

Các route mới đều là GET, tiền tố `/getExploreBridge`:
- `Sources`, `Categories?sourceId=…`
- `Books?sourceId=…&categoryId=…&page=…` hoặc `Books?sourceId=…&query=…&page=…`
- `Search?query=…&page=…`
- `Info?id=…`, `Toc?id=…`, `Content?id=…&chapterId=…`, `Cover?id=…`

API Web/Tủ sách cũ và danh sách Relay không đổi. Bridge chỉ trả metadata tối thiểu, văn bản chương, bìa và mã tài nguyên ảnh/luồng; không trả cookie, URL gốc, cấu hình nguồn hay tiến độ Legado. Extension vBook được cài riêng; APK này cung cấp phía Legado-R của kết nối.

## Manga, phim và audio

Dùng bản Legado-R và extension Bridge có hỗ trợ đa phương tiện. Bản Legado-R chỉ có Bridge truyện chữ không đủ để đọc manga, phim hoặc audio. Kệ vBook giữ nguyên link cũ; loại
nội dung nằm trong chi tiết, không tạo extension riêng cho từng trang nguồn.

- Manga: `Content` trả `format: "comic"` và danh sách mã ảnh đúng thứ tự. Extension
  đưa URL ảnh của Legado vào trình đọc vBook; không tải bằng URL gốc của nguồn. Nếu phản hồi manga không có ảnh, Bridge báo rõ thay vì mở chương trắng.
- Phim và audio: cùng một extension, `detail` dùng `video/series` cho phim và `audio/album` cho audio có mục lục. `Content` trả `format: "video"`/`"audio"` và mã luồng. vBook gọi
  `chap → track` rồi phát qua Legado; Range và HLS dùng bộ phát media sẵn có.
  Các mã có thời hạn; mở lại tập để lấy mã mới. Bridge không gửi cookie/header
  nguồn cho vBook. Nguồn tắt Khám phá hoặc bị xóa không còn cấp tài nguyên.
- Không hỗ trợ nguồn chỉ tải file, nguồn chỉ có trình phát nhúng chưa phân giải
  được thành luồng, hoặc DRM. Nguồn yêu cầu đăng nhập phải chạy được trong Legado
  trước. Luồng đa host cần xác minh riêng nếu CDN yêu cầu header riêng.

Nghiệm thu Android: từ mỗi nhóm mở một mục ngoài Tủ sách, kiểm tra hai chương/tập,
thứ tự ảnh manga, phát và tua phim/audio, thử lại từ Tủ sách vBook sau khi khởi
động lại Legado. So sánh kệ và tiến độ Legado trước/sau. Fixture không thay thế
cho việc mở trình đọc/trình phát trên thiết bị.

### Dữ liệu chương theo loại

API `/getExploreBridgeContent` trả `data.format` và trường nội dung tương ứng:

| `format` | Nội dung |
| --- | --- |
| `text` | `content`: văn bản chương |
| `comic` | `images`: mảng đường dẫn tải ảnh theo thứ tự trang |
| `video` | `streams`: mảng đường dẫn luồng video |
| `audio` | `streams`: mảng đường dẫn luồng audio |

Ghép đường dẫn bắt đầu bằng `/` vào địa chỉ Web Service Legado đang truy cập.
Tải ảnh nhận dữ liệu ảnh, không phải JSON; luồng phát đi qua endpoint media của
Legado. API giữ `resources` (mã cũ) và `hls` cho extension hiện có. Không trả
URL gốc, header hay cookie của nguồn.
