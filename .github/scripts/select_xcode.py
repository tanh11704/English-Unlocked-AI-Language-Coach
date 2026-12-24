"""In DEVELOPER_DIR của bản Xcode ổn định mới nhất trong thư mục (mặc định /Applications).

Bỏ qua bản beta và Release Candidate theo tên thư mục, tên đích symlink và thư mục chứa đích đó (nếu khác thư mục
đang quét), không phân biệt hoa thường. Không dựa vào ProductBuildVersion: bản chính thức cũng có thể kết thúc bằng
chữ thường (Xcode 15.0 là 15A240d). Phiên bản đọc từ CFBundleShortVersionString trong Info.plist và so sánh dạng số
(27.10 > 27.9). Không có bản nào thì không in gì.
Dùng: python3 .github/scripts/select_xcode.py [thư-mục]
"""
import os
import plistlib
import re
import sys
from pathlib import Path

PRERELEASE = re.compile(r"beta|release[_ -]?candidate|(^|[_ .-])rc\d*([_ .-]|$)", re.IGNORECASE)


def version_of(app):
    try:
        with open(app / "Contents/Info.plist", "rb") as f:
            raw = plistlib.load(f).get("CFBundleShortVersionString", "")
        return tuple(int(part) for part in raw.split("."))
    except (OSError, ValueError, plistlib.InvalidFileException):
        return None


def select(apps_dir):
    candidates = {}
    root = Path(os.path.realpath(apps_dir))
    for app in sorted(Path(apps_dir).glob("Xcode*.app")):
        real = Path(os.path.realpath(app))
        names = [app.stem, real.stem] + ([real.parent.name] if real.parent != root else [])
        if any(PRERELEASE.search(name) for name in names):
            continue
        version = version_of(real)
        if version is not None and (real / "Contents/Developer").is_dir():
            candidates.setdefault(real, (version, app))
    if not candidates:
        return None
    _, app = max(candidates.values(), key=lambda item: (item[0], -len(str(item[1]))))
    return app / "Contents/Developer"


if __name__ == "__main__":
    chosen = select(sys.argv[1] if len(sys.argv) > 1 else "/Applications")
    if chosen:
        print(chosen)
