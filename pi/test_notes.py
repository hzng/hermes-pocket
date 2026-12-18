import os
import tempfile
import unittest
import json
import hashlib
import uuid
from unittest.mock import patch
from types import SimpleNamespace
from pathlib import Path
import pocketnotes as plugin


class HistoryTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.home = Path(self.temp.name).resolve()
        self.stream = str(uuid.uuid4())
        plugin._CONFIG = self.home / "plugins/pocketnotes/vault.path"
        self.raw = [json.dumps(dict(id=str(i), phase="Done", question="Travel 🗺", answer=str(i)),
                               ensure_ascii=False) for i in range(65)]

    def call(self, op, **args):
        return plugin.sync_history(dict(op=op, stream=self.stream, **args), session_id="chat")

    def test_no_duplicate_after_dropped_ack(self):
        for i in range(0, 65, 20):
            batch = self.raw[i:i+20]
            receipt = self.call("append", start=i+1, rows=batch)
            self.assertEqual(receipt["hashes"], [hashlib.sha256(b.encode()).hexdigest() for b in batch])
            self.assertEqual(receipt, self.call("append", start=i+1, rows=batch))
            self.assertEqual(receipt, self.call("verify", start=i+1, count=len(batch)))
        self.assertEqual(self.call("check"), {"schema": 1, "last": 65})
        self.assertFalse((self.home / "plugins").exists())
        self.assertEqual(self.call("older", anchor="64")["rows"], self.raw[44:64])
        self.assertEqual(self.call("older", anchor="20", inclusive=True)["rows"], self.raw[1:21])
        self.assertEqual(self.call("older", anchor="1")["rows"], self.raw[:1])
        self.assertFalse(self.call("older", anchor="1")["more"])
        self.stream = str(uuid.uuid4())
        self.assertEqual(self.call("check")["last"], 0)

    def test_reject_conflicts_gaps_and_partial_writes(self):
        self.call("append", start=1, rows=self.raw[:2])
        for start, rows in [(2, self.raw[2:3]), (4, self.raw[3:4]), (3, self.raw[2:4]+self.raw[:1]),
                            (3, self.raw[2:4]+['{"id":"x","phase":"Sending"}'])]:
            self.assertIn("error", self.call("append", start=start, rows=rows))
            self.assertEqual(self.call("check")["last"], 2)
        self.assertIn("error", self.call("older", anchor="missing"))

    def test_private_paths_and_session(self):
        self.assertIn("error", plugin.sync_history({"op": "check", "stream": self.stream}))
        original = self.stream
        self.stream = "../vault"
        self.assertIn("error", self.call("check"))
        self.stream = original
        (self.home / "pocket-history").symlink_to(self.home, target_is_directory=True)
        self.assertIn("error", self.call("check"))
        self.assertFalse((self.home / (self.stream + ".sqlite3")).exists())


class NotesTest(unittest.TestCase):
    def test_efforts_from_hermes_not_a_fixed_ladder(self):
        self.assertEqual("session_required", plugin.efforts({})["error"])
        reasoning = SimpleNamespace(explicit_route_efforts=lambda provider, model: (),
            route_supported_efforts=lambda p, m, mode: ("low", "max") if m == "first" else ("high",))
        with patch.dict("sys.modules", {
                "hermes_constants": SimpleNamespace(VALID_REASONING_EFFORTS=("low", "medium", "high", "max")),
                "agent": SimpleNamespace(reasoning_effort=reasoning)}):
            def options(name):
                return plugin.efforts({"provider": "openai-codex", "model": name},session_id="s")["reasoning_efforts"]
            self.assertEqual(["low","max"], options("first"))
            self.assertEqual(["high"], options("second"))
            inventory = SimpleNamespace(_reasoning_catalog_reader=lambda _: lambda m: dict(
                supports_reasoning=True, supported_efforts=["max","low","none"], mandatory=True))
            with patch.dict("sys.modules", {"hermes_cli.inventory":inventory}):
                for route in ("nous","openrouter"):
                    actual=plugin.efforts({"provider":route, "model":"example"},session_id="s")
                    self.assertEqual(["low","max"],actual["reasoning_efforts"])
            reasoning.explicit_route_efforts=lambda p,m: ("medium",)
            self.assertEqual(["medium"], options("first"))

    def test_follow_hermes_vault_and_reject_stale_writes(self):
        env = plugin._CONFIG.parents[2] / ".env"
        other = self.root.parent / "New vault"
        (other / ".obsidian").mkdir(parents=True)
        (other / "Japan").mkdir()
        note = other / "Japan/Kyoto.md"
        note.write_bytes(b"Plan")
        first = self.call("read")
        env.write_text(f'export OBSIDIAN_VAULT_PATH="{other.as_posix()}" # new\nOTHER=private\n')
        listing = self.call()
        self.assertEqual(other.name, listing["vault"])
        self.assertNotIn(str(other),str(listing))
        self.assertNotEqual(first["vault_id"],listing["vault_id"])
        self.assertEqual("vault_changed", self.call("save",version=first["version"],text="stale",
            vault_id=first["vault_id"])["error"])
        self.assertEqual(b"Plan",note.read_bytes())
        self.assertIn("items", plugin.formats(dict(op="index",area="Instructions"),session_id="sid"))
        self.assertTrue((other / "Hermes Pocket/Instructions").is_dir())
        env.write_text(f"OBSIDIAN_VAULT_PATH={other.as_posix()}\n")
        self.assertEqual(other.name,self.call()["vault"])
        env.write_text("OBSIDIAN_VAULT_PATH=/invalid-folder\n")
        self.assertEqual("vault_unavailable", self.call()["error"])
        self.assertEqual("vault_unavailable",plugin.formats(dict(op="index",area="Instructions"),session_id="sid")["error"])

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
        env = patch.dict(os.environ)
        env.start()
        self.addCleanup(env.stop)
        os.environ.pop("OBSIDIAN_VAULT_PATH",None)
        self.addCleanup(temp.cleanup)
        base = Path(temp.name).resolve()
        self.root = base / "Trip notes"
        self.root.mkdir()
        (self.root / ".obsidian").mkdir()
        self.outside = base / "secret.md"
        self.outside.write_text("Private")
        plugin._CONFIG = base / "plugins/pocketnotes/vault.path"
        plugin._CONFIG.parent.mkdir(parents=True)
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
