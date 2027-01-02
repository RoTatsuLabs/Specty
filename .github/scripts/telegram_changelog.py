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

SHOWN = ("feat", "fix", "perf")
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


def listed(found: list) -> list:
    """The subjects a person using the app would notice, as written, newest first."""
    lines = [s for s in reversed(found) if (m := SUBJECT.match(s)) and m.group(1) in SHOWN]
    return list(dict.fromkeys(lines))


def render(found: list, room: int, link: str) -> str:
    """The list as a Telegram quote in at most [room] characters, ending in a link when not all of it fits."""

    def quote(lines: list) -> str:
        return "<blockquote>" + "\n".join(html.escape(line) for line in lines) + "</blockquote>"

    lines = listed(found)
    if not lines:
        return quote(["No user-facing changes in this build."])
    text = quote(lines)
    if len(text) <= room:
        return text
    for kept in range(len(lines) - 1, 0, -1):
        tail = f'\u2026and {len(lines) - kept} more, <a href="{link}">see all</a>'
        text = quote(lines[:kept]) + "\n" + tail
        if len(text) <= room:
            return text
    return f'<a href="{link}">See the list of changes</a>'
