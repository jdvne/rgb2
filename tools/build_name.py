#!/usr/bin/env python3
"""Writes <dir>/build.json, the name of this dev build, for the playtest mod (stdlib only).

    build_name.py DIR [NAME]    NAME defaults to the git branch, plus the folder's name in a git worktree
"""
import datetime, json, subprocess, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def git(*args):
    r = subprocess.run(["git", *args], cwd=ROOT, capture_output=True, text=True)
    return r.stdout.strip() if r.returncode == 0 else ""


def main(out, name=""):
    commit, branch = git("rev-parse", "--short", "HEAD"), git("branch", "--show-current")
    worktree = ROOT.name if (ROOT / ".git").is_file() else ""  # a worktree's .git is a file
    where = " / ".join(p for p in (worktree, branch) if p) or commit or ROOT.name
    edits = " + uncommitted changes" if git("status", "--porcelain") else ""
    built = datetime.datetime.now().strftime("%b %-d %H:%M")
    name = name.strip() or where
    detail = ", ".join(p for p in (where if name != where else "", f"{commit}{edits}" if commit else "", built) if p)
    path = Path(out) / "build.json"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps({"name": name, "detail": detail}, indent=1))
    print(f"Build: {name} ({detail})")


if __name__ == "__main__":
    main(*sys.argv[1:])
