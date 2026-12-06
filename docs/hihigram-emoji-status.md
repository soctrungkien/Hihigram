# Hihigram shared emoji status

## Settings integration

The switch is available beside **Local Premium** under **Hihigram settings → AyuGram moments**, in English and Vietnamese. It is searchable and addressable with `https://t.me/hihigramsettings/ayumoments?r=HihigramEmojiStatus`. Enabling it in a build without a packaged key shows a setup notice; it never asks users to paste a secret into the app.

The publishing switch is disabled by default:

```java
NaConfig.INSTANCE.getHihigramEmojiStatus().Bool();
HihigramEmojiStatusHelper.setPublishingEnabled(currentAccount, enabled);
```

After changing Local Premium, call:

```java
HihigramEmojiStatusHelper.onSettingsChanged(currentAccount);
```

`HihigramEmojiStatusHelper.isPublishingConfigured()` reports only whether this APK has a non-empty, bounded publishing key. It does not expose the key or contact the service. The publishing preference is global, but enabling it queues only the explicitly supplied account. Other accounts are considered on their own natural local-status display or selection, with their own captured UID and login generation. Disabling publishing cancels pending writes globally. Viewing other people's statuses is independent of both publishing and Local Premium. Each natural public lookup sends the displayed numeric UID (and the usual HTTPS connection metadata, including the device’s public IP) to the configured third-party badge service; the UI description discloses the UID lookup. No message contents, contacts list, phone numbers or Telegram authentication credentials are attached.

`LocalPremiumStatusHelper.apply(account, userId, status)` requires an activated account that owns that exact UID and whose actual Telegram `User.premium` is false. `MessagesController.updateEmojiStatus` supplies its own `currentAccount`, not `UserConfig.selectedAccount`. Non-premium selections remain in per-UID local preferences; they do not modify `User.emoji_status` or `User.premium`, and do not send a Telegram status-update RPC.

## Packaging the publishing key

Provide a non-empty `TG_BADGE_EMOJI_APIKEY` entry in the untracked root `local.properties`. A non-blank `LOCAL_PROPERTIES` environment variable retains priority over the root file and accepts standard or URL-safe Base64 (including wrapped lines), or plain properties text. CI workflows pass the secret through `env`; decoding/parsing failures use a generic error without logging the value or falling back silently. If the entry is absent, publishing is a no-op; public reads still work. Do not add the real value to tracked files, diagnostics, URLs pasted into issue reports, or logs.

Packaging uses [MovTery/BuildKeys 1.0.0](https://github.com/MovTery/BuildKeys/tree/1.0.0), resolved from JitPack as `com.github.MovTery.BuildKeys:core:1.0.0` and applied as `com.movtery.buildkeys`. Its actual Groovy API is `string(name, value, true)` (the positional `hidden` parameter). It generates `xyz.nextalone.nagram.config.BuildKeys`, accessed in Kotlin as `BuildKeys.TG_BADGE_EMOJI_APIKEY`. No second plaintext `BuildConfig` field is generated.

**BuildKeys hiding is reversible obfuscation, not encryption or proof of account ownership.** Its default encoder is Base64 represented as integer literals, decoded lazily at runtime. A person who controls an APK or device can recover a bundled shared secret. A future service should use account-authenticated, short-lived authorization if stronger guarantees are required. Gradle inputs, local build output and any build-cache/diagnostic exports must also be treated as sensitive.

## Protocol and safety

Only these documented HTTPS GET operations are used:

- Read: `https://project-33dtd.vercel.app/api/tg-badge?checkemoji=<uid>`
- Publish: `https://project-33dtd.vercel.app/api/tg-badge?setemoji=<owned uid>&emoji=<document id>&emojikey=<key>`

Responses require boolean `ok: true`, an exact matching positive `uid`, and a positive decimal `emoji` document ID fitting a signed 64-bit integer. Exponents, fractions, booleans, negatives, overflow and mismatched UIDs are rejected. Responses are capped at 4096 decoded bytes, including chunked/compressed bodies.

Reads occur when `UserObject.getEmojiStatusDocumentId(user)` naturally needs a fallback. A real, unexpired Telegram status always wins, followed by an owned account's unexpired local selection, then a shared status for other users. Shared data is kept out of Telegram users and storage. Chat and profile titles use the same display-only helper as other status views; it creates a transient status for rendering without changing the Telegram user. Own shared copies are deliberately not used as fallback, so a local clear/expiry/opt-out cannot resurrect an old published selection on this device.

The process cache holds at most 512 users with a five-minute lifetime. Read requests are deduplicated by UID, capped at four concurrent calls, spaced by at least 250 ms, and limited to 30 per minute. Up to 128 short-lived display demands are queued for no more than a minute so users drawn in the same frame do not disappear behind the rate limit. Failed or absent statuses receive exponential per-user and service-wide backoff (30 seconds through 15 minutes); reads retry only on later display. Cache expiry triggers `updateInterfaces` with `UPDATE_MASK_EMOJI_STATUS` on active accounts. The own-user-specific `userEmojiStatusUpdated` event never carries a remote user (its listeners also drive the account drawer).

Writes are serialized globally, rate-limited to one every 15 seconds, coalesce to the latest local selection, and use at most five attempts in a retry burst with exponential backoff. After an exhausted burst, another burst requires a later natural display/settings action after a 15-minute cooldown. Successful selections are deduplicated in process memory. Retries and completions revalidate account slot, captured UID, login time, cleanup generation, actual premium flag, switches, current local selection, and local expiry. A network interceptor repeats validation immediately before dispatch. Account cleanup invalidates pending callbacks and cancels in-flight calls. A stale completion cannot acknowledge a newer selection. A fresh process may publish the current selection again.

The dedicated OkHttp client has no logging interceptors, no automatic connection retries, no HTTP cache, no redirects, and bounded connection/read/write/call timeouts. Neither request/response objects nor exception details are logged or surfaced. In particular, failure messages must never include the secret-bearing publish URL.

## Service limitations

There is **no documented clear/delete operation or remote expiry field**. The client never invents one and never sends an empty/zero emoji. Clearing a local status, its expiry, disabling publishing, or disabling Local Premium prevents further writes and removes/suppresses the local display as appropriate, but cannot erase an already stored remote badge. Other installations may continue to see that badge until it is replaced or the service supports deletion/expiry. Timed selections preserve their local `until`; the endpoint receives only the document ID, so their remote copy can outlive that time.

Cancellation is best-effort: it cannot undo an HTTP write that already reached the service. Serialization, revision checks, account-generation checks and pre-dispatch validation reduce stale writes, but the service has no conditional revision or server-verifiable ownership mechanism. Only an authenticated server protocol can eliminate those remaining races.

No builds, tests, compilation, syntax runners, ADB or emulators were used for this source-only change.
