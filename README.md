# Hihigram

A fork of [Nagram XF](https://github.com/Keeperorowner/NagramXF), which itself is based on [Nagram X](https://github.com/risin42/NagramX). Hihigram keeps the feature set of its upstream (including most features from exteraGram and AyuGram) under its own branding and build pipeline.

It also supports logging in as a bot: on the login screen, open the three-dot menu and choose **Bot Login**, then paste the token from [@BotFather](https://t.me/BotFather).

## Download

* [GitHub Releases](https://github.com/soctrungkien/Hihigram/releases)

## Hihigram Extras

Open **Settings → Hihigram settings → Experimental**, then scroll to the **Hihigram Extras** section. Features are optional; turning off an extra restores the normal behavior unless a per-chat override is set. Settings include English and Vietnamese descriptions.

| Feature | What it does |
| --- | --- |
| Read all when opening a chat | Opt in to clearing the unread backlog of the chat you open. Per-chat overrides can inherit the global choice, disable this extra, or enable it. This does not open or read other chats, play voice messages, or override Ayu/Ghost read-receipt privacy. Secret chats and unsupported topic/preview contexts are excluded. |
| Send safeguards | Confirm text and bot commands before sending; review voice/round-video recordings before sending. Cancel keeps the draft or recording. Telegram paid-message and scheduling prompts remain in effect. |
| Chat interaction | Disable double-tap reactions without disabling other double-tap actions; hide the reacted-users list or reaction notifications; close the keyboard after sending. Saved Messages tags remain available. |
| Display controls | Hide sticker timestamps or the proxy menu shortcut, disable pull-down home search while keeping explicit search, use compact message-menu rows, and show/hide chat-list online dots. Online dots use only Telegram-provided status data. |
| Keyword alerts and notification rules | Open the account-specific editors to enable and manage local keywords and per-chat notification rules independently. Keyword matches label eligible incoming notifications; they do not create an extra alert. Rules can filter notifications, not message delivery, and do not unmute chats or bypass Telegram/Android notification permissions. |
| Download tools | Show a foreground download-speed HUD, open the CPU/memory/app-network performance monitor, and warn before large user-initiated downloads. Choose 50 MB, 100 MB, 500 MB, or 1 GB (decimal units). Cancelling a guarded action does not enqueue the download. Automatic downloads, streaming and playback behavior are unchanged. |
| Link-safe translation | Keep URLs, linked labels and link destinations intact rather than sending them through the text translation step. Manual input translation retains supported formatting when this option is on; stale or cancelled results do not replace an edited draft, and retries use the same captured input. |
| Pinned search channels | Manage local channel shortcuts in recent search. Pinning does not join a channel or send messages. |
| Security overview and scam warnings | Reach Telegram security controls from one overview and display warnings based on Telegram’s scam/fake flags. This is not an antivirus scan and cannot guarantee an account is trustworthy. |
| Appearance shortcuts | Reach the app’s built-in appearance options without downloading themes or assets from another client. |

These extras are independently implemented, with feature inspiration from **[Mango](https://github.com/2492866096/Mango)**. Mango source code and artwork are not imported. Auto-join, broadcast/mass sending, spam emoji/messages, automatic messaging, settings history/synchronization, and photo-to-sticker conversion are deliberately not included.

### Locked custom emoji fallback

Under **Experimental → Locked Emoji Send Mode**, choose exactly one fallback:

- **Off**: use Telegram’s normal custom-emoji restrictions.
- **Send as sticker**: send a compatible WebP/WebM custom emoji as a standalone sticker; TGS-only emoji are not converted.
- **Send as `<hihigram-emoji>` tag**: insert `<hihigram-emoji>DOCUMENT_ID</hihigram-emoji>` into the draft as plain text. Hihigram renders supported markers inline as custom emoji. Other clients may display the literal marker; this does not grant Telegram Premium or create a premium custom-emoji entity.

Tag rendering preserves the original text and entity offsets, including links after a marker. Copying/exporting retains the plain-text marker. Code blocks and URL entities are left literal; invalid IDs and markers beyond the rendering limit remain text.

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
    KEYSTORE_PASS=<keystore_password>
    ALIAS_NAME=<key_alias>
    ALIAS_PASS=<key_password>
    ```

    For GitHub Actions, base64-encode this file and save it as the `LOCAL_PROPERTIES` secret. `release.yml` also accepts optional `KEYSTORE_BASE64`, `KEYSTORE_PASS`, `ALIAS_NAME` and `ALIAS_PASS` secrets; without `KEYSTORE_BASE64` it uses `TMessagesProj/release.keystore` from the repo.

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
- [Mango](https://github.com/2492866096/Mango) — feature inspiration for independently implemented Hihigram Extras; no Mango source code or artwork is bundled.
