# Hihigram

A fork of [NagramXF](https://github.com/Keeperorowner/NagramXF), which itself is based on [Nagram X](https://github.com/risin42/NagramX). Hihigram keeps the feature set of its upstream (including most features from exteraGram and AyuGram) under its own branding and build pipeline.

It also supports logging in as a bot: on the login screen, open the three-dot menu and choose **Bot Login**, then paste the token from [@BotFather](https://t.me/BotFather).

## Download

* [GitHub Releases](https://github.com/soctrungkien/Hihigram/releases)

## Hihigram Extras

Open **Settings → Hihigram settings → Experimental**, then scroll to the **Hihigram Extras** section. Features are optional; turning off an extra restores the normal behavior unless a per-chat override is set. Settings include English and Vietnamese descriptions. Existing recording-preview, sticker-timestamp and double-tap controls remain on their original Chat settings page; reaction alerts stay under Notifications → Reactions. Legacy Extras choices are migrated once.

| Feature | What it does |
| --- | --- |
| Read all when opening a chat | Opt in to clearing the unread backlog of the chat you open. Per-chat overrides can inherit the global choice, disable this extra, or enable it. This does not open or read other chats, play voice messages, or override Ayu/Ghost read-receipt privacy. Secret chats and unsupported topic/preview contexts are excluded. |
| Send safeguards | Confirm text and bot commands before sending. The existing Chat settings recording-preview control handles voice and round videos; no duplicate Extras switch is added. Cancel keeps the draft or recording. Telegram paid-message and scheduling prompts remain in effect. |
| Chat interaction | Hide the reacted-users list and close the keyboard after sending. Use the existing incoming/outgoing double-tap action settings to disable reactions, and Notifications → Reactions to mute reaction alerts. Saved Messages tags remain available. |
| Display controls | Hide the proxy menu shortcut, disable pull-down home search while keeping explicit search, use compact message-menu rows, and show/hide chat-list online dots. Sticker timestamps remain under the existing Chat settings control. Online dots use only Telegram-provided status data. |
| Keyword alerts and notification rules | Open the account-specific editors to enable and manage local keywords and per-chat notification rules independently. Keyword matches label eligible incoming notifications; they do not create an extra alert. Rules can filter notifications, not message delivery, and do not unmute chats or bypass Telegram/Android notification permissions. |
| Download tools | Show a foreground download-speed HUD that fades in and out, open the CPU/memory/app-network performance monitor, and warn before large user-initiated downloads. Choose 50 MB, 100 MB, 500 MB, or 1 GB (decimal units). Cancelling a guarded action does not enqueue the download. Automatic downloads, streaming and playback behavior are unchanged. |
| Link-safe translation | Keep URLs, linked labels and link destinations intact rather than sending them through the text translation step. Manual input translation retains supported formatting when this option is on; stale or cancelled results do not replace an edited draft, and retries use the same captured input. |
| Pinned search channels | Manage local channel shortcuts in recent search. Pinning does not join a channel or send messages. |
| Security overview and scam warnings | Reach Telegram security controls from one overview and display warnings based on Telegram’s scam/fake flags. This is not an antivirus scan and cannot guarantee an account is trustworthy. |
| Snowfall background | Toggle exteraGram’s built-in snowfall effect on the action bar, drawer and chat background regardless of the date (chat background animations must be enabled). |

These extras are independently implemented, with feature inspiration from **[Mango](https://github.com/2492866096/Mango)**. Mango source code and artwork are not imported. Auto-join, broadcast/mass sending, spam emoji/messages, automatic messaging, settings history/synchronization, and photo-to-sticker conversion are deliberately not included.

### Locked custom emoji fallback

Under **Experimental → Locked Emoji Send Mode**, choose exactly one fallback:

- **Off**: use Telegram’s normal custom-emoji restrictions.
- **Send as sticker**: send a compatible WebP/WebM custom emoji as a standalone sticker; TGS-only emoji are not converted.
- **Hihigram’s own emoji format** (**Định dạng emoji riêng của Hihigram**): keep selected emoji looking like ordinary inline emoji while composing. On send, serialize them as `<hihigram-emoji>DOCUMENT_ID</hihigram-emoji>`. Hihigram renders supported markers as emoji; emoji-only messages use the custom-emoji presentation without a bubble. Other clients may display the literal marker; this does not grant Telegram Premium or create a premium custom-emoji entity.

Tag rendering preserves the original text and entity offsets, including links after a marker. Copying/exporting retains the plain-text marker. Code blocks and URL entities are left literal; invalid IDs and markers beyond the rendering limit remain text.

## Shared emoji status

Under **Hihigram settings → AyuGram moments**, enable **Local Premium** and **Hihigram emoji status** (**Trạng thái emoji Hihigram**) to share an emoji status for an account without real Telegram Premium. Publishing is off by default. Only that account’s own status is published. A real Telegram status takes precedence. Turning either switch off stops publishing; saved statuses of other users are still displayed. The badge API does not document deletion, so disabling does not promise to erase an already published status.

The service is `https://project-33dtd.vercel.app/api/tg-badge`. Public lookups send the displayed user’s numeric Telegram ID to this third-party endpoint, independently of the publishing switch. Builds read `TG_BADGE_EMOJI_APIKEY` from `local.properties` (or the base64 `LOCAL_PROPERTIES` CI secret) and hide the packaged string with [BuildKeys](https://github.com/MovTery/BuildKeys). Without a key, publishing is unavailable but public lookups still work. Do not commit credentials. APK string hiding is obfuscation, not a guarantee that a shared client-side key cannot be extracted. See [protocol, privacy and service limitations](docs/hihigram-emoji-status.md).

## Copy text from images

Open an ordinary photo message in the photo viewer and choose **Copy text from photo** from the overflow menu. The image must already be available locally. Recognition runs on-device using the existing Google OCR module; there is no image upload or server fallback. Protected, secret, ephemeral and paid media are excluded. If the OCR module is unavailable or no text is found, the app shows a localized notice. Latin-script recognition, accuracy and reading order depend on the device recognizer.

## Plugins, analysis and badges

The **Plugins** page includes exteraGram’s publisher catalog and user-added repositories. Reading the catalog does not join its channels. Before installation, a local static report groups possible capabilities into **App, Code, Messages, Network, Files and Device**, with severity labels; detailed findings start collapsed and can be expanded in the sheet. If the full analyzer is unavailable, supported UTF-8 source receives an explicitly limited text-only check. A missing, incomplete or heuristic report, or high-risk indicators, requires an extra confirmation; a file/checksum or metadata mismatch blocks installation.

**Enable after installation** starts unchecked for new plugins. Enabled updates keep their existing choice; disabled updates can be enabled explicitly, except in safe mode. Analysis and SHA-256 checks bind the review to the installed file, but do not sandbox plugins or certify safety. Installing dependencies may still download and run package-installation code even with that checkbox off.

Hihigram badges, read-only exteraGram profile badges, and recognized exteraGram/NagramXF plugin publishers are separate signals. Where a title has space, optional badges appear without replacing its Telegram status, verification, scam/fake or mute indicators. A badge, catalog listing, checksum or absence of warnings is **not a plugin safety verdict**. Badge lookups disclose displayed numeric IDs to their respective services. Plugin-specific English/Vietnamese strings use the app-selected locale rather than unsupported binary-string hashes. See [analysis, source recognition, privacy and limits](docs/hihigram-plugins.md).

## Local Stars display

Open **Hihigram settings → AyuGram moments → Local Stars display** to opt in to a local display balance. It is disabled by default, belongs to the signed-in account, and is explicitly marked as local. Purchases, paid messages, gifts, reactions, transfers, and affordability checks always use Telegram’s real balance. This does not create spendable Stars or fake a server transaction.

## Settings links

Newly copied settings links always use `nasettings`, including plugin settings links (`https://t.me/nasettings?p=...&s=...`). Incoming settings links accept only `nasettings` and `exteraSettings` (case-insensitively). These route to Hihigram’s existing settings, not separate copies of exteraGram screens. Row links (`?r=...` / `?row=...`) and confirmed settings imports (`?v=...` / `?value=...`) remain supported. Copied links encode row names, plugin paths, and values, including spaces and reserved URL characters.

Examples (both incoming forms are supported):

- `https://t.me/nasettings/plugins` (generated form)
- `https://t.me/exteraSettings/plugins` (accepted alias)
- `tg://nasettings/extras`
- `tg://settings/exteraSettings/ayumoments`
- `exterasettings://local-stars`
- `https://t.me/nasettings/auto-read`

Additional pages include `ai`, `keywords`, `notification-rules`, `reactions`, `pinned-channels`, `security`, and `performance`. Unknown routes show the existing unknown-option notice; links do not silently enable features. Legacy Extras links for recording confirmation, sticker timestamps, double-tap reactions and reaction notifications lead to their existing upstream controls.

## Compilation Guide

1. Clone the repository with its submodules:

    ```bash
    git clone --recursive --shallow-submodules https://github.com/soctrungkien/Hihigram.git Hihigram
    ```

    If you already cloned the repository without submodules, run:

    ```bash
    git submodule update --init --recursive --depth=1
    ```

2. Obtain API credentials (`TELEGRAM_APP_ID` and `TELEGRAM_APP_HASH`) from the [Telegram Developer Portal](https://my.telegram.org/auth). Create `local.properties` in the project root:

    ```properties
    TELEGRAM_APP_ID=<your_app_id>
    TELEGRAM_APP_HASH=<your_app_hash>
    TG_BADGE_EMOJI_APIKEY=<optional_badge_api_key>
    KEYSTORE_PASS=<keystore_password>
    ALIAS_NAME=<key_alias>
    ALIAS_PASS=<key_password>
    ```

    For GitHub Actions, save this file as the `LOCAL_PROPERTIES` secret, preferably Base64-encoded. Standard Base64, URL-safe Base64 (`-` / `_`), wrapped Base64 lines, and plain properties text are accepted. A non-blank `LOCAL_PROPERTIES` takes priority over the root file; invalid input fails with a generic error without logging the secret. Workflows pass it through `env`, not shell interpolation. `release.yml` also accepts optional `KEYSTORE_BASE64`, `KEYSTORE_PASS`, `ALIAS_NAME` and `ALIAS_PASS` secrets; without `KEYSTORE_BASE64` it uses `TMessagesProj/release.keystore` from the repo.

3. For APK signing: replace `TMessagesProj/release.keystore` with your keystore (keytool command: `keytool -genkeypair -v -keystore release.keystore -alias androidkey -keyalg RSA -keysize 2048 -validity 10000`).

4. For FCM support: replace `TMessagesProj/google-services.json` with your own Firebase configuration file whose `package_name` matches `APP_PACKAGE` in `gradle.properties` (currently `app.hihigram.messenger`).

5. Replace project-specific metadata:

    - Set your Google Maps API key in the `com.google.android.maps.v2.API_KEY` meta-data entry in `TMessagesProj/src/main/AndroidManifest.xml`.
    - Set `BaseRemoteHelper.CHANNEL_METADATA_ID` in `TMessagesProj/src/main/java/tw/nekomimi/nekogram/helpers/remote/BaseRemoteHelper.java` to your metadata channel's numeric ID, without the `-100` prefix.
    - Channel/plugin usernames inherited from the upstream fork (for example `@NagramXF`) are still present in the app. Replace them with your own channels if you want fully independent branding.

6. Open the project in Android Studio to start building. The default CI build produces a single APK from the `plugin` flavor, used as the normal release build.

## Notice

This project reverse-engineered and uses some code from closed-source projects.

For the functionality obtained through reverse engineering in this section, the original developers are listed as contributors.

## Acknowledgments

- [Nagram XF](https://github.com/Keeperorowner/NagramXF)
- [Nagram](https://github.com/nextalone/nagram)
- [NagramX](https://github.com/risin42/NagramX)
- [AyuGram](https://github.com/AyuGram/AyuGram4A)
- [Cherrygram](https://github.com/arsLan4k1390/Cherrygram)
- [exteraGram](https://github.com/exteraSquad/exteraGram)
- [OctoGram](https://github.com/OctoGramApp/OctoGram)
- [Plus Messenger](https://github.com/rafalense/Plus-Messenger)
- [Mango](https://github.com/2492866096/Mango)
