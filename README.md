<p align="center">
  <img src="TMessagesProj/src/main/res/mipmap-xxxhdpi/ic_launcher_hihigram_round.png" alt="Hihigram" width="120" />
</p>

<h1 align="center">Hihigram</h1>

<p align="center">A feature-packed Telegram client for Android, built for privacy, deep customization and a smoother everyday chat experience.</p>

## Download

* [GitHub Releases](https://github.com/soctrungkien/Hihigram/releases)

## Screenshots

<p align="center">
  <img src="Screenshot/Screenshot_20261214_160805_Hihigram.jpg" alt="Hihigram 1" width="32%" />
  <img src="Screenshot/Screenshot_20261214_160820_Hihigram.jpg" alt="Hihigram 2" width="32%" />
  <img src="Screenshot/Screenshot_20261214_160831_Hihigram.jpg" alt="Hihigram 3" width="32%" />
</p>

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

- [exteraless](https://github.com/exteraless/exteraless)
- [Nagram XF](https://github.com/Keeperorowner/NagramXF)
- [Nagram](https://github.com/nextalone/nagram)
- [NagramX](https://github.com/risin42/NagramX)
- [AyuGram](https://github.com/AyuGram/AyuGram4A)
- [Cherrygram](https://github.com/arsLan4k1390/Cherrygram)
- [exteraGram](https://github.com/exteraSquad/exteraGram)
- [OctoGram](https://github.com/OctoGramApp/OctoGram)
- [Plus Messenger](https://github.com/rafalense/Plus-Messenger)
- [Mango](https://github.com/2492866096/Mango)
- [LiteGram](https://github.com/nonFeature/LiteGram)
- [TeleVip Next (LSPosed)](https://github.com/doandat943/TeleVip-Next-LSPosed)

## Analyzer assets

The full plugin analysis suite (`libextera_analyzer.so`, `texts.json`, `build_id`, `release`) is downloaded from [exteraSquad/plugins-pysdk-builds](https://github.com/exteraSquad/plugins-pysdk-builds)