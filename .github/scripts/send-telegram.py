"""Sends the APKs in ARTIFACTS_DIR to a Telegram chat as one album, over MTProto (the Bot API stops at 50 MB)."""

import asyncio
import html
import os
import sys
from pathlib import Path

from telethon import TelegramClient
from telethon.sessions import StringSession

import telegram_changelog

SECRETS = ("TELEGRAM_API_ID", "TELEGRAM_API_HASH", "TELEGRAM_BOT_TOKEN", "TELEGRAM_CHAT_ID")
CAPTION_LIMIT = 1024


def caption(count: int) -> str:
    env = os.environ
    repo = env.get("GITHUB_REPOSITORY", "")
    sha = env.get("GITHUB_SHA", "")
    top = [f"<b>{html.escape(env.get('APP_NAME', 'Specty'))} {html.escape(env.get('BUILD_CHANNEL', 'Build'))}</b>"]
    custom = env.get("TELEGRAM_CAPTION", "").strip()
    if custom:
        top.append(custom)
    bottom = [f'Commit: <a href="https://github.com/{repo}/commit/{sha}"><code>{sha[:7]}</code></a>', f"Files: {count} APK"]
    if env.get("RELEASE_TAG"):
        bottom.append(f'<a href="https://github.com/{repo}/releases/tag/{env["RELEASE_TAG"]}">Release notes</a>')

    base, found = None, []
    try:
        base, found = telegram_changelog.changes(sha)
    except Exception as error:  # the APKs still go out when the list cannot be read
        print(f"::warning::Cannot read the changes: {error}")
    if base:
        link = f"https://github.com/{repo}/compare/{base[:12]}...{sha[:12]}"
        room = CAPTION_LIMIT - len("\n".join(top + bottom)) - 4
        middle = ["", telegram_changelog.render(found, room, link), ""]
    else:
        middle = [f"<blockquote>{html.escape(env['COMMIT_SUBJECT'])}</blockquote>"] if env.get("COMMIT_SUBJECT") else []
    return "\n".join(top + middle + bottom)


async def main() -> None:
    missing = [name for name in SECRETS if not os.environ.get(name, "").strip()]
    if missing:
        sys.exit(f"::error::Missing repository secret(s) for: {', '.join(missing)}")
    api_id, api_hash, token, chat = (os.environ[name].strip() for name in SECRETS)
    apks = sorted(str(p) for p in Path(os.environ.get("ARTIFACTS_DIR", "artifacts")).rglob("*.apk"))
    if not apks:
        sys.exit("::error::No APK to send.")
    # A numeric id (-100...) has to be an int, a public channel stays a @name
    target = int(chat) if chat.lstrip("-").isdigit() else chat

    client = TelegramClient(StringSession(), int(api_id), api_hash)
    await client.start(bot_token=token)
    try:
        for start in range(0, len(apks), 10):
            batch = apks[start:start + 10]
            captions = [""] * len(batch)
            if start + 10 >= len(apks):
                captions[-1] = caption(len(apks))
            await client.send_file(target, batch, caption=captions, force_document=True, parse_mode="html")
    finally:
        await client.disconnect()
    print(f"Sent {len(apks)} APK(s).")


asyncio.run(main())
