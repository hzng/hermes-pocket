"""A private, append-only Pocket timeline outside both the vault and Hermes sessions."""
import contextlib
import hashlib
import json
import os
from pathlib import Path
import re
import sqlite3
import stat

MAX_BODY = 1536 * 1024
PAGE_BYTES = 192 * 1024
BATCH = 20


def _check(ok):
    if not ok:
        raise ValueError("invalid history")


def _digest(text):
    return hashlib.sha256(text.encode("utf-8")).hexdigest()


def _connect(home, stream):
    _check(isinstance(stream, str) and re.fullmatch(r"[0-9a-f-]{36}", stream))
    folder = home / "pocket-history"
    folder.mkdir(mode=0o700, exist_ok=True)
    info = folder.lstat()
    _check(stat.S_ISDIR(info.st_mode) and info.st_uid == os.geteuid() and not info.st_mode & 0o077)
    path = folder / (stream + ".sqlite3")
    fd = os.open(path, os.O_CREAT | os.O_RDWR | os.O_NOFOLLOW | os.O_NONBLOCK, 0o600)
    try:
        info = os.fstat(fd)
        _check(stat.S_ISREG(info.st_mode) and info.st_nlink == 1 and info.st_uid == os.geteuid()
               and not info.st_mode & 0o077)
    finally:
        os.close(fd)
    return sqlite3.connect(path, timeout=5)


def _receipt(db, start, count):
    entries = []
    for pos, body in db.execute("SELECT pos,body FROM turns WHERE pos>=? ORDER BY pos LIMIT ?", (start, count)):
        _check(pos == start + len(entries))
        entries.append(_digest(body))
    _check(len(entries) == count)
    return {"start": start, "hashes": entries}


def _append(db, start, rows):
    _check(isinstance(rows, list) and 0 < len(rows) <= BATCH)
    with db:
        db.execute("BEGIN IMMEDIATE")
        last = db.execute("SELECT COALESCE(max(pos),0) FROM turns").fetchone()[0]
        _check(start <= last + 1)
        for pos, raw in enumerate(rows, start):
            _check(isinstance(raw, str) and len(raw.encode()) <= MAX_BODY)
            turn = json.loads(raw)
            _check(isinstance(turn, dict) and turn.get("phase") in ("Done", "Failed", "SetAside"))
            key = turn.get("id")
            _check(isinstance(key, str) and 0 < len(key) <= 256)
            if pos <= last:
                _check(db.execute("SELECT body FROM turns WHERE pos=?", (pos,)).fetchone() == (raw,))
            else:
                db.execute("INSERT INTO turns VALUES(?,?,?)", (pos, key, raw))
    # Commit first. Re-read the bytes after the transaction for Android to verify.
    return _receipt(db, start, len(rows))


def _older(db, key, inclusive):
    _check(isinstance(key, str) and isinstance(inclusive, bool))
    row = db.execute("SELECT pos FROM turns WHERE id=?", (key,)).fetchone()
    _check(row)
    end = row[0] if inclusive else row[0] - 1
    page, size = [], 0
    for pos, raw in db.execute("SELECT pos,body FROM turns WHERE pos<=? ORDER BY pos DESC LIMIT ?",
                               (end, BATCH)):
        _check(pos == end - len(page))
        size += len(raw.encode())
        if page and size > PAGE_BYTES:
            break
        page.append(raw)
    _check(page or end == 0)
    return {"anchor": key, "rows": list(reversed(page)), "more": end > len(page)}


def timeline(home, params):
    try:
        op = params.get("op")
        with contextlib.closing(_connect(home, params.get("stream"))) as db:
            db.execute("PRAGMA synchronous=FULL")
            db.execute("CREATE TABLE IF NOT EXISTS turns(pos INTEGER PRIMARY KEY, id TEXT UNIQUE, body TEXT NOT NULL)")
            if op == "older":
                return _older(db, params.get("anchor"), params.get("inclusive", False))
            if op == "check":
                last = db.execute("SELECT COALESCE(max(pos),0) FROM turns").fetchone()[0]
                return {"schema": 1, "last": last}
            start = params.get("start")
            _check(type(start) is int and start > 0)
            if op == "append":
                return _append(db, start, params.get("rows"))
            if op == "verify":
                count = params.get("count")
                _check(type(count) is int and 0 < count <= BATCH)
                return _receipt(db, start, count)
            return {"error": "unsupported"}
    except (sqlite3.Error, OSError, TypeError, ValueError, OverflowError, RecursionError):
        return {"error": "history_conflict_or_unavailable"}
