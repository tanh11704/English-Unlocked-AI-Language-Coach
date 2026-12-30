# EUALC-32 · Bộ vector FSRS-5

Kotlin và Swift đọc cùng [vectors.json](vectors.json) từ test resources. Nguồn là
[py-fsrs 5.1.3](https://pypi.org/project/fsrs/5.1.3/) với tham số mặc định.
Bộ kiểm thử có 6 chuỗi × 3 mức retention (0.90, 0.80, 0.97), tổng cộng 96 lượt.
Mỗi chuỗi khởi đầu bằng thẻ NEW. Reference dùng Learning bước 0 cho thẻ chưa ôn.

- Cộng `elapsedSeconds` vào thời điểm trước đó, bắt đầu từ `start` (Unix giây UTC).
- Rating 1–4 lần lượt là Again, Hard, Good, Easy. `draw` cố định giá trị lấy mẫu cho fuzz.
- `retrievability` đo ngay trước khi ôn. Difficulty, stability, state, step và due
  là kết quả sau khi ôn. Sai số tuyệt đối tối đa 1e-6 cho D, S, R. So khớp chính xác
  trạng thái, bước và thời điểm đến hạn theo giây.
- Mỗi bước dùng trạng thái do chính engine trả về ở bước trước.

## Xác minh nguồn

Từ thư mục gốc, chạy Python ≥3.10 với wheel gốc, không cần cài vào dự án.
Lệnh chỉ so sánh kết quả, không ghi đè fixture.

```bash
(
  set -eu
  work=$(mktemp -d)
  wheel="$work/fsrs-5.1.3-py3-none-any.whl"
  curl -fsSL https://files.pythonhosted.org/packages/2b/14/a82ec7f5129568248429e3e81c8cba93d2e535408068913c6611b8e4da30/fsrs-5.1.3-py3-none-any.whl -o "$wheel"
  echo "242616570261d79318b3a9af22de93e97806b9813cc7194c2a0d844959d36726  $wheel" | shasum -a 256 -c -
  PYTHONPATH="$wheel" python3 tests/fsrs/generate.py > "$work/reference.json"
  cmp "$work/reference.json" tests/fsrs/vectors.json
)
```
