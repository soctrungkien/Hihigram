# AGENTS.md — Hihigram onboarding nhanh

> Cập nhật lần đầu: 2026-12-28 (sau đợt audit 12 repo upstream). Đọc file này trước khi sửa code.
> **Lưu ý:** `AGENTS.md` đang bị `.gitignore:21` ignore nên chỉ tồn tại local; muốn commit phải bỏ dòng đó hoặc `git add -f`.

## 1. Tóm tắt 30 giây

- **Hihigram** là Telegram Android client (base Telegram 13.4.6), package `app.hihigram.messenger`.
- Được ghép từ nhiều fork: **exteraGram + exteraless**, **Nagram / NagramX / NagramXF**, **NekoGram**, **AyuGram**, một phần **Cherrygram / OctoGram / LiteGram / TeleVipNext**, cộng thêm tính năng riêng của Hihigram.
- **Ngôn ngữ/toolchain:** Java 21 + Kotlin 2.2.10 (Compose bật), `compileSdk = 36`, `targetSdk = 36`, `minSdk = 27`, `buildToolsVersion = 36.0.0`, `ndkVersion = 27.2.12479018`.
- **2 flavor runtime:**
  - `normal`: không có Python plugins (`ENABLE_PLUGINS=OFF`), dùng `src/normal` (PluginsController stub).
  - `plugin`: bản phát hành chính/CI dùng; có Chaquopy Python plugin engine + analyzer (`ENABLE_PLUGINS=ON`), `src/plugin`.
- **3 build type:** `debug`, `staging`, `release`. CI phát hành build `TMessagesProj:assemblePluginRelease`; canary/staging build `assemblePluginStaging`.
- **Cấu hình** nằm ở 3 hệ chính:
  - `NaConfig.kt` + `NekoConfig.java` → SharedPreferences `nkmrcfg`.
  - `ExteraConfig.java` → SharedPreferences `exteraconfig`.
  - `SharedConfig` / upstream Telegram → prefs riêng của Telegram.
- **Chưa port code nào** từ đợt audit 12 repo; working tree chỉ có dirty submodule `TMessagesProj/jni/*` và file untracked `config_dump.txt` → **không commit 2 thứ này**.
- Báo cáo audit đầy đủ (~119 mục, P0/P1/P2, ý tưởng mới) nằm ở máy local: `C:\Users\Admin\AppData\Local\Temp\opencode\ack-research\final_report_vi.md` (không nằm trong repo).

## 2. Build & kiểm tra nhanh

Chạy từ repo root. Yêu cầu: JDK 21, Android SDK platform 36 + build-tools 36.0.0, NDK 27.2.12479018; riêng flavor `plugin` cần Python 3.11.9 + Cython 3.0.11 (Chaquopy). Credentials đặt trong `local.properties` (`TELEGRAM_APP_ID`, `TELEGRAM_APP_HASH`, badge API key, keystore) — **không commit/in log**.

| Việc | Lệnh |
|---|---|
| Build bản phát hành (giống CI) | `./gradlew TMessagesProj:assemblePluginRelease` |
| Build staging/canary | `./gradlew :TMessagesProj:assemblePluginStaging --build-cache` |
| Compile nhanh khi dev | `.\gradlew.bat :TMessagesProj:assemblePluginDebug` (hoặc `assembleNormalDebug`) |
| Kiểm tra Python plugin SDK | `python -B Tools/build-plugin-sdk-zip.py --check` và `python -B Tools/test-plugin-sdk-account-context.py` |
| Rebuild SDK zip (khi sửa `sdk_pysrc`) | `python -B Tools/build-plugin-sdk-zip.py` (Python 3.11, nhớ bump `_sdk_version.__version__`) |
| Kiểm tra resource Hihigram (EN/VI + placeholder + aapt2) | `python TMessagesProj/src/test/resources/validate-hihigram-resources.py` (thêm `--aapt2 <path>` để compile thử) |
| Test standalone | Xem từng README trong `TMessagesProj/src/test/<subsystem>/` (autoread, settings, downloads, notifications, lifecycle, transfer, translation, emoji…) |

- APK đầu ra ở `TMessagesProj/build/outputs/apk/<flavor>/<buildType>/`.
- `TMessagesProj_AppTests` chứa scheme test (`tlscheme`, `androidTest`) nhưng **androidTest đang bị tắt cấu hình build** để build nhanh (commit `2052bceb1`).
- Ngoài `src/test/java` (JUnit dependency có sẵn), nhiều bộ test trong `TMessagesProj/src/test/**` là runner PowerShell/Python standalone, trích xuất nguyên văn source production rồi compile bằng JDK. Đọc README của từng thư mục trước khi chạy.
- Khi sửa plugin SDK: `sdk_pysrc` là source of truth; archive `TMessagesProj/src/plugin/assets/plugins_pysdk/sdk-<abi>.zip` + `v.txt` được build/download theo workflow; `elyx` được alias thành `elyxcore` lúc runtime.
- Analyzer assets (`plugin_analyzer/`, `libextera_analyzer.so`, `texts.json`, `build_id`, `release`) được tải lúc build, **không commit**.

## 3. Cấu trúc repo

| Đường dẫn | Nội dung |
|---|---|
| `TMessagesProj/` | Module app chính: Java/Kotlin/res/assets, CMake native trong `jni/` |
| `TMessagesProj/src/main/` | Toàn bộ code + resource chính (16k+ file) |
| `TMessagesProj/src/normal/` | Stub plugin engine cho flavor `normal` (`PluginsController`, hooks/UI stub, `XposedBridge`) |
| `TMessagesProj/src/plugin/` | Plugin engine thật + Chaquopy + analyzer/catalog/plugin UI/log (`com/exteragram/messenger/plugins/**`, `com/chaquo/**`, `app/exteraless/plugins/**`) |
| `TMessagesProj/src/full/` | Source kiểu exteraGram cũ (`ExteraConfig` bản full, PluginSettingsActivity/AnalyzerUpdateAlert). **Không thấy được nối vào Gradle** — file `ExteraConfig.java` đang dùng là bản trong `src/main`; kiểm tra lại trước khi sửa file ở đây |
| `TMessagesProj/src/debug/`, `src/canary/` | Override debug/canary (canary chủ yếu là resource icon/branding) |
| `TMessagesProj/src/test/` | Các bộ test standalone theo subsystem (có README/script riêng) |
| `TMessagesProj_Modules/` | `media` (media3 fork, included build), `webrtc`, `jlatexmath` |
| `TMessagesProj_AppTests/` | Test scheme TL (`tlscheme/237.json`, `src/androidTest/kotlin/...`); chưa nối build |
| `sdk_pysrc/` | Source of truth cho Python plugin SDK |
| `Tools/` | Script build/check: plugin SDK zip, account-context, compat, analyzer download, canary APK check… |
| `buildSrc/` | Gradle plugin/task tùy chỉnh: build app, localization/string tasks, lottie metadata, scheme tests |
| `.github/workflows/` | `canary.yml`, `staging.yml`, `release.yml` (build `plugin` flavor) |

Thư mục generated/ignore: `build/`, `.gradle/`, `.kotlin/`, `TMessagesProj/.cxx/`, `TMessagesProj/jniLibs/`, `chaq_inspect/`, `_apk-archive-*/`, `temp/analyzer/`, `plugin_analyzer/`.

## 4. Bản đồ package — tìm code ở đâu

| Package / đường dẫn | Nguồn & nội dung chính |
|---|---|
| `org/telegram/**` | Base Telegram (ChatActivity, MessagesController, dialogs, media, settings…). Hihigram thêm: `org/telegram/messenger/hihigram/*` (`HihigramNotificationRules`, `KeywordReminders`, `LocalStarsBalance`, `LoginRequestFile`), `org/telegram/ui/Hihigram*Activity` (KeywordReminders, NotificationRules, ProxyScraper), `org/telegram/ui/Components/Hihigram*` (AvatarShapeDrawable, SettingsIcon), `org/telegram/utils/pip/*` (hạ tầng PiP), `org/telegram/utils/proxy/WebProxyTransport.java`, `org/telegram/ui/Components/quickforward/*` |
| `tw/nekomimi/nekogram/**` | Neko core: `NekoConfig.java` (~100 key, prefs `nkmrcfg`), `config/ConfigItem`, `config/cell/**` (ConfigCell* dùng dựng UI settings), `settings/BaseNekoSettingsActivity`, `BaseNekoXSettingsActivity`, các `Neko*SettingsActivity` + `Hihigram*Activity`, `helpers/**` (`CloudSettingsHelper`, `ProfileDateHelper`, `PasscodeHelper`, `HihigramAutoRead`, `HihigramPinnedChannels`, `HihigramScamWarning`, `SettingsHelper`, `SettingsBackupHelper`…), `stickers/StickerPackManagerActivity`, `ui/icons/**` (icon pack, `.icons`), `syntaxhighlight`, `llm/**`, `filters/**`, `proxy/**` |
| `xyz/nextalone/nagram/**` | Nagram: `NaConfig.kt` (~370 key, lưu chung prefs `nkmrcfg` với NekoConfig), `helper/BookmarksHelper.kt`, `ui/syntaxhighlight/**`, `prism4j/**`, `transfer/**`, `nowplaying/**`, `network/**`, `ui/**` |
| `com/exteragram/messenger/**` | exteraGram port: `ExteraConfig.java` (prefs `exteraconfig`), `ai/**` (AiConfig/AiController/Roles/Services/Exa/WebSearch…), `camera/**`, `export/**` + `messageexport/**`, `feed/**`, `player/**`, `pillstack/**`, `icons/**`, `backup/**`, `translator/**`, `pdf/**`, `badges/**`, `security/**`, `plugins/**`, `updater/**`, `utils/**` |
| `com/radolyn/ayugram/**` | AyuGram: `controllers/`, `database/`, `messages/`, `preferences/`, `proprietary/`, `ui/`, `utils/` (ghost, spy, deleted/edited, regex filter, DB merger, forward, save prefs). **Chưa có `sync/**`** (AyuSync) |
| `app/exteraless/**` | exteraless: `math/**` (inline math/currency/time/units), `privacy/**` (BotPrivacyConfig), `plugins/**` (plugin support trong flavor plugin) |
| `com/exteragram/messenger/plugins/**` | Chia theo source set: `src/normal` (stub/disabled) vs `src/plugin` (thật: analyzer, catalog, dex, hooks, models, pip, ui, updates, xposed) |
| `sdk_pysrc/**` | Python SDK cho plugin (`base_plugin`, `plugin_settings`, `client_utils`, `ui`, `elyxcore`, …) |

Ghi chú vài chỗ dễ tìm sai:
- Plugin engine nằm ở `src/normal` + `src/plugin`, **không** nằm trong `src/main`.
- PiP nằm ở `org/telegram/utils/pip/`, không phải `org/telegram/messenger/pip/`.
- Syntax highlight có cả `tw/nekomimi/nekogram/syntaxhighlight` và `xyz/nextalone/nagram/ui/syntaxhighlight`; bản đang dùng là Prism4j trong package `xyz/nextalone/nagram/ui/syntaxhighlight`.
- `BookmarksHelper` là Kotlin ở `TMessagesProj/src/main/kotlin/xyz/nextalone/nagram/helper/BookmarksHelper.kt`; `MAX_PER_CHAT = 30`.
- `CloudSettingsHelper` dùng prefs riêng `nekocloud`, sync lên Telegram cloud dạng gzip+base64 chunks.

## 5. Plugin engine (flavor `plugin`)

- Flavor `normal`: `PluginsController` stub, không load Python plugin; UI plugin có thể ẩn khi `PluginsController.isPluginEngineSupported()` false.
- Flavor `plugin`: Chaquopy + `PythonPluginsEngine`, hỗ trợ cài plugin `.py`/archive, catalog, analyzer tĩnh/động, cập nhật SDK, cấp quyền plugin, log.
- Entry UI: `PluginsActivity`, deep link `nasettings/plugins`, plugin setting mở qua `?p=<pluginId>&s=<settingId>` (`SettingsHelper.openPluginSetting`).
- Chuỗi dịch plugin: `HihigramPluginListTranslation`, `HihigramPluginSettingsTranslate` (string trong `strings_hihigram_plugins.xml`).
- Khi sửa SDK: sửa trong `sdk_pysrc`, chạy `Tools/build-plugin-sdk-zip.py`; `Tools/build-plugin-sdk-zip.py --check` và `Tools/test-plugin-sdk-account-context.py` phải pass. Không sửa trực tiếp file zip.
- File plugin `.py` chạy trong sandbox/engine của Hihigram; giữ tương thích `elyx` alias (`import elyx` → `elyxcore`).

## 6. Config, settings & strings — quy tắc khi thêm tính năng

### 6.1. Hệ config

| Hệ | File | Kiểu | Prefs |
|---|---|---|---|
| Neko | `tw/nekomimi/nekogram/NekoConfig.java` | Java static fields + `ConfigItem`; load/init thủ công; 3 loại `Bool()/Int()/String()...`; `setConfig*()` | `nkmrcfg` |
| Nagram | `xyz/nextalone/nagram/NaConfig.kt` | Kotlin `object`; `addConfig("Key", ConfigItem.configType*, default)`; key CamelCase; có `ConfigItemKeyLinked`/`Group` cho UI link; migrate trong `init()`/`fixConfig()` | dùng chung `nkmrcfg` qua `NekoConfig.getPreferences()` |
| exteraGram | `com/exteragram/messenger/ExteraConfig.java` (+ `config/PrefClasses.kt`, `PrefEnum.java`) | Java static fields + `preferences`/`editor`; thêm key vào `BACKUP_KEYS` nếu muốn export/backup | `exteraconfig` |

Quy tắc:
- **Không đổi tên/kiểu key đã phát hành** (prefs lưu theo raw key). Nếu buộc đổi, viết migration trong `init()`/`loadConfig()` (xem migration `IgnoreUnreadCount` trong `NaConfig.kt`).
- Key mới nên đặt prefix `Hihigram...` nếu là tính năng riêng Hihigram; với tính năng port có thể giữ tên gốc nếu đúng hệ và chưa tồn tại, tránh trùng key giữa các hệ.
- `HihigramLabsActivity` là raw key-value editor cho config (debug/labs; vào từ Experimental → Labs).
- `NaConfig` và `NekoConfig` khá lớn; trước khi thêm key phải `rg` để tránh trùng/tương đương.
- `ExteraConfig` active là bản trong `src/main`; không sửa bản `src/full` trừ khi xác nhận lại Gradle sourceSet.
- Export/backup: `NekoSettingsActivity` có overflow Import/Export/Reset/Restart + cloud sync (`CloudSettingsHelper`); exteraGram backup dựa trên `ExteraConfig.BACKUP_KEYS`.

### 6.2. UI settings

- Activity nền: `BaseNekoSettingsActivity` (cell-based kiểu Neko) và `BaseNekoXSettingsActivity` (dựng theo `appendCell` + `ConfigCell*`).
- Cell có sẵn: `ConfigCellTextCheck`, `ConfigCellTextCheck2`, `ConfigCellTextCheckIcon`, `ConfigCellSelectBox`, `ConfigCellTextInput`, `ConfigCellTextInput2`, `ConfigCellTextDetail`, `ConfigCellTextDetailIcon`, `ConfigCellText`, `ConfigCellCustom`, `ConfigCellDivider`, `ConfigCellHeader`, `ConfigCellCheckBox`.
- Màn chính `NekoSettingsActivity`: categories General / Appearance / Ayu Moments / Translator / Chat / Plugins / Passcode / Experimental; Hihigram tools nằm rải trong General (`HihigramAutoRead*`, `HihigramKeywordReminders`, `HihigramNotificationRules`, `HihigramPinnedChannels`, `HihigramSecurityCheck`, HUD/guard…), Chat, Appearance, Experimental (Labs, một số ẩn).
- **Settings search index**: khi thêm row/di chuyển row, cập nhật `searchGuid(...)` trong `SettingsHelper` (và mapping deep link legacy nếu cần).
- Deep link settings: `https://t.me/nasettings/<section>` (và scheme `nasettings://...`, `tg://...`) được `SettingsHelper.processDeepLink` map; các section tiêu biểu: `general`, `appearance`, `chat`, `translator`, `plugins`, `ai`, `autoread`, `keywords`, `notifications`, `pinnedchannels`, `security`, `performance`, `localstars`, `experimental`, `emoji`, `ghostmode`, `maintabs`, `sidebar`, `pillstack`, `regexfilters`, `about`; mục passcode dùng key ẩn danh sinh bởi `PasscodeHelper.getSettingsKey()`. Query `?r=<rowKey>` chọn đúng hàng; giữ tương thích các key legacy khi đổi tên.

### 6.3. Strings & localization

- Hihigram tự viết: `TMessagesProj/src/main/res/values/hihigram_*.xml` và `strings_hihigram_*.xml` (hiện có: settings, extras, utilities, notifications, stickers, autoread, topics, login, proxy, labs, transfer, bubble_outline, branding, OCR, stars, status, plugins).
- String port từ upstream nằm ở `strings.xml`, `strings_na.xml`, `strings_nax.xml`, `strings_naxf.xml`, `strings_neko.xml`, `strings_port_*.xml`, `strings_oe_port.xml`, `strings_cherrygram.xml`, `strings_export.xml`, `extera_port_strings.xml`.
- **Mỗi string mới phải có cả EN (`values/`) và VI (`values-vi/`)**, cùng tên key, giữ nguyên placeholder (`%1$s`, `%1$d`…) và escape XML đúng. Các file `hihigram_*.xml`/`strings_hihigram_*.xml` đều có bản VI tương ứng; validator resource kiểm tra presence/placeholder.
- Không dùng lại key upstream cho nghĩa khác. `MissingTranslation`/`ExtraTranslation` bị tắt trong lint nên không dựa vào lint để bắt thiếu.
- **Bẫy:** một số string upstream còn sót nhưng không có config/logic, ví dụ `CombineMessage*`, `ActionBarButtons` trong `strings_na.xml` — **không kết luận tính năng đã có chỉ vì thấy string**; ngược lại key có thể nằm trong `NaConfig`/`NekoConfig` dưới tên khác.

## 7. Tính năng Hihigram đang có (không được làm hỏng khi port)

Khi merge/port upstream, **giữ nguyên** các tính năng và bản sắc Hihigram:

- **Sticker & icon:** Sticker Pack Manager (`tw/nekomimi/nekogram/stickers/StickerPackManagerActivity.java`, strings `HihigramSticker*`), cài/import `.icons` + icon pack (`tw/nekomimi/nekogram/ui/icons/*`, `IconPackManager`, `IconPackInstallSheet`), sticker preview, author row/credit (`HihigramStickerManagerCredit`), badge click (`ApiBadgeController`), `Meow~~`.
- **Intro/login:** `IntroActivity`, login UI/`LaunchActivity`, `LoginRequestFile`, QR login, login request save/share, session token, email help (`hihigram_login.xml`).
- **Chat/message:** message motion (`HihigramMessageMotion*`), unlimited selection/round video/document preview (`HihigramUnlimited*`), send long messages as file (`HihigramSendLongMessagesAsFile`), merge identical consecutive messages (`HihigramMergeDuplicates`), hide paid reaction stars, hide emoji categories, avatar shape (`HihigramAvatarShape`, `HihigramAvatarShapeDrawable`), gửi file kèm caption, ETA, v.v.
- **Tools/privacy:** auto-read (`HihigramAutoRead` + `HihigramAutoReadActivity`), keyword alerts (`KeywordReminders` + `HihigramKeywordRemindersActivity`), notification rules (`HihigramNotificationRules` + `HihigramNotificationRulesActivity`), scam warning (`HihigramScamWarning`), security overview (`HihigramSecurityActivity`), pinned search channels (`HihigramPinnedChannels` + activity), proxy scraper (`HihigramProxyScraper` + activity) và sponsor hider, transfer/download HUD (`HihigramDownloadSpeedHud*`, `HihigramTransferHud*`), large file guard (`LargeDownloadGuard`/`HihigramLargeFileGuard*`), local stars (`HihigramLocalStarsActivity`, `LocalStarsBalance`), Labs (`HihigramLabsActivity`), OCR, quick reaction từ notification, freeze/snow, v.v.
- **Nền kế thừa quan trọng:** toàn bộ NaConfig/NekoConfig settings; AyuGram ghost/spy/deleted/edited/regex/DB merger/forward; plugin engine + SDK; extera export (`export/` + `messageexport/`), feed, backup, camera base, player/lyrics (Lrclib), AI/LLM base; `ProfileDateHelper`; `PasscodeHelper`; `CloudSettingsHelper`; syntax highlight Prism4j; proxy WEB/SOCKS5/MTProto; `BubbleOutlineHelper` + `hihigram_bubble_outline.xml`; hạ tầng PiP `org/telegram/utils/pip/*`.
- Danh sách đầy đủ có thể quét nhanh bằng `SettingsHelper`, các `Neko*SettingsActivity`, `Hihigram*` và `res/values/*hihigram*.xml`. **Không xoá feature/string Hihigram khi merge upstream.**

## 8. Quy ước khi port / sửa code

1. **Khảo sát trước:** `rg` key/class/string/token trong Hihigram để tránh port trùng; đối chiếu báo cáo audit. Kết luận "chưa có" = *chưa thấy theo quét*, phải kiểm tra thực tế trước khi port.
2. **Không phá tính năng hiện có:** giữ nguyên hành vi/string/UI Hihigram (mục 7) khi thêm/sửa.
3. **Config:** thêm key đúng hệ (NaConfig/NekoConfig/ExteraConfig), default rõ ràng, migration nếu đổi kiểu/tên; cập nhật `BACKUP_KEYS` nếu cần backup; thêm UI cell + search index + deep link mapping nếu là màn/hàng mới.
4. **Strings:** thêm cả EN + VI, đúng prefix/file, giữ placeholder; chạy `validate-hihigram-resources.py`.
5. **Test/build:** build flavor `plugin` (hoặc ít nhất compile debug) trước khi push; chạy test standalone liên quan nếu sửa helper/settings/resources/plugin SDK; giữ `Tools/build-plugin-sdk-zip.py --check` xanh khi đụng SDK.
6. **Không commit:** `TMessagesProj/jni/*` (submodule dirty), `config_dump.txt`, `local.properties`, `AGENTS.md` (đang ignored), `build/`, `.gradle/`, `chaq_inspect/`, `_apk-archive-*/`, `*.log` không cần thiết.
7. **Không sửa `src/full/`** khi chưa xác nhận nó được nối vào Gradle (hiện không thấy trong `*.gradle`).
8. **Không push mặc định** khi user chỉ yêu cầu sửa/audit; hỏi/chờ chốt nếu là thay đổi lớn hoặc port hàng loạt.
9. Trước khi kết thúc: `git status --short`, `git diff --stat` để chắc không dính file ngoài ý muốn.

## 9. Audit 12 repo Acknowledgments — tóm tắt backlog

Nguồn: `README.md` mục Acknowledgments gồm **exteraless, NagramXF, nagram, NagramX, AyuGram4A, Cherrygram, exteraGram, OctoGram, PlusMessenger, Mango, LiteGram, TeleVipNext**.

- Báo cáo đầy đủ (file local, không commit): `C:\Users\Admin\AppData\Local\Temp\opencode\ack-research\final_report_vi.md`.
- Kết quả: ~119 mục đã gộp nhóm. **Chưa port dòng code nào**; chờ user chốt batch/ưu tiên.
- **P0 (7 nhóm):**
  1. Declutter / ẩn UI Premium & monetization (LiteGram + TeleVip + Nagram `Disable*/Hide*`).
  2. Action Bar & Menu Editor (Nagram/NagramX/NagramXF `ActionBarButtons`, `CustomDialogsMenu`, TeleVip MenuHub, Cherrygram/Octo menu, LiteGram action bar).
  3. Reading Checkpoints & Bookmarks 2.0 (TeleVip) trên nền `BookmarksHelper` (giới hạn 30/chat).
  4. Link Cleaner / Tracking Strip / ClearUrls / AdGuard (exteraless + TeleVip + extera).
  5. AI Hub nâng cấp (Nagram LLM API format/test/fetch/prompt/key rotation + NagramX Vertex + Cherrygram Gemini proxy/baseURL + TeleVip MCP/STT + exteraless catalog/streaming).
  6. Gói UX gửi & hiển thị (confirm GIF/sticker/voice/video, AutoInsertGIFCaption, AutoReplaceRepeat, AutoSplit, poll results/vote count, recent online, services time, media file size, addCommaAfterMention…).
  7. Privacy & Lock Center (Octo hidden/locked chats + biometric matrix, Cherrygram passcode/biometric gates, TeleVip HiddenChats + ScreenPrivacy `FLAG_SECURE`).
- **P1 (12 nhóm):** Message Filters 2.0; Automation Center (AutoReply/AutoReaction/AutoForward/NotificationGuard…); Vault (mã hoá deleted/edited/media + backup); Pinned Emojis/Hashtags + recent stickers; Speech offline + TTS + AI postprocess; Admin/group tools + Inline Bot Rules + External Sticker Cache; Media privacy & viewer; Per-chat Wallpaper + custom wallpaper/video; Camera 2.0; PiP & playback/chat UX nhỏ; Unified Inbox (Mango); Communities/Stories archive/ignore mentions/silence non-contacts.
- **P2 (15 nhóm):** Theme/UI/Player 2.0 + M3/glass; PeerBadges; Custom Font; Chat Remarks; Local overrides (pinned/folders/tags/faved); AyuSync read-state + WAL + kill button; Call Recording; Glyph + Quick Settings tile; Feed 2.0; Export/import & backup hub; utility tools (DuplicateFileScanner, ChannelBatchLeave, DownloadRetention, MangoSecurityCheck, RootTerminal…); profile/header small (CustomAppTitle, AppIdentity…); Mango extras (cần cân nhắc ToS); system tweaks + Translator 2.0; misc micro Nagram/Octo/Cherry.
- **Đã có tương đương, không port lại:** `CloudSettingsHelper` (sync settings qua Telegram cloud), `ProfileDateHelper` (`assets/id_date.json`), `BookmarksHelper` + `BookmarksActivity` + `BookmarkManagerActivity`, `BubbleOutlineHelper` + `StrokeOnViews`, PiP infra `org/telegram/utils/pip/*`, `SyntaxHighlight` (Prism4j), `NekoTranslatorSettingsActivity` + `LlmProvider*` (OpenAI/Gemini/Groq/DeepSeek/xAI/Cerebras/OllamaCloud/OpenRouter/VercelAIGateway) + `TranscribeProvider*` (CF/Gemini/OpenAI), `WebProxyTransport` + `ProxySettings.Type.WEB`, `DontSendGreetingSticker` (≈ `disableGreetingSticker`), `CustomEmojiSendMode` + `SendLockedCustomEmojiAsSticker` (≈ `SendPremiumEmojis`), `forceSnow` (≈ `ForceSnowfall`), `ExteraConfig` camera base, `DeletedGiftsManager` (mới là stub), v.v.
- **Lưu ý riêng TeleVipNext:** `NativeFeatureRegistry.registerHihigram()` hiện chỉ map native `DownloadSpeed`/`UploadSpeed` (qua NekoConfig boost) và kế thừa `registerNagramXFBase`; phần lớn module khác thuộc dạng hook-active/chưa native. `CustomAppTitle` (tiêu đề header chat list) khác `AppIdentity` (tên app/launcher) và khác `LauncherIconController`.
- **Quy tắc audit:** script quét token/key có false positive (match upstream/class trùng tên) và false negative (tính năng có dưới tên khác). Luôn xác minh bằng file/class/config cụ thể trước khi kết luận hoặc port.

## 10. Lệnh hay dùng để khảo sát

```powershell
# Tìm config key / class / string
rg -n "KeyName|ClassName|R\.string\.Hihigram" TMessagesProj/src/main
# Xem key trong các hệ config
rg -n "addConfig\(" TMessagesProj/src/main/kotlin/xyz/nextalone/nagram/NaConfig.kt
# Tìm row settings / cell đang dùng
rg -n "appendCell|ConfigCell" TMessagesProj/src/main/java/tw/nekomimi/nekogram/settings
# Recent work & trạng thái
git log --oneline -20
git status --short
```

Thứ tự đọc gợi ý khi mới vào repo: `README.md` → `AGENTS.md` (file này) → `tw/nekomimi/nekogram/helpers/SettingsHelper.java` → `NekoConfig.java` / `NaConfig.kt` / `ExteraConfig.java` → `NekoSettingsActivity.java` → các `res/values/*hihigram*.xml`.
