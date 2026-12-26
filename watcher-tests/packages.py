from pathlib import Path
import xml.etree.ElementTree as ET
from zipfile import ZipFile
from io import BytesIO

root = Path("app/src/main")
android = "{http://schemas.android.com/apk/res/android}"
tools = "{http://schemas.android.com/tools}"
doc = ET.parse(root / "AndroidManifest.xml")
permissions = {p.get(android+"name") for p in doc.findall("uses-permission") if p.get(tools+"node") != "remove"}
for name in ["INTERNET","READ_SMS","SEND_SMS","RECEIVE_SMS","READ_CALL_LOG","QUERY_ALL_PACKAGES"]:
    assert "android.permission."+name not in permissions, name
assert len([c for c in doc.iter("category") if c.get(android+"name")=="android.intent.category.LAUNCHER"]) == 1
for name in ["DigitalPro","TitaniumMinimal","TacticalOLED","SportGT"]:
    with ZipFile(root / "assets" / (name+".hwt")) as z:
        assert z.testzip() is None
        assert ET.fromstring(z.read("description.xml")).findtext("screen") == "HWHD09"
        assert z.read("preview/cover.jpg").startswith(b"\xff\xd8")
        with ZipFile(BytesIO(z.read("com.huawei.watchface"))) as inner:
            assert inner.testzip() is None and len(inner.read("watchface.bin")) > 16
print("Provjereni filtri, manifest i četiri paketa HWT.")
