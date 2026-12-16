"""One authenticated RPC for Pocket. No HTTP listener, shell, or model tools."""
import contextlib
import hashlib
import os
from pathlib import Path
import secrets
import stat
import threading

_LIMIT = 192 * 1024
_LOCK = threading.Lock()
_CONFIG = Path(__file__).with_name("vault.path")


class Problem(Exception):
    pass


def _safe_entry(path):
    return not path.is_symlink() and not getattr(path, "is_junction", lambda: False)()


def _parts(name):
    if not isinstance(name, str) or not name.lower().endswith(".md") or len(name) > 768:
        raise Problem("invalid_path")
    parts = name.split("/")
    if len(parts) > 32 or any(not p or p.startswith(".") or p != p.strip() or
                              p.endswith(".") or "\\" in p or ":" in p or
                              any(ord(c) < 32 for c in p) for p in parts):
        raise Problem("invalid_path")
    return parts


@contextlib.contextmanager
def _directory(root, parts):
    # Pin every ancestor on the Pi, including during a concurrent rename.
    if os.name == "posix":
        flags = os.O_RDONLY | os.O_DIRECTORY | os.O_NOFOLLOW
        with contextlib.ExitStack() as stack:
            fd = os.open(root, flags)
            stack.callback(os.close, fd)
            for part in parts:
                fd = os.open(part, flags, dir_fd=fd)
                stack.callback(os.close, fd)
            yield Path("/proc/self/fd") / str(fd)
    else:
        path = root
        for part in parts:
            path /= part
            if not _safe_entry(path) or not path.resolve(strict=True).is_relative_to(root):
                raise Problem("invalid_path")
        yield path


def _list(root, folder=()):
    with _directory(root, folder) as base:
        with os.scandir(base) as entries:
            for item in entries:
                if item.name.startswith(".") or not _safe_entry(Path(item.path)):
                    continue
                relative = (*folder, item.name)
                if item.is_dir(follow_symlinks=False) and len(relative) < 32:
                    try:
                        yield from _list(root, relative)
                    except (OSError, Problem):
                        continue
                elif item.name.lower().endswith(".md") and item.is_file(follow_symlinks=False):
                    name = "/".join(relative)
                    try:
                        _parts(name)
                        if os.stat(item.path,follow_symlinks=False).st_nlink == 1:
                            yield name
                    except (OSError, Problem):
                        continue


def _read(path):
    if not _safe_entry(path):
        raise Problem("invalid_path")
    try:
        fd = os.open(path, os.O_RDONLY | getattr(os, "O_NOFOLLOW", 0) |
                     getattr(os, "O_NONBLOCK", 0) | getattr(os, "O_BINARY", 0))
    except FileNotFoundError:
        return None
    with os.fdopen(fd, "rb") as f:
        info = os.fstat(fd)
        if not stat.S_ISREG(info.st_mode) or info.st_nlink != 1:
            raise Problem("invalid_path")
        data = f.read(_LIMIT + 1)
        if len(data) > _LIMIT:
            raise Problem("too_large")
        return data


def _version(data):
    return hashlib.sha256(data).hexdigest() if data is not None else ""


def _save(path, text, expected):
    if not isinstance(text, str) or not isinstance(expected, str):
        raise Problem("missing_version")
    data = text.encode("utf-8")
    if len(data) > _LIMIT:
        raise Problem("too_large")
    if _version(_read(path)) != expected:
        raise Problem("conflict")
    tmp = path.with_name(".pocket-" + secrets.token_hex(16))
    fd = os.open(tmp, os.O_WRONLY | os.O_CREAT | os.O_EXCL | getattr(os, "O_BINARY", 0), 0o600)
    try:
        with os.fdopen(fd, "wb") as f:
            f.write(data)
            f.flush()
            os.fsync(f.fileno())
        if expected:
            if _version(_read(path)) != expected:
                raise Problem("conflict")
            os.replace(tmp, path)
        else:
            # Create only. Never replace a file created since the list was loaded.
            try:
                os.link(tmp, path)
            except FileExistsError:
                raise Problem("conflict")
    finally:
        tmp.unlink(missing_ok=True)
    return {"version": _version(data)}


def handle(params, *, session_id=None, **kwargs):
    if not session_id:
        return {"error": "session_required"}
    try:
        with _LOCK:
            root = Path(_CONFIG.read_text(encoding="utf-8").strip())
            if (not root.is_absolute() or not _safe_entry(root) or root.resolve(strict=True) != root
                    or not (root / ".obsidian").is_dir() or not _safe_entry(root / ".obsidian")):
                raise Problem("vault_unavailable")
            op = params.get("op")
            if op == "list":
                names = sorted(_list(root), key=str.casefold)
                offset = params.get("offset", 0)
                if type(offset) is not int or offset < 0:
                    raise Problem("invalid_path")
                return {"vault": root.name, "paths": names[offset:offset+200], "more": len(names)>offset+200}
            parts = _parts(params.get("path"))
            with _directory(root, parts[:-1]) as folder:
                path = folder / parts[-1]
                if op == "read":
                    data = _read(path)
                    if data is None:
                        raise Problem("missing")
                    return {"text": data.decode("utf-8"), "version": _version(data)}
                if op == "save":
                    return _save(path, params.get("text"), params.get("version"))
                raise Problem("unsupported")
    except Problem as exc:
        return {"error": str(exc)}
    except UnicodeError:
        return {"error": "encoding"}
    except (OSError, ValueError):
        return {"error": "vault_unavailable"}


def register(ctx):
    ctx.register_rpc("vault", handle)
