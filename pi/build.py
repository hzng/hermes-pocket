from pathlib import Path
from zipfile import ZipFile
import sys

base = Path(__file__).parent
with ZipFile(sys.argv[1], "w") as archive:
    archive.write(base / "install.py", "__main__.py")
    archive.write(base / "pocket-optimizer" / "SKILL.md", "pocket-optimizer/SKILL.md")
    for name in ("plugin.yaml", "__init__.py", "history.py"):
        archive.write(base / "pocketnotes" / name, "pocketnotes/" + name)
