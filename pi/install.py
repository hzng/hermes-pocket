"""Run as your normal Hermes user. The archive never starts a service."""
import os
from pathlib import Path
import sys
from zipfile import ZipFile

def main():
    if sys.platform != "linux" or os.geteuid() == 0:
        sys.exit("Run as the regular Hermes user on Linux without sudo.")
    home = Path(os.environ.get("HERMES_HOME", "~/.hermes")).expanduser().resolve()
    if not home.is_dir():
        sys.exit("Choose an existing Hermes home using HERMES_HOME.")
    dest = home / "plugins" / "pocketnotes"
    previous = dest / "vault.path"
    from pocketnotes import configured_vault
    configured = configured_vault(home)
    if configured is not None:
        print("Following Hermes OBSIDIAN_VAULT_PATH. Future changes switch the vault for notes and format backups.")
        root = Path(configured).expanduser()
        if not root.is_absolute() or root.resolve() != root:
            sys.exit("Set OBSIDIAN_VAULT_PATH to the real absolute vault folder in your Hermes .env.")
    else:
        suggested = previous.read_text().strip() if previous.is_file() and not previous.is_symlink() else "~/Documents/Obsidian Vault"
        choice = input(f"Fallback vault folder [{suggested}] ").strip() or suggested
        root = Path(choice).expanduser().resolve()
        print("Setting OBSIDIAN_VAULT_PATH in the Hermes .env will override this fallback.")
    if not (root / ".obsidian").is_dir() or (root / ".obsidian").is_symlink() or root == Path("/"):
        sys.exit("Select the vault folder containing .obsidian.")
    skill = home / "skills" / "pocket-optimizer"
    if skill.is_symlink() or skill.parent.is_symlink() or (skill / "SKILL.md").is_symlink():
        sys.exit("Choose a regular Hermes skills folder.")
    if skill.exists() and not (skill / ".pocket-managed").is_file():
        sys.exit("Existing custom pocket-optimizer skill. Rename it before installing.")
    if dest.is_symlink() or dest.parent.is_symlink():
        sys.exit("Choose a regular plugins folder.")
    if dest.exists() and not (dest / "vault.path").is_file():
        sys.exit("A different plugin already exists at the target path.")
    print("Hermes home", home)
    print("Vault", root)
    print("Pocket chat history will sync to", home / "pocket-history", "outside the vault.")
    print("Installs the pocket-optimizer skill and enables a Hermes Pocket folder for drafts and backups.")
    print("Authenticated clients with session control will be able to list, read and edit Markdown here.")
    if input("Type install to continue ").strip() != "install":
        sys.exit("No changes made.")
    dest.mkdir(parents=True, exist_ok=True, mode=0o700)
    with ZipFile(sys.argv[0]) as archive:
        skill.mkdir(parents=True, exist_ok=True, mode=0o700)
        (skill / ".pocket-managed").touch(exist_ok=True)
        temporary = skill / ("SKILL.md." + os.urandom(6).hex())
        with temporary.open("xb") as f:
            f.write(archive.read("pocket-optimizer/SKILL.md"))
        os.replace(temporary, skill / "SKILL.md")
        for name in ("plugin.yaml","history.py","__init__.py","vault.path"):
            data = str(root).encode() if name == "vault.path" else archive.read("pocketnotes/"+name)
            tmp = dest / (name + ".new." + os.urandom(6).hex())
            with tmp.open("xb") as f:
                os.fchmod(f.fileno(), 0o600)
                f.write(data)
            os.replace(tmp, dest/name)
    print("After active work finishes, run the following commands with the same Hermes home.")
    print("hermes plugins enable pocketnotes")
    print("hermes gateway restart")

if __name__ == "__main__":
    main()
