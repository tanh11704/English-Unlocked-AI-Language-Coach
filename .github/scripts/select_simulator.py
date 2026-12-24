"""In UDID của simulator iPhone để chạy test. Đọc JSON của `xcrun simctl list -j devices runtimes available` từ stdin.

Chọn runtime iOS mới nhất nhưng không mới hơn SDK của Xcode đang dùng: runtime mới hơn SDK thường là bản beta cài
thêm. Phiên bản lấy từ danh sách runtimes, so dạng số. Không có simulator iPhone nào thì báo rõ và thoát mã 1.
Dùng: xcrun simctl list -j devices runtimes available | python3 .github/scripts/select_simulator.py <SDK version>
"""
import json
import sys


def as_tuple(text):
    return tuple(int(part) for part in text.split("."))


def select(data, sdk):
    versions = {
        r["identifier"]: as_tuple(r["version"])
        for r in data.get("runtimes", [])
        if r.get("platform") == "iOS" and r.get("isAvailable", True)
    }
    usable = sorted((v, rt) for rt, v in versions.items() if v <= sdk)
    for _, runtime in reversed(usable):
        for device in data.get("devices", {}).get(runtime, []):
            if device.get("name", "").startswith("iPhone") and device.get("isAvailable", True):
                return device["udid"]
    return None


def main():
    sdk_text = sys.argv[1]
    udid = select(json.load(sys.stdin), as_tuple(sdk_text))
    if udid is None:
        print(
            f"Không có simulator iPhone nào chạy iOS <= {sdk_text} (SDK của Xcode đang dùng). "
            "Xem `xcrun simctl list devices available` hoặc đặt SIMULATOR_ID.",
            file=sys.stderr)
        sys.exit(1)
    print(udid)


if __name__ == "__main__":
    main()
