# Lộ trình phát hành English Unlocked

Cập nhật ngày 25/12/2026 theo [EUALC-125](https://tanh11704.atlassian.net/browse/EUALC-125) và lịch sprint Jira EUALC. Xem [Backlog](BACKLOG.md) để tra tiêu chí nghiệm thu từng Story. Các ngày dưới đây là mục tiêu dự kiến theo giờ Việt Nam.

## v0.1 · MVP · 15/03/2027

Người mới bắt đầu có thể học một bài, dùng kiến thức trong hội thoại, nhận phản hồi và ôn lại lỗi. Theo [EUALC-128](https://tanh11704.atlassian.net/browse/EUALC-128), lộ trình A0–A2 mở đầu với khoảng 40 bài trong MVP, gồm 20 bài A0 và 20 bài A1. Nội dung A2 tiếp nối ở Beta.

- **Voice có ngay trong MVP.** Theo quyết định 29/11/2026, người mới có thể nhấn để nói trong Conversation và Flex Talk. Mốc M1 kiểm tra vòng học bằng văn bản. Trước khi phát hành, đội dự án kiểm tra thêm độ trễ và chi phí thoại.
- **Web và iOS.** Theo quyết định 24/12/2026 trong [EUALC-127](https://tanh11704.atlassian.net/browse/EUALC-127), web responsive là kênh chính trên máy tính, máy tính bảng và điện thoại. PWA không bắt buộc. iOS hỗ trợ ôn SRS và Flex Talk bằng giọng nói. App Android sẽ được dựng sau, chưa chốt sprint.

## v0.2 · Beta · 26/04/2027

- Bổ sung bài A2 và hỗ trợ người học A1–A2 khi hội thoại. Mốc M2 kiểm tra khả năng phát hiện và luyện lại cụm từ yếu qua Shadowing Studio.
- **Reading & Writing cơ bản** ([EUALC-129](https://tanh11704.atlassian.net/browse/EUALC-129)) gồm bài đọc theo CEFR, câu hỏi đọc hiểu, lưu từ vào SRS và phản hồi bài viết về ngữ pháp, văn phong, cách diễn đạt. Lỗi ngữ pháp đi vào Error Notebook. Bản đầy đủ thuộc [EUALC-117](https://tanh11704.atlassian.net/browse/EUALC-117).
- **Domain packs** ([EUALC-130](https://tanh11704.atlassian.net/browse/EUALC-130)) tổ chức tình huống, từ vựng, vai hội thoại và mẫu câu theo ngành và trình độ. IT là gói đầu tiên, gồm standup, code review, xử lý sự cố và Interview. IT English và Interview chuyển sang Beta theo quyết định 29/11/2026. Các ngành khác bổ sung sau.

E13 và E14 có mục tiêu Beta nhưng chưa có Story trực thuộc trên Jira ngày 25/12/2026. Lịch dưới đây giữ mục tiêu từng sprint đã ghi trên Jira.

## Các đợt tiếp theo

| Phiên bản | Mốc dự kiến | Trọng tâm |
| --- | --- | --- |
| v1.0 · Release | 07/06/2027 | M3 · Học thích ứng, chấm phát âm nâng cao và thoại thời gian thực có hạn mức |
| v1.1 · Engagement | 05/07/2027 | M4 · Ôn ngoại tuyến, động lực học và đo tỷ lệ quay lại ngày 30 |
| v2.0 · Expansion | Chưa chốt | Mở rộng theo [E11](https://tanh11704.atlassian.net/browse/EUALC-86) |

## Lịch sprint

| Sprint | Thời gian | Mục tiêu |
| --- | --- | --- |
| 1 – Đường ray AI-dev | 20/12/2026 – 04/01/2027 | Monorepo Kotlin + Next.js + Swift (làm song song cả web và iOS), CI gates, ADR và tài liệu đồng bộ, AGENTS.md/CLAUDE.md, module mẫu identity, client OpenAPI. Gate M0: CI xanh, đăng nhập được từ cả web và app iOS. |
| 2 – Platform, AI Gateway & SRS | 05/01/2027 – 18/01/2027 | Outbox, feature flag, AI Gateway, Prompt Registry, eval harness, budget guard, deck/card + FSRS (test vector). |
| 3 – Conversation & Flex Talk text | 19/01/2027 – 01/02/2027 | Conversation SSE, Personality, Topic Analyzer, Flex Talk trên web, trích lỗi và card đề xuất. |
| 4 – Vòng học đầu tiên & M1 | 02/02/2027 – 15/02/2027 | Prep Pack, report, Error Notebook, Practice Hub, daily plan, placement test, phần A0–A1 của lộ trình A0–A2. Gate M1: vòng học text chạy, bắt đầu dogfood. |
| 5 – Voice & iOS | 16/02/2027 – 01/03/2027 | Media upload, push-to-talk STT/TTS trên web và iOS, iOS shell: review SRS + Flex Talk voice. |
| 6 – MVP hardening | 02/03/2027 – 15/03/2027 | Dogfood, P95 voice < 3.5 s, chi phí STT/TTS/LLM trong budget, sửa lỗi, đồng bộ tài liệu. Đóng release gate v0.1 - MVP. |
| 7 – Nền Beta: shadowing pipeline & A2 | 16/03/2027 – 29/03/2027 | Benchmark provider phát âm, shadowing pipeline, IPA library, Listening Decoder, hỗ trợ A1–A2. Chừa chỗ cho story domain pack IT (E14). |
| 8 – Shadowing Studio & IT English | 30/03/2027 – 12/04/2027 | Quy trình shadowing 8 bước, chấm chunk basic, phoneme assessment, daily standup và mock interview. |
| 9 – Hoàn thiện Beta & M2 | 13/04/2027 – 26/04/2027 | 6 chế độ shadowing, thư viện 60 bài, phát hiện bỏ âm cuối, analytics v1, CV/JD. Gate M2: nói → chấm → shadowing chunk yếu → review. Đóng v0.2 - Beta. |
| 10 – Speech Service & Memory | 27/04/2027 – 10/05/2027 | Python Speech Service skeleton, nightly AI eval, Advanced Memory, Pronunciation SRS/SME, nguồn chủ đề và Topic Library. |
| 11 – Alignment & Adaptive learning | 11/05/2027 – 24/05/2027 | Forced alignment + acoustic features, Curriculum Agent, shadowing card vào SRS, gợi ý chủ đề, Timed Monologue. |
| 12 – Chấm nâng cao, realtime & M3 | 25/05/2027 – 07/06/2027 | Chấm chunk full, pitch overlay, stress/rhythm/intonation, realtime voice có quota. Gate M3. Đóng v1.0 - Release. |
| 13 – Offline, XP & Practice modes | 08/06/2027 – 21/06/2027 | Offline review + sync, XP/streak, import/export Anki, các mode luyện tập mới, Quick Capture. |
| 14 – Gamification & M4 | 22/06/2027 – 05/07/2027 | Gamification đầy đủ, Virtual Pet, Story Weaver, Personalized Podcast, Browser Extension. Gate M4: đo được Retention D30. Đóng v1.1 - Engagement. |
