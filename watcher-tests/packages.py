from pathlib import Path
import xml.etree.ElementTree as ET
from zipfile import ZipFile
from io import BytesIO

root = Path("app/src/main")
android = "{http://schemas.android.com/apk/res/android}"
tools = "{http://schemas.android.com/tools}"
doc = ET.parse(root / "AndroidManifest.xml")
permissions = {p.get(android+"name") for p in doc.findall("uses-permission") if p.get(tools+"node") != "remove"}
for name in ["INTERNET","READ_SMS","SEND_SMS","RECEIVE_SMS","WRITE_CALL_LOG","QUERY_ALL_PACKAGES"]:
    assert "android.permission."+name not in permissions, name
assert len([c for c in doc.find("application").iter("category") if c.get(android+"name")=="android.intent.category.LAUNCHER"]) == 1
for name in ["DigitalPro","TitaniumMinimal","TacticalOLED","SportGT"]:
    with ZipFile(root / "assets" / (name+".hwt")) as z:
        assert z.testzip() is None
        assert ET.fromstring(z.read("description.xml")).findtext("screen") == "HWHD09"
        assert z.read("preview/cover.jpg").startswith(b"\xff\xd8")
        with ZipFile(BytesIO(z.read("com.huawei.watchface"))) as inner:
            assert inner.testzip() is None and len(inner.read("watchface.bin")) > 16
print("Provjereni filtri, manifest i četiri paketa HWT.")

declared = {n.get(android+"name"): n for n in doc.findall("uses-permission")}
for loc in ("ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION"):
    assert declared["android.permission."+loc].get(android+"maxSdkVersion") == "30"
assert declared["android.permission.BLUETOOTH_SCAN"].get(android+"usesPermissionFlags") == "neverForLocation"
assert "android.permission.BLUETOOTH_CONNECT" in permissions
discovery = (root / "java/nodomain/freeyourgadget/gadgetbridge/activities/discovery/DiscoveryRequirements.kt").read_text()
assert "needsLocation = Build.VERSION.SDK_INT < Build.VERSION_CODES.S" in discovery
modern = discovery.split("if (needsLocation) {",1)[1].split("} else {",1)[1].split("}",1)[0]
assert "LOCATION" not in modern and "BLUETOOTH_SCAN" in modern and "BLUETOOTH_CONNECT" in modern
assert "if (needsLocation) {\n            val locationManager" in discovery
print("Discovery permission and location checks match manifest on API 31+.")

java = root / "java"
helper = (java / "nodomain/freeyourgadget/gadgetbridge/util/PermissionsUtils.java").read_text()
home = (java / "io/github/asxcro/watcher/Home.java").read_text()
wizard = helper.split("getRequiredPermissionsList(Activity activity)",1)[1].split("return permissionsList;",1)[0]
assert "CUSTOM_PERM_NOTIFICATION_LISTENER" in wizard
assert "CUSTOM_PERM_DISPLAY_OVER" not in wizard
assert "android.permission.SYSTEM_ALERT_WINDOW" not in permissions
assert "ACTION_MANAGE_OVERLAY_PERMISSION" not in helper + home
assert "ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS" not in helper + home
assert "Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS" in helper
assert "PermissionsUtils.openNotificationAccess(this)" in home
assert "openNotificationAccess(activity);" in helper
assert any(service.get(android+"permission") == "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"
           and service.get(android+"name","").endswith(".externalevents.NotificationListener")
           for service in doc.iter("service"))
print("Watcher notification access routes verified.")

assert "android.permission.READ_CALL_LOG" in permissions
assert "CallLog.Calls" not in (java / "io/github/asxcro/watcher/CallerIdentity.java").read_text()

assert 'ControlCenterv2' not in home and 'watcher.RECONNECT' not in home
assert 'WatcherCore.drive(this,d,true)' in home
assert 'GBApplication.deviceService(d).connect()' in (java / "io/github/asxcro/watcher/WatcherCore.java").read_text()
