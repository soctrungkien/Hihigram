# Plugin analysis and source badges

## Before installation

The plugin installation sheet shows a static capability/threat report before enabling its install button. The overall severity, status and blocking warnings stay visible; the full findings are collapsed by default and a **Show detailed findings** row expands or hides them. Findings are grouped into **App, Code, Messages, Network, Files, Device**, and, where present, **Account, Stealth, Packages, Other**. Categories and findings show a severity: **Info, Caution, High risk, Critical indicator**. Tap a finding for its explanation, limitations and available source-line references.

Analysis reads a snapshot of the selected file, with a 64 MiB review/installation limit. The sheet displays its SHA-256 and checks a catalog checksum when one is provided. Metadata shown in the sheet must also match the analyzed snapshot, including the expected plugin ID/version from a Git index when available. Installation checks the analyzed hash again before parsing staged metadata, preparing dependencies or activation. A checksum or metadata mismatch blocks that installation; select/download the intended file again and reopen the sheet if its details changed. A matching checksum proves only agreement with that file/index, not that the author or code is safe.

If the packaged/native analyzer is unavailable or fails, supported plain UTF-8 plugin files up to 2 MiB receive a separately labeled, text-only heuristic report. It searches for known indicators without importing or running the plugin. It can match comments/strings, miss indirect or encoded behavior, and cannot establish data flow. Archives, compiled/native code, dependencies and larger/unsupported files must not be described as fully inspected. Unavailable categories are labeled separately from categories with no reported indicators. A missing, incomplete or heuristic report, analysis limits, an unavailable installed-version comparison, or any high-severity finding requires explicit acknowledgement before continuing; a lower overall severity does not bypass an individual high-risk finding.

**No findings is not a clean bill of health.** Neither analyzer is an Android permission manager or a plugin sandbox. Plugins execute with the host application's capabilities once loaded; static warnings cannot guarantee safety or stop every harmful action. Inspect the source and install only code you understand. Analysis does not upload the selected file to an online malware scanner; the existing analyzer-update, catalog-download and dependency-installation paths may still use the network.

The **Enable after installation** checkbox is off by default for a new installation and is not offered in safe mode. Leaving it off installs without enabling, and a new safe-mode installation stays disabled after safe mode ends. An already-enabled update preserves that choice without offering a misleading opt-out; a disabled update may be enabled explicitly outside safe mode. Updates do not silently force a new plugin on. Installing dependencies is a separate operation and can itself run package installation code: an unchecked box does not make an untrusted package safe to install.

## Catalog and publisher labels

The plugin catalog entry opens exteraGram's `@exteraPlugins` repository (channel ID `2562664432`) by default. Hihigram keeps exteraGram's catalog/folder protocol, currently the folder slug `pPhOtEq00KhjYTc6`. Reading this folder lists its repositories; it does not join channels. User-added repositories remain separate. A listing, repository name, forwarded channel identity, matching plugin ID/version, checksum or publisher badge is **provenance, never a safety verdict**.

Publisher recognition checks the upstream metadata formats separately:

- **exteraGram:** its pinned metadata channel and `remote_config` / `trusted_plugins=[...]` list.
- **NagramXF:** its pinned metadata channel and `#trusted_plugins` JSON list.

These lists are cached with bounded freshness; bundled known channel IDs may be used when a fresh list is unavailable. The newest valid metadata replaces the old list rather than unioning historical lists, so removed publishers are not permanently retained. An unavailable lookup is not proof of recognition. The installation sheet identifies the recognized source(s), channel ID and checksum availability, and explains these limits.

These upstream lookups are separate from Hihigram's own remote configuration/update source, `@hihigramupdate` (channel ID `5824701028`). The app does not change its own configuration source to exteraGram or NagramXF merely to obtain plugin lists.

## Account badges are different

exteraGram account/profile badges are read-only upstream profile metadata, not plugin analysis results. They are independent of Hihigram's existing `https://project-33dtd.vercel.app/api/tg-badge?check=...` badges and shared emoji-status protocol. Where enabled by the existing API-badge setting, public exteraGram profile lookups use `https://api.exteragram.app/api/v1/profiles/<numeric ID>` with no Telegram authentication token attached. This discloses the displayed numeric ID and normal HTTPS connection metadata to that service.

Chat/profile titles and catalog headers/cells use the screen’s explicit account when looking up publishers and loading animated badge documents. Animated badges follow view attachment and theme colors, and refresh when upstream lookups complete. Hihigram badges keep their existing priority; optional profile/publisher badges take only remaining title slots, without replacing Telegram status/Premium, scam/fake, verification, mute or bot-verification indicators. A title with no free slot may omit an optional badge. Accessibility labels distinguish Hihigram badges, exteraGram profile badges and recognized plugin publishers; arbitrary upstream badge text is not treated as a safety explanation.

A developer/supporter badge or recognized-publisher label must not be interpreted as evidence that any plugin file is safe. This integration does not purchase supporter status, grant ownership or implement remote badge editing.

### Profile/chat-title presentation handoff

Use `BadgesController.getBadge(peer, currentAccount)` rather than the selected-account overload; use `BadgesController.INSTANCE.getSecondaryBadge(user, currentAccount)` for upstream secondary-slot eligibility. The latter requires a fetched profile with change eligibility and a matching fetched badge, then checks for developer status or a badge different from that profile's default. Comparing a caller-supplied document ID alone must not grant ownership or status. These metadata checks are separate from title layout: rendering still requires an unoccupied slot. `BadgesController.INSTANCE.getCustomBadgeId(peer, currentAccount)` is also available; `getDefaultBadge` is only a comparison baseline and must not be rendered as proof of supporter status.

Keep Hihigram's independent `ApiBadgeController` rendering and title-slot priority. Read the localized accessibility label through `BadgesController.getBadgeContentDescription(badge)` and refresh on the account's `NotificationCenter.updateInterfaces` / `MessagesController.UPDATE_MASK_EMOJI_STATUS`. Attach/detach animated documents with the owning view. `ProfileActivity.java` and `ChatAvatarContainer.java` provide the presentation integration; the plugin installer remains separate from those views.

The profile cache holds at most 512 memory and disk entries, refreshes after one hour, hard-expires after 24 hours and retries failed lookups after five minutes on a subsequent lookup. At most four requests run together, responses are limited to 16 KiB, and a 404 or deleted profile clears badge/status/ownership state. Temporary network/schema failures retain only the last valid answer until hard expiry. Disabling the existing badge setting suppresses profile lookups and rendering; no badge-editing requests are sent.

## Localization and references

The plugin integration includes English and Vietnamese copy. Its dedicated resource reader uses the app-selected locale for resources outside Telegram's binary-string allowlist, avoiding hash-only `LOC_ERR` lookups for those strings.

Protocol references:

- [exteraGram plugin catalog controller](https://github.com/exteraSquad/exteraGram/blob/main/TMessagesProj/src/main/java/com/exteragram/messenger/plugins/catalog/PluginCatalogController.kt)
- [exteraGram badge controller](https://github.com/exteraSquad/exteraGram/blob/main/TMessagesProj/src/main/java/com/exteragram/messenger/badges/BadgesController.kt)
- [exteraGram profile API](https://github.com/exteraSquad/exteraGram/tree/main/TMessagesProj/src/main/java/com/exteragram/messenger/api)
- [NagramXF source](https://github.com/Keeperorowner/NagramXF)

No builds, compilation, syntax runners, tests, ADB, devices or emulators were used for this source-only implementation. Native analyzer payloads/library and `plugin_analyzer/texts.json` are absent from this checkout; full analyzer behavior and packaging remain unverified. The available AyuGram `rewrite` branch did not provide an applicable capability-analysis UI reference, so AyuGram parity is not claimed.

Read-only upstream source and HTTP checks confirmed the public exteraGram profile route/schema, not Android runtime behavior or future service availability. Live Telegram publisher-list payloads have not been verified. exteraGram's metadata invite is checked without joining, and only an Already/Peek result with the pinned channel ID and an access hash can authorize a list read; an invite preview without that peer retains the disclosed fallback. Runtime layout, install/cancellation transactions and profile/chat-title presentation remain source-reviewed only.
