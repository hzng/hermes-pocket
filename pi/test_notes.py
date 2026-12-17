import os
import tempfile
import unittest
from pathlib import Path
import pocketnotes as plugin


class NotesTest(unittest.TestCase):
    def test_catalog_identity(self):
        import hashlib
        text = '{"schema":1,"fields":["title"]}'
        digest = hashlib.sha256(text.encode()).hexdigest()
        params = dict(op="publish", hash=digest, catalog=text)
        self.assertEqual(plugin.formats(params)["error"], "session_required")
        self.assertIn("error", plugin.formats(dict(params, catalog="other"), session_id="s"))
        for op in ("publish", "publish", "check"):
            self.assertEqual(plugin.formats(dict(params, op=op), session_id="s"), {"hash": digest})

    def test_immutable_backup_and_edit_detection(self):
        def rpc(**args):
            return plugin.formats(args, session_id="s")
        for area in ("Instructions", "Drafts", "Backups"):
            request = dict(area=area, op="store", name="places.md", text="One")
            first = rpc(**request)
            self.assertIn("version", first)
            self.assertEqual(first, rpc(**request))
            request["text"] = "Two"
            self.assertTrue("error" in rpc(**request) or "exists" in rpc(**request))
            self.assertEqual(rpc(area=area, op="fetch", name="places.md")["text"], "One")
            self.assertIn("error", rpc(area=area, op="fetch", name="../secret.md"))
            if area != "Instructions":
                result = self.call("save", "Hermes Pocket/" + area + "/places.md",
                                   text="Replaced", version=first["version"])
                self.assertEqual(result["error"], "read_only")
        (self.root / "Hermes Pocket/Instructions/places.md").write_text("Edit")
        self.assertNotEqual(first["version"], rpc(area="Instructions", op="index")["items"][0]["version"])

    def test_linked_folder_blocked(self):
        (self.root / "Hermes Pocket").symlink_to(self.root.parent, target_is_directory=True)
        self.assertIn("error", plugin.formats(dict(op="index",area="Backups"),session_id="s"))
        self.assertFalse((self.root.parent / "Backups").exists())

    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        base = Path(temp.name).resolve()
        self.root = base / "Trip notes"
        self.root.mkdir()
        (self.root / ".obsidian").mkdir()
        self.outside = base / "secret.md"
        self.outside.write_text("Private")
        plugin._CONFIG = base / "vault.path"
        plugin._CONFIG.write_text(str(self.root))
        (self.root / "Japan").mkdir()
        (self.root / "Japan/Kyoto.md").write_bytes(b"Plan")
        (self.root / ".obsidian/config.md").write_text("Private")

    def call(self, op="list", path="Japan/Kyoto.md", **params):
        return plugin.handle(dict(op=op,path=path,**params), session_id="sid")

    def test_markdown_only(self):
        self.assertEqual(["Japan/Kyoto.md"],self.call()["paths"])
        self.assertIn("error",plugin.handle({"op":"list"}))
        for path in ["../secret.md","a/../secret.md","/secret.md","a\\b.md",".obsidian/config.md","config.json",str(self.outside)]:
            self.assertIn("error", self.call("read",path))
            self.assertIn("error", self.call("save",path,text="bad",version=""))
        self.assertEqual("Private",self.outside.read_text())

    def test_edit_conflict(self):
        rev = self.call("read")["version"]
        self.assertIn("version", self.call("save",text="New 🥢",version=rev))
        self.assertEqual("conflict",self.call("save",text="old",version=rev)["error"])
        self.assertEqual("New 🥢",self.call("read")["text"])
        rev = self.call("read")["version"]
        (self.root / "Japan/Kyoto.md").write_text("External edit")
        self.assertEqual("conflict",self.call("save",text="mine",version=rev)["error"])
        self.assertEqual("External edit",self.call("read")["text"])

    def test_create_no_replace(self):
        self.assertIn("version",self.call("save","Draft.md",text="original",version=""))
        self.assertEqual("conflict",self.call("save","Draft.md",text="oops",version="")["error"])
        self.assertEqual("original",self.call("read","Draft.md")["text"])
        self.assertEqual("missing_version", self.call("save",text="blank")["error"])
        self.assertEqual("too_large",self.call("save","Huge.md",text="x"*200000,version="")["error"])

    def test_hardlink(self):
        os.link(self.outside,self.root/"linked.md")
        self.assertIn("error",self.call("read","linked.md"))
        self.assertNotIn("linked.md",self.call()["paths"])

    def test_symlinks(self):
        try:
            (self.root / "link.md").symlink_to(self.outside)
            (self.root / "parent").symlink_to(self.root.parent,target_is_directory=True)
        except OSError as exc:
            self.skipTest(str(exc))
        self.assertEqual(["Japan/Kyoto.md"],self.call()["paths"])
        for name in ("link.md","parent/secret.md"):
            self.assertIn("error",self.call("read",name))
            self.assertIn("error",self.call("save",name,text="bad",version=""))

if __name__ == "__main__":
    unittest.main()
