# Hihigram

A fork of [Nagram XF](https://github.com/Keeperorowner/NagramXF), which itself is based on [Nagram X](https://github.com/risin42/NagramX). Hihigram keeps the feature set of its upstream (including most features from exteraGram and AyuGram) under its own branding and build pipeline.

It also supports logging in as a bot: on the login screen, open the three-dot menu and choose **Bot Login**, then paste the token from [@BotFather](https://t.me/BotFather).

## Download

* [GitHub Releases](https://github.com/soctrungkien/Hihigram/releases)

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
