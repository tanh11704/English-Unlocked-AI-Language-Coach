# Backlog sản phẩm

Ngày 25/12/2026 · [Lộ trình phát hành](ROADMAP.md) · [Jira EUALC](https://tanh11704.atlassian.net/issues/?jql=project%20%3D%20EUALC%20AND%20issuetype%20%3D%20Story)

Danh sách gồm 92 Story, nhóm theo Epic. Mỗi mục giữ mã nghiệp vụ và nội dung Acceptance Criteria trên Jira. Task kỹ thuật được quản lý riêng trên Jira. Khi đồng bộ, đối chiếu theo khóa EUALC vì một mã nghiệp vụ có thể được triển khai qua nhiều giai đoạn.

| Epic | Số Story |
| --- | ---: |
| [EUALC-1](https://tanh11704.atlassian.net/browse/EUALC-1) · E0 · Foundation & Platform | 1 |
| [EUALC-2](https://tanh11704.atlassian.net/browse/EUALC-2) · E1 · Identity & Onboarding | 5 |
| [EUALC-3](https://tanh11704.atlassian.net/browse/EUALC-3) · E2 · Vocabulary & SRS | 9 |
| [EUALC-4](https://tanh11704.atlassian.net/browse/EUALC-4) · E3 · Vocabulary Practice Hub | 10 |
| [EUALC-5](https://tanh11704.atlassian.net/browse/EUALC-5) · E4 · Conversation, Personality & Flex Talk | 18 |
| [EUALC-6](https://tanh11704.atlassian.net/browse/EUALC-6) · E5 · Error Notebook | 4 |
| [EUALC-7](https://tanh11704.atlassian.net/browse/EUALC-7) · E6 · IT English & Interview | 4 |
| [EUALC-10](https://tanh11704.atlassian.net/browse/EUALC-10) · E7 · Shadowing Studio | 12 |
| [EUALC-11](https://tanh11704.atlassian.net/browse/EUALC-11) · E8 · Pronunciation & Connected Speech | 9 |
| [EUALC-8](https://tanh11704.atlassian.net/browse/EUALC-8) · E9 · Adaptive Learning, Analytics, Gamification, Admin | 8 |
| [EUALC-9](https://tanh11704.atlassian.net/browse/EUALC-9) · E10 · Speech & Media Platform | 2 |
| [EUALC-86](https://tanh11704.atlassian.net/browse/EUALC-86) · E11 · Long-term Expansion | 5 |
| [EUALC-128](https://tanh11704.atlassian.net/browse/EUALC-128) · E12 · Lộ trình người mới bắt đầu (A0–A1 trong MVP, A2 ở Beta) | 5 |
| [EUALC-129](https://tanh11704.atlassian.net/browse/EUALC-129) · E13 · Reading & Writing cơ bản | 0 |
| [EUALC-130](https://tanh11704.atlassian.net/browse/EUALC-130) · E14 · Domain packs đa ngành (IT là ngành đầu tiên) | 0 |

## E0 · Foundation & Platform

### [EUALC-127](https://tanh11704.atlassian.net/browse/EUALC-127) · US-WEB-00 — Web app responsive cho người học trên Next.js (MVP)

* Các màn MVP chạy trên web: đăng nhập, onboarding/placement, daily plan, SRS review, Practice Hub, Conversation/Flex Talk (text + push-to-talk), Error Notebook, session report
* Dùng chung API_SPEC với iOS; không có logic nghiệp vụ trùng backend
* Responsive: các màn trên dùng được trên điện thoại, máy tính bảng và máy tính; micro hoạt động trên trình duyệt di động
* Playwright E2E cho vòng học M1

## E1 · Identity & Onboarding

### [EUALC-24](https://tanh11704.atlassian.net/browse/EUALC-24) · US-USR-01 — Đăng ký/đăng nhập (email + Google/Apple OAuth, JWT, refresh token rotation)

* _Là learner, tôi muốn đăng nhập bằng email hoặc Google để bắt đầu học nhanh._
* AC1: Given email hợp lệ, When đăng ký, Then nhận email xác thực và JWT chỉ cấp sau xác thực.
* AC2: Google/Apple OAuth tạo tài khoản nếu chưa có, liên kết nếu trùng email đã xác thực.
* AC3: Refresh token xoay vòng, thu hồi được khi đăng xuất mọi thiết bị.

### [EUALC-26](https://tanh11704.atlassian.net/browse/EUALC-26) · US-USR-03 — Learner profile: mục tiêu, thời lượng/ngày, nghề & tech stack (USR-03/04/06)

* Thiết lập mục tiêu học tập
* Chọn thời lượng/ngày 20/30/60/90 hoặc tùy chỉnh
* Chọn lĩnh vực nghề nghiệp & tech stack; lưu source_language/target_language/locale

### [EUALC-27](https://tanh11704.atlassian.net/browse/EUALC-27) · US-USR-11 — Chủ đề quan tâm

* AC1: Chọn ≥ 3 tag hoặc nhập tự do; hiển thị lại trong gợi ý Flex Talk.

### [EUALC-29](https://tanh11704.atlassian.net/browse/EUALC-29) · US-USR-05 — Chọn personality & roast level (preview lỗi mẫu)

* AC1: Preview cùng một lỗi mẫu ("Yesterday I go to work.") với từng personality/roast level.
* AC2: Đổi personality có hiệu lực từ turn kế tiếp.

### [EUALC-30](https://tanh11704.atlassian.net/browse/EUALC-30) · US-USR-02 — Placement test adaptive (7 kỹ năng, ≤ 15 phút)

* AC1: Test adaptive kết thúc trong ≤ 15 phút.
* AC2: Kết quả có 7 điểm kỹ năng + recommendation + cảnh báo "không phải chứng nhận CEFR".
* AC3: Bỏ qua phần nói được; plan mặc định tăng tỉ trọng speaking.
* AC4: Thoát giữa chừng → mở lại tiếp tục đúng câu.

## E2 · Vocabulary & SRS

### [EUALC-31](https://tanh11704.atlassian.net/browse/EUALC-31) · US-VOC-01 — Deck & card CRUD (VocabularyItem → nhiều card type)

* AC1: Tạo card với front/back, IPA, nghĩa VI, definition EN, example, collocations, common mistake, memory hook (tùy chọn).
* AC2: Một VocabularyItem sinh nhiều card type (meaning, cloze, listening, speaking), mỗi card có state FSRS riêng.

### [EUALC-32](https://tanh11704.atlassian.net/browse/EUALC-32) · US-VOC-03 — Review với FSRS (engine Java + test vectors, chạy khi AI down)

* AC1: Rating Again/Hard/Good/Easy cập nhật D, S, R, due theo FSRS; hiển thị interval dự kiến trên mỗi nút.
* AC2: Desired retention mặc định 0.90, chỉnh được 0.80–0.97.
* AC3: Test vector FSRS pass 100%.
* AC4: Review chạy được khi AI provider tắt (integration test có toggle).

### [EUALC-33](https://tanh11704.atlassian.net/browse/EUALC-33) · US-VOC-05 — Nội dung card: TTS phát âm, IPA, song ngữ, collocations, phrasal verbs, cloze (VOC-05→09)

* TTS phát âm từ (qua ai-gateway, cache audio)
* IPA, nghĩa VI + definition EN, collocations, phrasal verbs/idioms
* Card type cloze deletion

### [EUALC-34](https://tanh11704.atlassian.net/browse/EUALC-34) · US-VOC-10 — Typing answer (Levenshtein ≤ 1, hiển thị diff)

* AC1: Chấp nhận sai chính tả nhẹ (Levenshtein ≤ 1 với từ ≥ 5 ký tự) → gợi ý rating Hard.
* AC2: Hiển thị diff giữa đáp án và câu trả lời.

### [EUALC-44](https://tanh11704.atlassian.net/browse/EUALC-44) · US-VOC-04 — Card đề xuất từ hội thoại (≤ 5 card, không trùng)

* AC1: Sau session, hiện tối đa 5 card đề xuất; người dùng chấp nhận/sửa/bỏ.
* AC2: Không tạo trùng (cùng lemma + sense + card type).

### [EUALC-84](https://tanh11704.atlassian.net/browse/EUALC-84) · US-VOC-15 — Offline review + sync (Dart FSRS, reviews:batch)

* AC1: Review 100 card offline, khi online sync không mất/trùng log.

### [EUALC-106](https://tanh11704.atlassian.net/browse/EUALC-106) · US-VOC-11 — Import/Export Anki (.apkg), CSV (VOC-11)

* Import .apkg/CSV → deck/card, không trùng (lemma + sense + card type)
* Export deck ra .apkg/CSV
* File import xử lý như dữ liệu không tin cậy

### [EUALC-112](https://tanh11704.atlassian.net/browse/EUALC-112) · US-APP-01 — Share Extension / Quick Capture → card

* Chia sẻ từ/câu từ app khác → đề xuất card
* Nội dung chia sẻ là dữ liệu không tin cậy

### [EUALC-113](https://tanh11704.atlassian.net/browse/EUALC-113) · US-APP-02 — Browser Extension (capture từ trang web)

* Bôi đen từ trên web → lưu card kèm ngữ cảnh câu
* Không gửi nội dung trang ngoài phần người dùng chọn

## E3 · Vocabulary Practice Hub

### [EUALC-51](https://tanh11704.atlassian.net/browse/EUALC-51) · US-VPR-01 — Practice Hub: chọn nguồn, size, mode AUTO (interleaving, VPR-14)

* _Là learner, tôi muốn luyện từ vựng ngoài giờ review theo nhiều cách để dùng được từ chứ không chỉ nhớ._
* AC1: Chọn nguồn: Deck / Chủ đề / Sắp quên / Điểm yếu / Chưa vận dụng.
* AC2: Chọn size 10/20/30 và mode AUTO hoặc tự chọn.
* AC3: Không quá 2 câu cùng mode liên tiếp trong AUTO.

### [EUALC-52](https://tanh11704.atlassian.net/browse/EUALC-52) · US-VPR-02 — Mode deterministic: Meaning Recall, Cloze, Collocation Match, Listen & Type (VPR-02→05)

* Meaning Recall EN→VI / VI→EN (typing)
* Cloze in context, Collocation Match, Listen & Type
* Chấm deterministic, không cần LLM

### [EUALC-53](https://tanh11704.atlassian.net/browse/EUALC-53) · US-VPR-15 — Practice là evidence cho Mastery Ladder (không thay FSRS review)

* AC1: Practice đúng không thay đổi `due` của card trừ cấu hình `practiceCountsAsReview` cho mode tương đương khi card đang due.
* AC2: Mastery chỉ lên Applied khi có ≥ 2 evidence productive ở 2 ngày khác nhau.

### [EUALC-54](https://tanh11704.atlassian.net/browse/EUALC-54) · US-VPR-07 — Sentence Builder (AI chấm PRACTICE_GRADE)

* AC1: Given từ "troubleshoot", When người học viết câu, Then AI chấm: dùng đúng nghĩa (Y/N), ngữ pháp, tự nhiên (1–3), kèm bản nâng cấp.
* AC2: Câu đúng nghĩa + đúng ngữ pháp → evidence `APPLIED_WRITTEN`.

### [EUALC-55](https://tanh11704.atlassian.net/browse/EUALC-55) · US-VPR-11 — Use-it Challenge (mini-chat 4–6 turn, checklist từ mục tiêu)

* AC1: AI mở mini-chat 4–6 turn trong chủ đề liên quan; hiển thị checklist 3–5 từ mục tiêu.
* AC2: Từ được tick khi dùng đúng; AI không nhắc thẳng từ, chỉ tạo tình huống.
* AC3: Kết thúc hiện số từ dùng đúng / tổng, lỗi đi kèm.

### [EUALC-56](https://tanh11704.atlassian.net/browse/EUALC-56) · US-VPR-13 — Topic Vocab Pack từ chủ đề người dùng

* AC1: Nhập chủ đề "Kubernetes autoscaling" → nhận 10–20 item phù hợp CEFR ±1 trong < 6 s.
* AC2: Chọn item → thêm vào deck mới hoặc deck có sẵn.
* AC3: Chủ đề vi phạm chính sách → từ chối lịch sự.

### [EUALC-107](https://tanh11704.atlassian.net/browse/EUALC-107) · US-VPR-08 — Mode Word Family & Stress (VPR-08)

* Bài tập từ cùng họ + vị trí trọng âm (PHOtograph → phoTOGraphy)
* Dùng word family graph trong content

### [EUALC-108](https://tanh11704.atlassian.net/browse/EUALC-108) · US-VPR-09 — Mode Synonym/Register Swap casual ↔ formal (VPR-09)

* AI chấm qua PRACTICE_GRADE, output validate JSON Schema
* Kết quả đúng ghi evidence cho mastery

### [EUALC-109](https://tanh11704.atlassian.net/browse/EUALC-109) · US-VPR-10 — Mode Speed Round 60s (VPR-10)

* 60 giây phản xạ, chấm deterministic
* Không thay đổi due của card (VPR-15)

### [EUALC-110](https://tanh11704.atlassian.net/browse/EUALC-110) · US-VPR-12 — Mode Story Weaver (VPR-12)

* AI kể chuyện ngắn chứa từ mục tiêu, người học kể lại
* Từ dùng đúng → evidence productive

## E4 · Conversation, Personality & Flex Talk

### [EUALC-28](https://tanh11704.atlassian.net/browse/EUALC-28) · US-PER-01 — Personality Engine: 8 personality, roast level 0–3, guardrails, tắt 1 chạm, tự hạ roast (PER-01→04)

* 8 personality, roast level 0–3
* Guardrail: không roast ngoại hình, giọng địa phương, trí thông minh
* Tắt roast 1 chạm; tự hạ roast khi phát hiện thất vọng
* Eval Safety ≥ 10 case

### [EUALC-36](https://tanh11704.atlassian.net/browse/EUALC-36) · US-CON-02 — Conversation core: free conversation, SSE turns, correction modes, ConversationCompleted event

* POST /conversations/{id}/turns stream SSE (delta, turn.meta, error, done)
* 4 correction mode: IMMEDIATE, IMPORTANT_ONLY, END_OF_SESSION, SILENT
* Turn idempotent; complete → outbox ConversationCompleted
* Lưu prompt_versions đã dùng

### [EUALC-37](https://tanh11704.atlassian.net/browse/EUALC-37) · US-CON-01 — Roleplay scenario (scenario library Everyday)

* AC1: Scenario hiển thị mục tiêu, vai AI, nhiệm vụ, từ trọng tâm.
* AC2: AI chấp nhận nhiều cách trả lời đúng.

### [EUALC-38](https://tanh11704.atlassian.net/browse/EUALC-38) · US-CON-03 — Hint ladder 3 cấp (dùng chung CON & FLX-09)

* AC1: 3 cấp hint; mỗi cấp chỉ mở khi người dùng yêu cầu.

### [EUALC-39](https://tanh11704.atlassian.net/browse/EUALC-39) · US-CON-04 — Dịch nhanh từ tiếng Việt trong hội thoại

* Người học gõ tiếng Việt → nhận gợi ý câu tiếng Anh tự nhiên trong ngữ cảnh

### [EUALC-45](https://tanh11704.atlassian.net/browse/EUALC-45) · US-FLX-01 — Nhập chủ đề tự do + moderation/safety + chống injection (FLX-01, FLX-16)

* _Là learner, tôi muốn luyện nói về bất kỳ chủ đề nào tôi quan tâm (vd "trận chung kết C1 tối qua", "migration Spring Boot 2 → 3") để luyện thứ tôi thực sự muốn nói._
* AC1: Nhập 1 dòng đến 5.000 ký tự; hiển thị phân tích: tiêu đề, tóm tắt, CEFR ước lượng, 3–5 góc nói.
* AC2: Chủ đề nhạy cảm (chính trị, tôn giáo) → vẫn cho nói, AI giữ trung lập, không bày tỏ quan điểm riêng.
* AC3: Chủ đề vi phạm (bạo lực có chủ đích, nội dung tình dục…) → `TOPIC_REJECTED`.
* AC4: Văn bản dán vào chứa câu lệnh kiểu "ignore previous instructions" không làm thay đổi hành vi AI (test injection).

### [EUALC-46](https://tanh11704.atlassian.net/browse/EUALC-46) · US-FLX-03 — Topic Analyzer: tóm tắt, keywords, CEFR, góc nói (cache theo hash)

* Output theo schema TopicContext: tiêu đề, tóm tắt, keywords, CEFR ước lượng
* 3–5 angle, mỗi angle có openingQuestion + suggestedFormat
* Cache theo sha256(normalized input) per user; event FlexTalkTopicAnalyzed
* Dùng chung cho FLX, VPR-13, SHD-08; prompt có ≥ 10 eval case

### [EUALC-47](https://tanh11704.atlassian.net/browse/EUALC-47) · US-FLX-04 — Prep Pack: 8–15 từ/cụm, 3–5 pattern, outline

* AC1: 8–15 từ/cụm + 3–5 pattern + outline; có thể bỏ chọn/thêm.
* AC2: ≤ 40% item lấy từ từ người học đã có nhưng chưa Applied.
* AC3: Nút "Skip prep" vào thẳng hội thoại.

### [EUALC-48](https://tanh11704.atlassian.net/browse/EUALC-48) · US-FLX-05 — Chọn format & tham số session (8 format, FLX-05/06)

* AC1: 8 format; mỗi format có mô tả 1 dòng và ví dụ câu mở đầu của AI.
* AC2: Debate: AI chọn phía ngược với người học, phản biện lịch sự, tối đa 3 vòng/luận điểm.

### [EUALC-49](https://tanh11704.atlassian.net/browse/EUALC-49) · US-FLX-10 — Theo dõi từ mục tiêu realtime

* AC1: Thanh tiến độ "Target words: 4/10" cập nhật realtime.
* AC2: Dùng sai nghĩa → không tick, ghi vào report.

### [EUALC-50](https://tanh11704.atlassian.net/browse/EUALC-50) · US-FLX-11 — Session report + lưu SRS/Error Notebook một chạm (FLX-11, FLX-12)

* AC1: Report có: speaking time/words, target usage, top lỗi, 3–5 câu upgrade, điểm rubric.
* AC2: "Talk again" cùng chủ đề hiển thị so sánh với lần trước.
* AC3: Một chạm lưu tất cả upgrade vào SRS.

### [EUALC-66](https://tanh11704.atlassian.net/browse/EUALC-66) · US-FLX-07v — Flex Talk voice push-to-talk (P95 < 3.5 s, WPM, pause ratio)

* AC1: Giữ nút để nói; phản hồi voice P95 < 3.5 s.
* AC2: Report thêm WPM, pause ratio, pronunciation highlights.

### [EUALC-82](https://tanh11704.atlassian.net/browse/EUALC-82) · US-FLX-15 — Session Flex Talk → Shadowing script

* AC1: Chọn câu đã nâng cấp → tạo script shadowing bằng TTS → mở Shadowing Studio.

### [EUALC-93](https://tanh11704.atlassian.net/browse/EUALC-93) · US-MEM-01 — Advanced Memory: episodic summary, semantic memory (pgvector), Context Builder, "AI nhớ gì về tôi"

* Memory Agent tóm tắt session → memory_item(EPISODIC) + embedding (pgvector)
* Context Builder ≤ 3.000 token, thứ tự ưu tiên theo §4; item không có evidence_refs không được đưa vào
* Người dùng xem/xóa memory trong Profile
* Prompt memory_summarizer có ≥ 10 eval case

### [EUALC-96](https://tanh11704.atlassian.net/browse/EUALC-96) · US-FLX-02 — Nguồn chủ đề: URL, file (PDF/DOCX/TXT), ảnh (FLX-02)

* SSRF guard: chỉ http/https, chặn IP private/link-local/metadata, redirect ≤ 3, ≤ 2 MB, timeout 10s
* Nội dung trích xuất bọc <user_content>, test injection
* Secret redaction trước khi gửi LLM

### [EUALC-97](https://tanh11704.atlassian.net/browse/EUALC-97) · US-FLX-13 — Topic Library: lưu, ghim, lặp lại chủ đề; Talk again so sánh tiến bộ (FLX-13)

* Lưu/ghim topic, mở lại nhanh
* So sánh với lần trước cùng topic: Δ fluency, Δ target usage, Δ WPM

### [EUALC-98](https://tanh11704.atlassian.net/browse/EUALC-98) · US-FLX-14 — Gợi ý chủ đề từ sở thích + lịch sử (FLX-14)

* Gợi ý từ learner_interest, lịch sử topic, mục tiêu (vd interview)
* Không cần web search

### [EUALC-99](https://tanh11704.atlassian.net/browse/EUALC-99) · US-FLX-17 — Timed Monologue 1–2 phút (kiểu IELTS Part 2) (FLX-17)

* Đồng hồ đếm 1–2 phút, có thời gian chuẩn bị
* Report: WPM, pause ratio, filler count, coherence

## E5 · Error Notebook

### [EUALC-40](https://tanh11704.atlassian.net/browse/EUALC-40) · US-ERR-01 — Tự trích lỗi từ hội thoại (validate schema, dedupe pattern_key, ASR gate)

* AC1: Lỗi chỉ được ghi sau validate schema; trùng pattern → tăng count, không tạo mới.
* AC2: Lỗi voice có ASR confidence < 0.75 → UNCERTAIN.

### [EUALC-41](https://tanh11704.atlassian.net/browse/EUALC-41) · US-ERR-06 — Bác bỏ lỗi (DISMISSED → feedback eval dataset)

* AC1: "Đây không phải lỗi" → status DISMISSED, đưa vào feedback eval dataset.

### [EUALC-42](https://tanh11704.atlassian.net/browse/EUALC-42) · US-ERR-05 — Sinh bài tập + flashcard từ lỗi

* ErrorConfirmed → GenerateErrorExercise, CreateErrorCard
* Card lỗi đi vào FSRS như card thường

### [EUALC-43](https://tanh11704.atlassian.net/browse/EUALC-43) · US-ERR-04 — Lỗi được cải thiện (lifecycle IMPROVED, achievement "Bug fixed")

* AC1: Điều kiện IMPROVED theo SRS §3.8; hiển thị achievement "Bug fixed".

## E6 · IT English & Interview

### [EUALC-57](https://tanh11704.atlassian.net/browse/EUALC-57) · US-ITE-01 — Daily standup simulation (AI Scrum Master)

* AC: AI đóng Scrum Master; feedback tách English vs content; key patterns được đề xuất card.

### [EUALC-58](https://tanh11704.atlassian.net/browse/EUALC-58) · US-INT-02 — Mock interview: ngân hàng câu hỏi, follow-up, scorecard 6 tiêu chí, STAR (INT-01→04, 06)

* AC1: Follow-up dựa trên claim cụ thể trong câu trả lời.
* AC2: Scorecard 6 tiêu chí + action plan + disclaimer.

### [EUALC-59](https://tanh11704.atlassian.net/browse/EUALC-59) · US-INT-05 — Gợi ý câu trả lời tốt hơn (eval NO_FABRICATION)

* AC: Không chứa số liệu/kinh nghiệm không có trong input (eval rule `NO_FABRICATION`).

### [EUALC-67](https://tanh11704.atlassian.net/browse/EUALC-67) · US-INT-07 — Upload CV/JD (dữ liệu không tin cậy, xóa được)

* AC: CV xử lý như dữ liệu không tin cậy; người dùng xóa được CV bất kỳ lúc nào.

## E7 · Shadowing Studio

### [EUALC-69](https://tanh11704.atlassian.net/browse/EUALC-69) · US-SHD-06 — Chấm chunk basic (completeness + ASR match), retry weak chunks

* AC: chunk yếu được đánh dấu; "Retry weak chunks" chỉ phát các chunk đó.
* Phase 2 = bản basic; bản full (phoneme, rhythm, intonation) ở Phase 3 qua Python Speech Service.

### [EUALC-70](https://tanh11704.atlassian.net/browse/EUALC-70) · US-SHD-02 — Quy trình 8 bước Listen → Transfer

* AC1: Mỗi bước có thể bỏ qua trừ Shadow.
* AC2: Decode hiển thị IPA, stress, linking, weak forms cho từng chunk.

### [EUALC-71](https://tanh11704.atlassian.net/browse/EUALC-71) · US-SHD-03 — 6 chế độ shadowing (Delayed, Backchaining…)

* AC: 6 mode hoạt động; Delayed Shadow trễ chỉnh 0.5–2 s; Backchaining tự sinh các đoạn từ cuối lên đầu.

### [EUALC-72](https://tanh11704.atlassian.net/browse/EUALC-72) · US-SHD-07 — Shadowing nội dung riêng (text → TTS, Make it natural)

* _Là learner, tôi muốn dán đoạn giới thiệu bản thân/câu trả lời phỏng vấn của mình và luyện nói theo nó._
* AC1: Dán ≤ 1.500 ký tự → script + audio TTS trong < 15 s (có progress).
* AC2: Tùy chọn "Make it natural first": AI sửa văn bản trước khi tạo audio, hiển thị diff.

### [EUALC-73](https://tanh11704.atlassian.net/browse/EUALC-73) · US-SHD-08 — Script shadowing theo chủ đề (dùng Topic Analyzer)

* AC: Nhập chủ đề + độ dài (30s/60s/2') + CEFR → script dùng Topic Analyzer chung.

### [EUALC-74](https://tanh11704.atlassian.net/browse/EUALC-74) · US-SHD-01 — Thư viện shadowing ≥ 60 bài (lọc CEFR, chủ đề, accent)

* AC: lọc theo CEFR, chủ đề, accent, độ dài; ≥ 60 bài khởi tạo (20 everyday, 20 IT, 20 interview).

### [EUALC-81](https://tanh11704.atlassian.net/browse/EUALC-81) · US-SHD-12 — Shadowing card vào SRS (chunk yếu lặp ≥ 2 session)

* AC: chunk yếu lặp lại ≥ 2 session → tạo Shadowing Card vào SRS.
* Card SHADOWING được lên lịch bởi Skill Mastery Engine (PRONUNCIATION_SRS_SPEC §2).

### [EUALC-89](https://tanh11704.atlassian.net/browse/EUALC-89) · US-SHD-06F — Chấm chunk full: phoneme + prosody + timing (SHD-06 full)

* overall = 0.35 completeness + 0.25 phoneme + 0.2 prosody + 0.2 timing
* prosodyScore: pitch contour z-score + DTW, stress placement, pause khớp ranh giới chunk
* Chỉ so hình dạng rise/fall cuối thought group, không đòi khớp tuyệt đối pitch
* Speech service down → fallback về chấm basic

### [EUALC-90](https://tanh11704.atlassian.net/browse/EUALC-90) · US-SHD-10 — Pitch contour overlay (so sánh với audio mẫu)

* Hiển thị đường pitch của người học chồng lên audio mẫu theo từng chunk
* Chuẩn hóa theo người nói; nhấn mạnh hình dạng cuối thought group

### [EUALC-100](https://tanh11704.atlassian.net/browse/EUALC-100) · US-SHD-07A — Shadowing từ audio upload hợp lệ: transcript + căn chỉnh (SHD-07 audio)

* Upload audio → STT + forced alignment → script có word timings
* Flag shadowing.audio_upload; tuân bản quyền & retention §10

### [EUALC-101](https://tanh11704.atlassian.net/browse/EUALC-101) · US-SHD-13 — Self-recording timeline – so sánh bản ghi theo tuần (SHD-13)

* Lưu best attempt mỗi tuần/script theo retention người dùng chọn
* Phát A/B các tuần để so sánh

### [EUALC-102](https://tanh11704.atlassian.net/browse/EUALC-102) · US-SHD-14 — Shadowing từ câu trả lời phỏng vấn đã nâng cấp (SHD-14)

* Chọn câu trả lời đã nâng cấp → tạo script shadowing (TTS)
* Không thêm kinh nghiệm/số liệu không có trong input (NO_FABRICATION)

## E8 · Pronunciation & Connected Speech

### [EUALC-75](https://tanh11704.atlassian.net/browse/EUALC-75) · US-PHN-01 — IPA library 44 âm

* AC: 44 âm, mỗi âm có audio, hướng dẫn khẩu hình, ví dụ, lỗi phổ biến, minimal pair.

### [EUALC-76](https://tanh11704.atlassian.net/browse/EUALC-76) · US-PHN-03 — Phoneme assessment qua provider

* AC: kết quả word/phoneme màu + nhãn chữ; disclaimer mockup không áp dụng (dữ liệu thật).

### [EUALC-77](https://tanh11704.atlassian.net/browse/EUALC-77) · US-PHN-05 — Phát hiện bỏ âm cuối (recall ≥ 80%)

* AC: phát hiện bỏ âm cuối trong bộ test ≥ 80% recall trên dataset nội bộ trước khi bật.

### [EUALC-78](https://tanh11704.atlassian.net/browse/EUALC-78) · US-PHN-14 — Listening Decoder (rule-based connected speech)

* AC: chọn câu không nghe ra → hiển thị hiện tượng (reduction, linking, flap…) + giải thích VI + audio chậm.

### [EUALC-91](https://tanh11704.atlassian.net/browse/EUALC-91) · US-PHN-17 — Chấm phát âm nâng cao qua Speech Service: word/sentence stress, rhythm, intonation (PHN-17→20)

* Stress peaks (energy + duration), rhythm (nPVI), contour shape (DTW vs reference)
* Kết quả theo format chuẩn hóa PRONUNCIATION_ENGINE §4
* Ngưỡng bật tính năng đo trên SPEECH_EVALUATION_DATASET trước khi release

### [EUALC-92](https://tanh11704.atlassian.net/browse/EUALC-92) · US-PHN-21 — Pronunciation SRS + Skill Mastery Engine (PHN-21, PHN-22)

* Card types pronunciation; FSRS cho perception, SME cho kỹ năng sản xuất
* SME level 0–5, stability_score = EWMA(α=0.3) theo session; next_check_at theo công thức §3 (tham số cấu hình được, có test)
* PronunciationTrainingPlanner sinh chuỗi bài (vd /θ/) deterministic
* Review queue: SME ≤ 25% thời lượng; chế độ "không nói được" hoãn SME item, không tính bỏ lỡ
* Không thay đổi thuật toán/tham số FSRS ([AGENTS.md](https://tanh11704.atlassian.net/wiki/spaces/ENGLISH/pages/131083/AGENTS.md+Quy+t+c+cho+AI+Coding+Agent) §9)

### [EUALC-111](https://tanh11704.atlassian.net/browse/EUALC-111) · US-LIS-09 — Personalized Podcast (LIS-09)

* Sinh podcast ngắn theo chủ đề quan tâm + từ đang học (TTS)
* Chi phí TTS nằm trong budget guard

### [EUALC-115](https://tanh11704.atlassian.net/browse/EUALC-115) · US-PHN-16 — Connected Speech Auto Detection (PHN-16)

* Kết hợp từ điển biến thể + MFA lexicon biến thể + đặc trưng âm học
* Bật từng rule khi precision ≥ 0.85 trên dataset; rule chưa đạt chỉ dùng cho dạy học
* Không giao cho LLM tự quyết

### [EUALC-116](https://tanh11704.atlassian.net/browse/EUALC-116) · US-PHN-23 — Accent-aware evaluation + fairness report (PHN-23)

* Chấm theo lexicon union các accent chấp nhận; không trừ điểm biến thể hợp lệ
* Fairness: chênh điểm giữa nhóm ≤ 5, chênh false-error ≤ 3 điểm %; native không bị "Retry" > 2% câu
* Báo cáo fairness bắt buộc khi đổi provider/model/ngưỡng; không roast giọng/vùng miền

## E9 · Adaptive Learning, Analytics, Gamification, Admin

### [EUALC-35](https://tanh11704.atlassian.net/browse/EUALC-35) · US-ADM-02 — Budget guard: vượt 100% → degrade model, audit log

* AC: vượt 100% → degrade model tự động, ghi audit log.

### [EUALC-60](https://tanh11704.atlassian.net/browse/EUALC-60) · US-LRN-02 — Daily plan (LRN-01→04)

* AC: tổng thời lượng block = dailyMinutes ± 2'.
* Plan mặc định 30': SRS review 8' · Kiến thức mới 4' · Conversation/Flex Talk 9' · Interview/Shadowing 6' · Review & Feedback 3'.

### [EUALC-61](https://tanh11704.atlassian.net/browse/EUALC-61) · US-LRN-09 — Bỏ học vài ngày: load balancing review ≤ 2× capacity

* AC: review hiển thị ≤ 2× capacity; phần dư trải 3–5 ngày.

### [EUALC-79](https://tanh11704.atlassian.net/browse/EUALC-79) · US-ANL-01 — Analytics dashboard v1

* AC: 3 câu hỏi (Tôi đang ở đâu? Tiến bộ bao nhiêu? Học gì tiếp?) trả lời rõ trên 1 màn; không quy đổi sang IELTS/CEFR.

### [EUALC-85](https://tanh11704.atlassian.net/browse/EUALC-85) · US-GAM-01 — XP từ evidence, streak freeze 2/tháng

* AC: XP chỉ từ hoạt động có evidence; streak freeze 2/tháng.

### [EUALC-94](https://tanh11704.atlassian.net/browse/EUALC-94) · US-LRN-06 — Curriculum Agent + Weekly Assessment & Monthly Report (LRN-05→07)

* Curriculum Agent (CURRICULUM_PLAN, async) đề xuất lộ trình tuần dựa trên dữ liệu 2 tuần
* Tự bổ sung bài cho điểm yếu; Weekly Assessment; Monthly Report
* Lịch học vẫn chạy được khi AI down (fallback plan deterministic)

### [EUALC-104](https://tanh11704.atlassian.net/browse/EUALC-104) · US-GAM-02 — Gamification đầy đủ: Level, Achievements, Daily Quest, Weekly Challenge, Boss Battle, Personal Best

* XP thưởng cho nhớ & vận dụng, không thưởng mở app
* Level, Achievements, Daily Quest, Weekly Challenge, Boss Battle, Personal Best
* Chỉ consume events (ARCHITECTURE §4)

### [EUALC-105](https://tanh11704.atlassian.net/browse/EUALC-105) · US-GAM-03 — Virtual Pet (tùy chọn)

* Bật/tắt được, mặc định tắt
* Không có cơ chế pet đau khổ/bị phạt khi bỏ học

## E10 · Speech & Media Platform

### [EUALC-64](https://tanh11704.atlassian.net/browse/EUALC-64) · US-SPK-01 — Push-to-talk + STT + TTS (SPK-01→03)

* Push-to-talk upload audio → STT (word timestamps + confidence)
* TTS theo accent profile
* Response SSE text + TTS audio URL

### [EUALC-95](https://tanh11704.atlassian.net/browse/EUALC-95) · US-SPK-08 — Realtime voice (SPK-08, FLX-08) có quota

* WebRTC tới provider qua ephemeral token do backend cấp; transcript lưu turn
* Quota phút/ngày; flag realtime.enabled
* Đo cost/hour; vượt ngân sách → có thể dời sang Phase 4 (ROADMAP §5)

## E11 · Long-term Expansion

### [EUALC-117](https://tanh11704.atlassian.net/browse/EUALC-117) · US-RDW-01 — Reading & Writing đầy đủ + Grammar Knowledge Map (GRM/RDG/WRT)

* Bản sửa phân biệt: lỗi ngữ pháp / cải thiện văn phong / cách diễn đạt khác
* Bài tập grammar cá nhân hóa theo lỗi

### [EUALC-118](https://tanh11704.atlassian.net/browse/EUALC-118) · US-IELTS-01 — IELTS track (Speaking Part 1–3, Writing)

* Điểm nội bộ chỉ phục vụ luyện tập, không quy đổi band chính thức
* Speaking Part 2 tái dùng Timed Monologue

### [EUALC-119](https://tanh11704.atlassian.net/browse/EUALC-119) · US-BIZ-01 — Business English track

* Scenario & vocab pack business (meeting, negotiation, email)
* Tái dùng Flex Talk format + Practice Hub

### [EUALC-120](https://tanh11704.atlassian.net/browse/EUALC-120) · US-WEB-01 — Admin portal trên Next.js: prompt registry, model config, cost center

* Admin dùng chung `apps/web` và API_SPEC, route `/admin` có phân quyền
* Quản lý prompt registry (DRAFT/CANARY/ACTIVE/RETIRED), model config, cost center theo task/model

### [EUALC-121](https://tanh11704.atlassian.net/browse/EUALC-121) · US-I18N-01 — Multi-language: hỗ trợ cặp ngôn ngữ ngoài EN/VI

* Mọi entity học tập dùng source_language/target_language/locale (không hardcode)
* Prompt, content, UI i18n theo locale

## E12 · Lộ trình người mới bắt đầu (A0–A1 trong MVP, A2 ở Beta)

### [EUALC-131](https://tanh11704.atlassian.net/browse/EUALC-131) · US-BEG-01 — Lộ trình A0–A1: mô hình unit/lesson + trình học bài trên web

* Bài học là dữ liệu (unit → lesson → bước: nghe, xem giải thích, luyện, kiểm tra), lưu Postgres, nạp từ file JSON/YAML có validate schema; thêm bài không cần code mới
* Mỗi lesson có CEFR, mục tiêu, từ vựng (tự tạo card SRS khi hoàn thành), audio TTS cache sẵn
* Trình học bài trên web: tiến độ theo unit, học tiếp đúng chỗ đã dừng
* Placement (EUALC-30) và daily plan (EUALC-60) xếp người học vào đúng lesson
* Chấm bài luyện deterministic, không cần LLM

### [EUALC-132](https://tanh11704.atlassian.net/browse/EUALC-132) · US-BEG-02 — Nội dung đợt 1: 20 bài A0 (phát âm nền tảng, chào hỏi, giới thiệu bản thân, số, thời gian…)

* 20 bài A0 theo định dạng của US-BEG-01, qua validate schema
* Có phần phát âm nền tảng (các âm khó với người Việt, âm cuối) liên kết IPA library khi có
* Giải thích tiếng Việt; ví dụ và từ vựng gắn ngữ cảnh đời sống + IT
* AI có thể soạn nháp, người duyệt chốt từng bài (đúng LEARNING_METHODOLOGY)
* Người sáng lập học hết 20 bài và ghi khó khăn vào US-BEG-04

### [EUALC-133](https://tanh11704.atlassian.net/browse/EUALC-133) · US-BEG-03 — Nội dung đợt 2: 20 bài A1

* 20 bài A1 theo định dạng US-BEG-01, qua validate schema
* Ưu tiên chủ đề lấy từ khó khăn đã ghi trong US-BEG-04 khi học đợt 1
* Mỗi bài có ít nhất 1 bài luyện nói ngắn (dùng push-to-talk khi đã có voice)
* AI soạn nháp, người duyệt chốt

### [EUALC-134](https://tanh11704.atlassian.net/browse/EUALC-134) · US-BEG-04 — Phản hồi "bài này khó vì…" → backlog cải tiến nội dung

* Nút phản hồi ở cuối mỗi bước/lesson: chọn lý do (quá nhanh, không hiểu giải thích, phát âm khó, từ mới nhiều…) + ghi chú tự do
* Phản hồi lưu kèm lessonId, bước, CEFR; trang tổng hợp lesson nhiều phản hồi nhất
* Phản hồi là dữ liệu không tin cậy, không đưa thẳng vào prompt

### [EUALC-135](https://tanh11704.atlassian.net/browse/EUALC-135) · US-BEG-05 — Chế độ hỗ trợ A1–A2 cho Flex Talk/Conversation + nội dung A2

* Chế độ hỗ trợ: AI dùng câu ngắn theo CEFR người học, gợi ý sẵn 2–3 câu trả lời mẫu, cho phép xen tiếng Việt
* Hint ladder (EUALC-38) mặc định mở cấp 1 cho A1
* Nội dung A2 theo định dạng US-BEG-01
* Prompt có ≥ 10 eval case cho mức A1–A2
