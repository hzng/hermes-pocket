"""Run as your normal Hermes user. The archive never starts a service."""
import os
from pathlib import Path
import shlex
import sys
from zipfile import ZipFile

def main():
    if sys.platform != "linux" or os.geteuid() == 0:
        sys.exit("Run as the regular Hermes user on Linux without sudo.")
    home = Path(os.environ.get("HERMES_HOME", "~/.hermes")).expanduser().resolve()
    if not home.is_dir():
        sys.exit("Choose an existing Hermes home using HERMES_HOME.")
    suggested = os.environ.get("OBSIDIAN_VAULT_PATH", "")
    if not suggested and (home / ".env").is_file():
        for line in (home / ".env").read_text().splitlines():
            key, _, val = line.partition("=")
            if key.strip() in {"OBSIDIAN_VAULT_PATH", "export OBSIDIAN_VAULT_PATH"}:
                suggested = next(iter(shlex.split(val, comments=True)), "")
                break
    suggested = suggested or "~/Documents/Obsidian Vault"
    choice = input(f"Vault folder [{suggested}] ").strip() or suggested
    root = Path(choice).expanduser().resolve(strict=True)
    if not (root / ".obsidian").is_dir() or (root / ".obsidian").is_symlink() or root == Path("/"):
        sys.exit("Select the vault folder containing .obsidian.")
    dest = home / "plugins" / "pocketnotes"
    if dest.is_symlink() or dest.parent.is_symlink():
        sys.exit("Choose a regular plugins folder.")
    if dest.exists() and not (dest / "vault.path").is_file():
        sys.exit("A different plugin already exists at the target path.")
    print("Hermes home", home)
    print("Vault", root)
    print("Authenticated clients with session control will be able to list, read and edit Markdown here.")
    if input("Type install to continue ").strip() != "install":
        sys.exit("No changes made.")
    dest.mkdir(parents=True, exist_ok=True, mode=0o700)
    with ZipFile(sys.argv[0]) as archive:
        for name in ("plugin.yaml","__init__.py","vault.path"):
            data = str(root).encode() if name == "vault.path" else archive.read("pocketnotes/"+name)
            tmp = dest / (name + ".new")
            with tmp.open("xb") as f:
                os.fchmod(f.fileno(), 0o600)
                f.write(data)
            os.replace(tmp, dest/name)
    print("After active work finishes, run the following commands with the same Hermes home.")
    print("hermes plugins enable pocketnotes")
    print("hermes gateway restart")

if __name__ == "__main__":
    main()
