import importlib.util
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
import sys
import json

spec = importlib.util.spec_from_file_location("watch", Path(__file__).with_name("protocol-watch.py"))
watch = importlib.util.module_from_spec(spec)
spec.loader.exec_module(watch)

class WatchTests(unittest.TestCase):
    def test_bedrock_ignores_preview(self):
        with patch.object(watch, "get", return_value={"articles":[
            {"title":"Minecraft Bedrock Edition 26.70 Changelog"},
            {"title":"Minecraft Bedrock Edition 26.80 Preview"},
            {"title":"Minecraft Bedrock Edition 26.63 Hotfix"},
            {"title":"Minecraft Java Edition 26.90"}
        ]}):
            self.assertEqual(watch.bedrock(), "26.70")
    def test_schema_order(self):
        with patch.object(watch, "get", return_value=[
            {"tag_name":"v1.26.9","draft":False},
            {"tag_name":"v1.26.70","draft":False},
            {"tag_name":"v1.26.90-preview.1","draft":False},
            {"tag_name":"v1.26.80","draft":True}
        ]):
            self.assertEqual(watch.docs(), "v1.26.70")
    def test_failed_source_keeps_prior_and_marks_unknown(self):
        with tempfile.TemporaryDirectory() as tmp:
            p=Path(tmp);old=p/"old.json";out=p/"new.json"
            old.write_text(json.dumps({"sources":{"java":{"value":"26.2","ok":True}}}))
            with patch.object(sys,"argv",["watch",str(old),str(p/"missing.json"),str(out)]), patch.object(watch,"get",side_effect=OSError("offline")):
                watch.main()
            data=json.loads(out.read_text())
            self.assertEqual(data["sources"]["java"],{"value":"26.2","ok":False})
            self.assertEqual(data["packet_scan"],"inconclusivo")
if __name__ == "__main__":
    unittest.main()
