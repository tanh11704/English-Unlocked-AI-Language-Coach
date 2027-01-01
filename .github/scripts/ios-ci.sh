#!/usr/bin/env bash
# Build và test app iOS trên simulator, rồi kiểm bản Release không chứa auth giả của bản Debug.
# Chạy từ root: .github/scripts/ios-ci.sh
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$ROOT/apps/ios/EnglishUnlocked"

# project.xcproj dùng định dạng của Xcode 27. Runner có thể cài nhiều bản Xcode (kể cả beta/RC) và mặc định
# không phải bản mới nhất, nên chọn bản ổn định mới nhất nếu chưa đặt DEVELOPER_DIR. Không cần sudo xcode-select.
MIN_XCODE_MAJOR=27
if [[ -z "${DEVELOPER_DIR:-}" ]]; then
  STABLE_XCODE="$(python3 "$ROOT/.github/scripts/select_xcode.py")"
  if [[ -n "$STABLE_XCODE" ]]; then
    export DEVELOPER_DIR="$STABLE_XCODE"
  fi
fi
if ! XCODE_VERSION="$(xcodebuild -version 2>&1)"; then
  echo "Không chạy được xcodebuild (${DEVELOPER_DIR:-xcode-select đang trỏ tới CommandLineTools?}): $XCODE_VERSION" >&2
  echo "Cài Xcode $MIN_XCODE_MAJOR bản ổn định, hoặc đặt DEVELOPER_DIR theo .github/scripts/select_xcode.py." >&2
  exit 1
fi
XCODE_MAJOR="$(awk 'NR == 1 { split($2, v, "."); print v[1] }' <<<"$XCODE_VERSION")"
echo "Xcode: $(head -n 1 <<<"$XCODE_VERSION") (${DEVELOPER_DIR:-xcode-select})"
if (( XCODE_MAJOR < MIN_XCODE_MAJOR )); then
  echo "Cần Xcode $MIN_XCODE_MAJOR (bản ổn định) trở lên để đọc project.xcproj, runner đang có Xcode $XCODE_MAJOR." >&2
  exit 1
fi
DERIVED="${DERIVED_DATA:-$PWD/build/DerivedData}"
# Chỉ build kiến trúc của máy đang chạy. Mặc định Xcode build cả x86_64 cho swift-openapi-generator và bản Release.
COMMON=(-project EnglishUnlocked.xcodeproj -scheme EnglishUnlocked -derivedDataPath "$DERIVED"
  -skipPackagePluginValidation ARCHS="$(uname -m)")

SDK_VERSION="$(xcrun --sdk iphonesimulator --show-sdk-version)"
SIMULATOR_ID="${SIMULATOR_ID:-$(xcrun simctl list -j devices runtimes available |
  python3 "$ROOT/.github/scripts/select_simulator.py" "$SDK_VERSION")}"
echo "Simulator: $SIMULATOR_ID"

# Ký ad-hoc (không cần tài khoản Apple) để test Keychain có entitlement trên simulator.
xcodebuild test "${COMMON[@]}" -destination "platform=iOS Simulator,id=$SIMULATOR_ID" \
  CODE_SIGN_IDENTITY=- DEVELOPMENT_TEAM=""

# Strip như bản archive phát hành: binary chưa strip còn bảng debug symbol (tên file nguồn, đường dẫn máy build)
# dù code auth giả đã bị #if DEBUG loại, nên kiểm trên chính thứ được phát hành.
xcodebuild build "${COMMON[@]}" -configuration Release -destination "generic/platform=iOS Simulator" \
  CODE_SIGNING_ALLOWED=NO DEPLOYMENT_POSTPROCESSING=YES STRIP_INSTALLED_PRODUCT=YES
# Bản Debug (vừa build ở bước test) là đối chứng: phải có chuỗi đánh dấu của auth giả.
PRODUCTS="$DERIVED/Build/Products"
"$ROOT/.github/scripts/check-no-fake-auth.sh" \
  "$PRODUCTS/Debug-iphonesimulator/EnglishUnlocked.app" \
  "$PRODUCTS/Release-iphonesimulator/EnglishUnlocked.app"
