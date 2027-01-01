"""Nguồn microcopy iOS. Chạy `python3 apps/ios/scripts/strings.py` để sinh Localizable.xcstrings và InfoPlist.xcstrings.
Thêm `--check` để chỉ kiểm tra file đã commit khớp nguồn (dùng trong CI).

Chuỗi trùng với web lấy từ apps/web/messages/{vi,en}.json để hai nền tảng dùng cùng microcopy đã duyệt.
Nội dung xem trước cách sửa lỗi (EUALC-29) lấy từ apps/web/src/content/personalityPreview.json.
Chuỗi riêng của iOS (theo đánh giá của english-teacher, EUALC-123) khai báo trong IOS_ONLY.
"""
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[3]
APP = ROOT / "apps/ios/EnglishUnlocked/App"
WEB = ROOT / "apps/web/messages"

FROM_WEB = [
    "coaching.serious",
    "coaching.seriousOn",
    "home.create",
    "home.nothingDue",
    "interests.chatSoon",
    "interests.choose",
    "interests.title",
    "interests.hint",
    "interests.custom",
    "interests.save",
    "interests.saved",
    "interests.loading",
    "interests.loadError",
    "interests.flex",
    "interests.empty",
    "interests.tech",
    "interests.music",
    "interests.football",
    "interests.travel",
    "interests.food",
    "review.typing",
    "review.check",
    "review.exact",
    "review.near",
    "review.incorrect",
    "review.suggestHard",
    "review.typed",
    "review.expected",
    "review.missing",
    "review.extra",
    "review.replace",
    "review.space",
    "review.compare",
    "review.title",
    "review.hint",
    "review.show",
    "review.skip",
    "review.skipped",
    "review.progress",
    "review.done",
    "review.doneNext",
    "review.nothingDue",
    "review.AGAIN",
    "review.HARD",
    "review.GOOD",
    "review.EASY",
    "review.AGAINHint",
    "review.HARDHint",
    "review.GOODHint",
    "review.EASYHint",
    "review.failed",
    "review.changed",
    "review.second",
    "review.seconds",
    "review.minute",
    "review.minutes",
    "review.day",
    "review.days",
    "review.settings",
    "review.retention",
    "review.retentionHint",
    "review.saveSettings",
    "review.settingsLoadError",
    "review.settingsSaveError",
    "vocab.title",
    "vocab.intro",
    "vocab.newDeck",
    "vocab.saveDeck",
    "vocab.name",
    "vocab.description",
    "vocab.empty",
    "vocab.emptyCards",
    "vocab.hint",
    "vocab.add",
    "vocab.save",
    "vocab.editDeck",
    "vocab.editCard",
    "vocab.edit",
    "vocab.delete",
    "vocab.deleteDeck",
    "vocab.deleteCard",
    "vocab.cancel",
    "vocab.backList",
    "vocab.front",
    "vocab.back",
    "vocab.more",
    "vocab.lemma",
    "vocab.kind",
    "vocab.ipa",
    "vocab.meaningVi",
    "vocab.definitionEn",
    "vocab.example",
    "vocab.collocations",
    "vocab.commonMistake",
    "vocab.memoryHook",
    "vocab.invalid",
    "vocab.failed",
    "vocab.duplicate",
    "vocab.loadError",
    "vocab.retry",
    "vocab.loading",
    "vocab.saving",
    "vocab.WORD",
    "vocab.PHRASE",
    "vocab.COLLOCATION",
    "vocab.PHRASAL_VERB",
    "vocab.IDIOM",
    "vocab.PATTERN",
    "vocab.PHONEME",
    "vocab.CONNECTED_SPEECH",
    "vocab.types",
    "vocab.chooseType",
    "vocab.needsExample",
    "vocab.noAudio",
    "vocab.MEANING",
    "vocab.CLOZE",
    "vocab.LISTENING",
    "vocab.SPEAKING",
    "learner.personality",
    "learner.roast",
    "learner.preview",
    "learner.sampleLabel",
    "learner.correctionLabel",
    "learner.roastHint",
    "learner.FRIENDLY_MENTOR",
    "learner.SARCASTIC_FRIEND",
    "learner.SENIOR_DEVELOPER",
    "learner.STRICT_TEACHER",
    "learner.HR_RECRUITER",
    "learner.TECHNICAL_LEAD",
    "learner.CHILL_BUDDY",
    "learner.IELTS_EXAMINER",
    "learner.level0",
    "learner.level1",
    "learner.level2",
    "learner.level3",
    "learner.title",
    "learner.goals",
    "learner.conversation",
    "learner.interview",
    "learner.minutes",
    "learner.hint",
    "learner.profession",
    "learner.stack",
    "learner.example",
    "learner.accent",
    "learner.us",
    "learner.uk",
    "learner.languages",
    "learner.save",
    "learner.saved",
    "learner.saving",
    "learner.invalid",
    "learner.loadError",
    "learner.saveError",
    "learner.retry",
    "learner.loading",

    "nav.home", "nav.learn", "nav.ai", "nav.progress", "nav.profile",
    "comingSoon.title", "comingSoon.home", "comingSoon.learn", "comingSoon.ai", "comingSoon.progress",
    "comingSoon.profile", "comingSoon.micCheck",
    "login.title", "login.email", "login.password", "login.submit", "login.invalidCredentials",
    "errors.sessionExpired", "errors.network", "errors.generic",
    "micCheck.title", "micCheck.allow", "micCheck.deniedTitle", "micCheck.retry", "micCheck.busyTitle",
    "micCheck.busyBody", "micCheck.instruction", "micCheck.blankHint", "micCheck.anyLanguage", "micCheck.start",
    "micCheck.stop", "micCheck.stopped", "micCheck.play", "micCheck.again", "micCheck.delete", "micCheck.deleted",
    "micCheck.recordingStarted", "micCheck.otherParts",
]

# Chuỗi web có placeholder {x} hoặc nhắc "trang"/"trình duyệt" được viết lại cho iOS.
IOS_ONLY = {
    "micCheck.intro": (
        "Ứng dụng cần dùng micro để bạn luyện nói. Bản ghi thử chỉ ở trên máy bạn, không gửi đi đâu và sẽ tự xóa khi bạn rời màn hình này.",
        "The app needs your microphone so you can practice speaking. The test recording stays on your device, is never sent anywhere and is deleted when you leave this screen.",
    ),
    # Trung tính thiết bị (iPhone và iPad), english-teacher duyệt ở /verify EUALC-123 lần 5.
    "micCheck.requesting": ("Chạm Cho phép trong hộp thoại của máy.", "Tap Allow in your device's pop-up."),
    "micCheck.deniedBody": (
        "Để bật lại: mở Cài đặt, chọn English Unlocked, rồi bật Micro. Quay lại đây và chạm Thử lại.",
        "To turn it back on: open Settings, tap English Unlocked, then turn on Microphone. Come back and tap Try again.",
    ),
    "micCheck.openSettings": ("Mở Cài đặt", "Open Settings"),
    "micCheck.recording": ("Đang ghi… %1$@ / %2$@", "Recording… %1$@ / %2$@"),
    "micCheck.autoStopped": (
        "Đã ghi đủ %lld giây. Bạn nghe lại giọng mình nhé.",
        "That's %lld seconds. Listen to your voice.",
    ),
    "micCheck.interrupted": (
        "Bản ghi đã dừng vì máy cần dùng âm thanh, ví dụ khi có cuộc gọi hoặc báo thức. Phần vừa ghi chưa được lưu. Bạn chạm Ghi lại khi sẵn sàng nhé.",
        "Recording stopped because your device needed the audio, for example for a call or an alarm. Nothing was saved. Tap Record again when you're ready.",
    ),
    "micCheck.inputLost": (
        "Bản ghi đã dừng vì micro hoặc tai nghe vừa bị ngắt. Phần vừa ghi chưa được lưu. Kiểm tra tai nghe hoặc dùng micro của máy, rồi chạm Ghi lại nhé.",
        "Recording stopped because your microphone or headphones disconnected. Nothing was saved. Check your headphones or use your device's microphone, then tap Record again.",
    ),
    # Nghe lại bị ngắt hoặc rút tai nghe: bản ghi vẫn còn (english-teacher duyệt, /verify EUALC-123 lần 3).
    "micCheck.playbackStopped": (
        "Đã dừng phát. Bản ghi vẫn còn, bạn chạm Nghe lại để nghe từ đầu nhé.",
        "Playback stopped. Your recording is still here. Tap Play back to listen from the start.",
    ),
    # Nhãn VoiceOver cho blankHint: không đọc dấu "…".
    "micCheck.blankHintSpoken": ("Đọc tên của bạn ở cuối câu.", "Say your name at the end of the sentence."),
    "micCheck.localOnly": (
        "Bản ghi chỉ ở trên máy và sẽ tự xóa khi bạn rời màn hình này.",
        "Your recording stays on this device and is deleted when you leave this screen.",
    ),
    "errors.offline": (
        "Bạn đang offline. Kiểm tra Wi‑Fi hoặc dữ liệu di động rồi thử lại nhé.",
        "You're offline. Check Wi‑Fi or cellular data, then try again.",
    ),
    "login.showPassword": ("Hiện mật khẩu", "Show password"),
    "login.hidePassword": ("Ẩn mật khẩu", "Hide password"),
    "profile.signOut": ("Đăng xuất", "Log out"),
    # Keychain chưa đọc được (/verify EUALC-123 lần 4, english-teacher duyệt). Trung tính thiết bị (iPhone và iPad),
    # không hứa "vẫn đang đăng nhập": màn này cũng hiện khi cài lại app mà chưa xóa được token của lần cài trước.
    "auth.storageUnavailableTitle": ("Mở khóa máy để tiếp tục", "Unlock your device to continue"),
    "auth.storageUnavailableBody": (
        "Ứng dụng chưa đọc được thông tin đăng nhập. Hãy mở khóa máy, ứng dụng sẽ tự thử lại. "
        "Bạn cũng có thể chạm Thử lại.",
        "The app can't read your login info yet. Unlock your device and the app will try again. "
        "You can also tap Try again.",
    ),
    "auth.retry": ("Thử lại", "Try again"),
    # Chỉ hiện khi người học tự chạm Thử lại mà vẫn lỗi.
    "auth.retryFailed": (
        "Vẫn chưa được. Hãy kiểm tra máy đã mở khóa, rồi thử lại sau giây lát nhé.",
        "Still not working. Make sure your device is unlocked, then try again in a moment.",
    ),
    "profile.signOutFailed": (
        "Chưa đăng xuất được. Bạn vẫn đang đăng nhập. Chạm Đăng xuất để thử lại nhé.",
        "We couldn't log you out. You're still logged in. Tap Log out to try again.",
    ),
    "debug.banner": ("Bản Debug · tài khoản thử", "Debug build · test account"),
}

INFO_PLIST = {
    "NSMicrophoneUsageDescription": (
        "English Unlocked dùng micro để bạn ghi và nghe lại giọng mình khi luyện nói.",
        "English Unlocked uses the microphone so you can record and play back your voice while practicing speaking.",
    ),
}


def lookup(messages, key):
    node = messages
    for part in key.split("."):
        node = node[part]
    return node


def unit(value):
    return {"stringUnit": {"state": "translated", "value": value}}


def catalog(entries):
    return {
        "sourceLanguage": "vi",
        "strings": {
            key: {"extractionState": "manual", "localizations": {"vi": unit(vi), "en": unit(en)}}
            for key, (vi, en) in sorted(entries.items())
        },
        "version": "1.0",
    }


def build():
    vi = json.loads((WEB / "vi.json").read_text())
    en = json.loads((WEB / "en.json").read_text())
    entries = {key: (lookup(vi, key), lookup(en, key)) for key in FROM_WEB}
    preview = json.loads((WEB.parent / "src/content/personalityPreview.json").read_text())
    for key in ("sample", "correction"):
        entries[f"preview.{key}"] = (preview[key], preview[key])
    assert preview["vi"].keys() == preview["en"].keys()
    for key, value in preview["vi"].items():
        entries[f"preview.{key}"] = (value, preview["en"][key])
    overlap = set(entries) & set(IOS_ONLY)
    assert not overlap, overlap
    entries.update(IOS_ONLY)
    return {"Localizable.xcstrings": catalog(entries), "InfoPlist.xcstrings": catalog(INFO_PLIST)}


def render(content):
    return json.dumps(content, ensure_ascii=False, indent=2, sort_keys=True) + "\n"


if __name__ == "__main__":
    check = "--check" in sys.argv[1:]
    stale = []
    for name, content in build().items():
        path = APP / name
        if check:
            if not path.is_file() or path.read_text() != render(content):
                stale.append(name)
        else:
            path.write_text(render(content))
            print(f"Đã sinh {path}")
    if stale:
        sys.exit(f"{', '.join(stale)} lệch nguồn. Chạy python3 apps/ios/scripts/strings.py")
