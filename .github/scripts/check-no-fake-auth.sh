#!/usr/bin/env bash
# Kiểm bản Release không chứa auth giả của bản Debug.
# Dùng: check-no-fake-auth.sh <Debug .app> <Release .app>
#
# Không nối `strings` sang `grep -q` bằng pipeline: với pipefail, grep thoát sớm làm strings nhận SIGPIPE,
# pipeline trả mã khác 0 và `if` hiểu là "không tìm thấy" đúng lúc chuỗi có mặt. Ở đây grep đọc thẳng từng
# file Mach-O, phân biệt mã 0 (thấy), 1 (không thấy) và >1 (lỗi đọc).
set -euo pipefail
# BSD grep ở locale UTF-8 bỏ sót chuỗi nằm sau byte không hợp lệ của binary, kể cả với -a.
export LC_ALL=C

# Khai báo trong FakeAuthRepository.swift (#if DEBUG) và dùng khi cấp token giả.
# Dài hơn 15 byte để Swift không lưu dạng small string nội tuyến mà nằm trong __cstring của binary.
MARKER="EUALC123-DEBUG-FAKE-AUTH-MARKER"
FORBIDDEN=("$MARKER" "FakeAuthRepository" "an@example.com" "mat-khau-dung")

fail() {
  echo "check-no-fake-auth: $*" >&2
  exit 1
}

# File tạm của collect_macho. Xóa cả khi fail giữa chừng.
LIST=""
trap '[[ -z "$LIST" ]] || rm -f "$LIST"' EXIT

[[ $# -eq 2 ]] || fail "cần 2 đối số: <Debug .app> <Release .app>"

# Gán vào MACHO mọi file Mach-O (thin hoặc fat) trong .app. Không đọc được file nào thì fail.
collect_macho() {
  local app="$1" file magic
  MACHO=()
  [[ -d "$app" ]] || fail "không thấy $app"
  LIST="$(mktemp)"
  find "$app" -type f -print0 >"$LIST" || fail "không liệt kê được $app"
  while IFS= read -r -d '' file; do
    magic="$(od -An -tx1 -N4 -- "$file" 2>/dev/null)" || fail "không đọc được $file"
    magic="${magic//[[:space:]]/}"
    case "$magic" in
      feedface | feedfacf | cefaedfe | cffaedfe | cafebabe | bebafeca | cafebabf | bfbafeca) MACHO+=("$file") ;;
    esac
  done <"$LIST"
  rm -f "$LIST"
  LIST=""
  ((${#MACHO[@]} > 0)) || fail "không có file Mach-O nào trong $app"
}

# 0: có chuỗi, 1: không có. Lỗi đọc thì fail.
contains() {
  local needle="$1" file="$2" status
  if grep -aqF -- "$needle" "$file"; then
    return 0
  else
    status=$?
  fi
  ((status == 1)) || fail "grep lỗi ($status) khi đọc $file"
  return 1
}

# Đối chứng: bản Debug phải có chuỗi đánh dấu, nếu không thì bước kiểm này không chứng minh được gì.
collect_macho "$1"
found=0
for file in "${MACHO[@]}"; do
  if contains "$MARKER" "$file"; then
    found=1
  fi
done
((found == 1)) || fail "đối chứng thất bại: không thấy '$MARKER' trong bản Debug $1"

collect_macho "$2"
for file in "${MACHO[@]}"; do
  for needle in "${FORBIDDEN[@]}"; do
    if contains "$needle" "$file"; then
      fail "bản Release chứa '$needle' của auth giả: $file"
    fi
  done
done
echo "Bản Release không chứa auth giả (đối chứng: bản Debug có chuỗi đánh dấu; đã quét ${#MACHO[@]} file Mach-O)."
