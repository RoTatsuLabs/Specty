"""The list of changes since the last build that reached Telegram.

The commit that was last sent is kept in the ref refs/telegram/<channel>, which the workflow moves after a successful
send. A build that is not sent leaves it where it was, so its changes go out with the next one.
"""

import html
import json
import os
import re
import urllib.error
import urllib.request

SECTIONS = (("Baru", ("feat",)), ("Perbaikan", ("fix", "perf")))
SUBJECT = re.compile(r"^(\w+)(?:\([^)]*\))?!?:\s*(.+)$")


def api(path: str):
    """A GitHub API answer, or None when there is nothing at that path."""
    request = urllib.request.Request(
        f"https://api.github.com/repos/{os.environ['GITHUB_REPOSITORY']}/{path}",
        headers={"Authorization": f"Bearer {os.environ['GITHUB_TOKEN']}", "Accept": "application/vnd.github+json"},
    )
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            return json.load(response)
    except urllib.error.HTTPError as error:
        if error.code == 404:
            return None
        raise


def subjects(base: str, head: str, fetch=api) -> list:
    """The first lines of the commits in head that base does not have, oldest first."""
    found, page = [], 1
    while True:
        answer = fetch(f"compare/{base}...{head}?per_page=100&page={page}")
        if answer is None:
            return found
        commits = answer.get("commits", [])
        found += [c["commit"]["message"].split("\n", 1)[0] for c in commits]
        if len(commits) < 100:
            return found
        page += 1


def changes(head: str, fetch=api):
    """(base, subjects) for this send; base is None when nothing says where to start."""
    channel = os.environ.get("BUILD_CHANNEL", "Build").split()[0].lower()  # "Release v1.2.0" is "release"
    marker = fetch(f"git/ref/telegram/{channel}")
    base = marker["object"]["sha"] if marker else os.environ.get("SINCE_FALLBACK", "").strip()
    if not base:
        return None, []
    new = subjects(base, head, fetch)
    # After a rewritten history the old commits come back under new ids; those already sent are left out.
    sent = set(subjects(head, base, fetch))
    return base, [s for s in new if s not in sent]


def grouped(found: list) -> list:
    """(heading, [text]) for the commits a person using the app would notice, newest first."""
    parsed = [m.groups() for m in (SUBJECT.match(s) for s in reversed(found)) if m]
    out = []
    for heading, kinds in SECTIONS:
        texts = list(dict.fromkeys(text for kind, text in parsed if kind in kinds))
        if texts:
            out.append((heading, texts))
    return out


def render(found: list, room: int, link: str) -> str:
    """The grouped list as Telegram HTML in at most [room] characters, ending in a link when not all of it fits."""
    groups = grouped(found)
    if not groups:
        return "Tidak ada perubahan yang terasa di aplikasi."
    lines = []
    for heading, texts in groups:
        if lines:
            lines.append(("", False))
        lines.append((f"<b>{heading}</b>", False))
        lines += [(f"\u2022 {html.escape(text)}", True) for text in texts]
    whole = "\n".join(line for line, _ in lines)
    if len(whole) <= room:
        return whole
    total = sum(1 for _, item in lines if item)
    kept = list(lines)
    while kept:
        kept.pop()
        while kept and not kept[-1][1]:
            kept.pop()
        hidden = total - sum(1 for _, item in kept if item)
        tail = f'\u2026dan {hidden} lagi, <a href="{link}">lihat semua</a>'
        text = "\n".join([line for line, _ in kept] + [tail])
        if len(text) <= room:
            return text
    return f'<a href="{link}">Lihat daftar perubahan</a>'
