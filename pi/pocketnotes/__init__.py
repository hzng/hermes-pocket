"""Authenticated Pocket RPCs. No HTTP listener, shell, or model tools."""
import contextlib
import hashlib
import json
import re
import os
from pathlib import Path
import secrets
import shlex
import stat
import threading

_LIMIT = 192 * 1024
_LOCK = threading.Lock()
_CONFIG = Path(__file__).with_name("vault.path")


class Problem(Exception):
    pass


def _safe_entry(path):
    return not path.is_symlink() and not getattr(path, "is_junction", lambda: False)()


def configured_vault(home):
    """Read only Hermes's vault setting. Never evaluate shell syntax or return other keys."""
    value = os.environ.get("OBSIDIAN_VAULT_PATH")
    env = home / ".env"
    if env.is_file():
        for line in env.read_text(encoding="utf-8-sig").splitlines():
            key, sep, raw = line.partition("=")
            if sep and key.strip() in {"OBSIDIAN_VAULT_PATH", "export OBSIDIAN_VAULT_PATH"}:
                raw = raw.strip()
                if raw.startswith(("'", '"')):
                    parts = shlex.split(raw, comments=True)
                    if len(parts) != 1:
                        raise ValueError("Invalid vault setting")
                    value = parts[0]
                else:
                    value = re.split(r"\s+#", raw, maxsplit=1)[0].strip()
    return value


def _vault(params):
    configured = configured_vault(_CONFIG.parents[2])
    value = configured if configured is not None else _CONFIG.read_text(encoding="utf-8").strip()
    root = Path(value).expanduser()
    if (not root.is_absolute() or root == Path(root.anchor) or not _safe_entry(root)
            or root.resolve(strict=True) != root or not (root / ".obsidian").is_dir()
            or not _safe_entry(root / ".obsidian")):
        raise Problem("vault_unavailable")
    stat = root.stat()
    token = hashlib.sha256(f"{root}:{stat.st_dev}:{stat.st_ino}".encode()).hexdigest()
    if params.get("vault_id") and params["vault_id"] != token:
        raise Problem("vault_changed")
    return root, token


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
            root, token = _vault(params)
            op = params.get("op")
            if op == "list":
                names = sorted(_list(root), key=str.casefold)
                offset = params.get("offset", 0)
                if type(offset) is not int or offset < 0:
                    raise Problem("invalid_path")
                return {"vault": root.name, "vault_id": token, "paths": names[offset:offset+200], "more": len(names)>offset+200}
            parts = _parts(params.get("path"))
            with _directory(root, parts[:-1]) as folder:
                path = folder / parts[-1]
                if op == "read":
                    data = _read(path)
                    if data is None:
                        raise Problem("missing")
                    return {"text": data.decode("utf-8"), "version": _version(data), "vault_id": token}
                if op == "save":
                    if len(parts) >= 3 and parts[0] == _FORMAT_DIR and parts[1] in ("Backups", "Drafts"):
                        raise Problem("read_only")
                    return _save(path, params.get("text"), params.get("version"))
                raise Problem("unsupported")
    except Problem as exc:
        return {"error": str(exc)}
    except UnicodeError:
        return {"error": "encoding"}
    except (OSError, ValueError):
        return {"error": "vault_unavailable"}


_FORMAT_DIR = "Hermes Pocket"
_AREAS = ("Instructions", "Drafts", "Backups")


def _ensure_folders(root):
    for parts in [(_FORMAT_DIR,), *((_FORMAT_DIR, area) for area in _AREAS)]:
        with _directory(root, parts[:-1]) as folder:
            try:
                os.mkdir(folder / parts[-1], 0o700)
            except FileExistsError:
                pass
        with _directory(root, parts):
            pass


def _catalog(params):
    digest = params.get("hash")
    if not isinstance(digest, str) or not re.fullmatch("[0-9a-f]{64}", digest):
        raise Problem("invalid_catalog")
    path = _CONFIG.parent / ("catalog-" + digest + ".json")
    data = _read(path)
    if data is not None and _version(data) == digest:
        return {"hash": digest}
    if params.get("op") == "check":
        return {"missing": True}
    body = params.get("catalog")
    if not isinstance(body, str) or len(body) > 16384 or _version(body.encode()) != digest:
        raise Problem("invalid_catalog")
    catalog = json.loads(body)
    if not isinstance(catalog, dict) or catalog.get("schema") != 1:
        raise Problem("invalid_catalog")
    _save(path, body, _version(data))
    return {"hash": digest}


def _sync_folder(root, params):
    area = params.get("area")
    if area not in _AREAS:
        raise Problem("invalid_path")
    with _directory(root, (_FORMAT_DIR, area)) as folder:
        if params.get("op") == "index":
            entries = []
            for item in folder.iterdir():
                if not item.name.endswith(".md"):
                    continue
                try:
                    _parts(item.name)
                    info = item.lstat()
                    if not stat.S_ISREG(info.st_mode) or info.st_nlink != 1:
                        continue
                    row = {"name": item.name, "modified": int(info.st_mtime * 1000)}
                    if area == "Instructions":
                        data = _read(item)
                        if data is None:
                            continue
                        row["version"] = _version(data)
                    entries.append(row)
                except (OSError, Problem):
                    continue
            entries.sort(key=lambda row: (-row["modified"], row["name"]))
            offset = params.get("offset", 0)
            if type(offset) is not int or offset < 0:
                raise Problem("invalid_path")
            return {"items": entries[offset:offset+100], "more": len(entries)>offset+100}
        name = params.get("name")
        if len(_parts(name)) != 1:
            raise Problem("invalid_path")
        path = folder / name
        data = _read(path)
        if params.get("op") == "fetch":
            if data is None:
                raise Problem("missing")
            return {"text": data.decode("utf-8"), "version": _version(data)}
        text = params.get("text")
        if params.get("op") != "store" or not isinstance(text, str):
            raise Problem("unsupported")
        # Immutable revisions. Replaying a write after a lost ack is harmless.
        if data is not None:
            if data == text.encode():
                return {"version": _version(data)}
            if area == "Instructions":
                return {"exists": True, "version": _version(data)}
            raise Problem("conflict")
        return _save(path, text, "")


def formats(params, *, session_id=None, **kwargs):
    if not session_id:
        return {"error": "session_required"}
    try:
        with _LOCK:
            if params.get("op") in ("check", "publish"):
                return _catalog(params)
            root, _ = _vault(params)
            _ensure_folders(root)
            return _sync_folder(root, params)
    except Problem as exc:
        return {"error": str(exc)}
    except (OSError, ValueError, TypeError):
        return {"error": "vault_unavailable"}


def sync_history(params, *, session_id=None, **kwargs):
    if not session_id:
        return {"error": "session_required"}
    from .history import timeline
    return timeline(_CONFIG.parents[2], params)


def _model_efforts(provider, model, mode):
    """Use Hermes's model-specific declarations, never the generic wire vocabulary."""
    from agent import reasoning_effort as reasoning
    try:
        explicit = reasoning.explicit_route_efforts(provider, model)
    except (ImportError, OSError):
        explicit = ()
    if explicit:
        return explicit
    # Inventory omits aggregator supported_efforts from model.options on Hermes 1.0.3.
    if provider in ("nous", "openrouter"):
        from hermes_cli.inventory import _reasoning_catalog_reader
        read = _reasoning_catalog_reader(provider)
        detail = read(model) if read else None
        if not detail or not detail.get("supports_reasoning"):
            return ()
        levels = set(detail.get("supported_efforts") or ())
        if detail.get("mandatory"):
            levels.discard("none")
        elif levels and not (model.startswith("openai/") and "none" not in reasoning.codex_supported_efforts(model)):
            levels.add("none")
        return levels
    if provider == "openai-codex":
        return reasoning.route_supported_efforts(provider, model, mode)
    if provider == "openai" and model.rsplit("/", 1)[-1].startswith(("gpt-5", "gpt-6")):
        return reasoning.codex_supported_efforts(model)
    if provider in ("kimi", "kimi-coding", "moonshot"):
        return reasoning.kimi_supported_efforts(model)
    if provider == "anthropic":
        from agent import anthropic_adapter as adapter
        if adapter._supports_adaptive_thinking(model):
            levels = set(adapter.ADAPTIVE_EFFORT_MAP.values())
            if not adapter._supports_xhigh_effort(model):
                levels.discard("xhigh")
            if adapter._accepts_thinking_disable(model):
                levels.add("none")
            return levels
    from providers import get_provider_profile
    profile = get_provider_profile(provider)
    if profile:
        return profile.supported_reasoning_efforts(model) or ()
    return ()


def efforts(params, *, session_id=None, **kwargs):
    if not session_id:
        return {"error": "session_required"}
    model, provider = params.get("model"), params.get("provider")
    if not all(isinstance(x, str) and 0 < len(x) <= 256 for x in (model, provider)):
        return {"error": "invalid_model"}
    mode = None
    try:
        from tui_gateway import server
        session = server._sessions.get(session_id, {})
        agent = server.session_runtime_view(session.get("agent"))
        if getattr(agent, "model", None) == model and getattr(agent, "provider", None) == provider:
            mode = getattr(agent, "api_mode", None)
    except Exception:
        pass  # Optional runtime metadata differs across Hermes versions.
    try:
        from hermes_constants import VALID_REASONING_EFFORTS
        supported = _model_efforts(provider, model, mode)
        levels = [x for x in ("none", *VALID_REASONING_EFFORTS) if x in supported]
    except Exception:
        levels = []
    return {"model": model, "provider": provider, "reasoning_efforts": levels}


def register(ctx):
    ctx.register_rpc("efforts", efforts)
    ctx.register_rpc("history", sync_history)
    ctx.register_rpc("vault", handle)
    ctx.register_rpc("formats", formats)
