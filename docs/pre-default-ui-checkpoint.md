# Mốc trước khi làm lại giao diện Mặc định

Mốc 24/12/2026 lưu mã nguồn Android và Web đang dùng trước đợt làm lại giao diện Mặc định. Mã nguồn được tích hợp trên main ở commit `06a89630a1f477e97e1b945a58fa407123809906` của Legado-R-qt, giữ lịch sử và cấu hình của bản 3.26.1220.1. Các thay đổi giao diện Mặc định mới vẫn ở giai đoạn thiết kế.

Mốc này dùng để quản lý mã nguồn. Phiên bản ứng dụng và changelog phát hành của 3.26.1220.1 được giữ nguyên.

## Mở một bản mã nguồn cũ để kiểm tra

Từ bản sao repo, thay `<commit>` bằng SHA của mốc đã xác minh:

```sh
git worktree add --detach build/inspect-checkpoint <commit>
```

Dùng commit có thêm tài liệu này để mở mã nguồn hiện tại trước đợt làm lại UI. Dùng `06a89630a1f477e97e1b945a58fa407123809906` để mở main trước khi tích hợp mốc.

Nếu cần hoàn tác một lần tích hợp đã được đưa lên main, tạo nhánh từ main hiện tại và tạo commit revert. Với merge commit, dùng `git revert -m 1 <merge-sha>` rồi kiểm tra thay đổi qua pull request. Việc quay lại một mốc mã nguồn không phục hồi dữ liệu đã thay đổi trong app trên điện thoại.
