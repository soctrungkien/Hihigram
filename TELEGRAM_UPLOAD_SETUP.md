# Telegram upload setup (CI)

The staging workflow can upload built APKs to a Telegram channel. This is separate
from building the app and only runs when explicitly requested.

## 1. Create the Telegram API app

1. Go to https://my.telegram.org/apps and log in with your phone number.
2. Create an app (any name/platform) and copy **api_id** and **api_hash**.

## 2. Create the upload bot

1. Chat with [@BotFather](https://t.me/BotFather), send `/newbot`, and copy the **bot token**.
2. Add the bot to the destination channel as an administrator with permission to post documents.

## 3. Get the destination chat id

- For a public channel you can use `@channelname`.
- For a private channel, forward a post from it to [@userinfobot](https://t.me/userinfobot) and use the numeric id (usually starts with `-100`).

## 4. Add GitHub secrets

In the repository: **Settings → Secrets and variables → Actions → New repository secret**.

| Secret | Value |
| --- | --- |
| `TG_API_ID` | api_id from my.telegram.org |
| `TG_API_HASH` | api_hash from my.telegram.org |
| `TG_BOT_TOKEN` | BotFather token |
| `TG_CHANNEL_DEV` | destination chat id or `@username` (staging) |
| `TG_CHANNEL_CANARY` | destination chat id or `@username` (canary) |
| `LOCAL_PROPERTIES` | contents of `local.properties` for signing / app ids |

Optional secrets/variables: `TELEGRAM_CAPTION` is a workflow input, not a secret.

## 5. Trigger an upload

- **Actions → Staging build → Run workflow**, tick `Push built APKs to Telegram channel` (optional caption can be supplied), or
- push a commit whose message contains `[push-tg]`.

The workflow builds first (`assembleStaging`), then the `telegram` job installs
`Tools/scripts/requirements.txt` and runs `Tools/scripts/upload.py`, which uploads
APKs found under `artifacts/` in batches of 10 as documents.

## Local test (optional)

```bash
pip install -r Tools/scripts/requirements.txt
TG_API_ID=... TG_API_HASH=... TG_BOT_TOKEN=... TG_CHAT_ID=... \
  ARTIFACTS_DIR=artifacts python Tools/scripts/upload.py
```

`TG_CHAT_ID` accepts a numeric id or `@username`. The script uses the Telethon
session name `ci_bot` and retries each batch up to three times.

## Troubleshooting

- `Could not find the requested entity`: the bot is not a member/admin of the channel, or the id is wrong.
- `Bot invalid`/`Unauthorized`: token or api_id/hash mismatch.
- No artifacts: the build job failed, or the artifact names/paths changed.
- 429/FloodWait: wait and rerun; Telegram limits bulk uploads.
