#!/usr/bin/env python3
"""Нэг командаар шинэ хувилбар гаргана: python tools/bump_version.py 1.0.2 "Тэмдэглэл 1" "Тэмдэглэл 2"
Шинэчилдэг зүйлс: web/index.html (APP_VERSION, CHANGELOG), web/sw.js, web/version.json,
android/app/build.gradle.kts (versionName, versionCode+1), android/app/src/main/assets/index.html (хуулбар)."""
import json, re, shutil, sys
from pathlib import Path

root = Path(__file__).resolve().parent.parent

if len(sys.argv) >= 3 and sys.argv[1] == "--attach-apk":
    # Бүтээсэн APK-г вэбтэй хамт байрлуулж, апп доторх шинэчлэлтэд бүртгэнэ.
    apk = Path(sys.argv[2])
    g = (root / "android/app/build.gradle.kts").read_text(encoding="utf-8")
    name = re.search(r'versionName = "([^"]*)"', g).group(1)
    code = int(re.search(r"versionCode = (\d+)", g).group(1))
    target = root / f"web/anomos-{name}.apk"
    shutil.copy(apk, target)
    vp = root / "web/version.json"
    j = json.loads(vp.read_text(encoding="utf-8"))
    j["apk"], j["apkVersionCode"] = target.name, code
    vp.write_text(json.dumps(j, ensure_ascii=False, indent=1), encoding="utf-8")
    print(f"APK бүртгэгдлээ: {target.name} (versionCode {code}). web/ хавтсыг дахин байршуулна уу.")
    sys.exit(0)

if len(sys.argv) < 2 or not re.fullmatch(r"\d+\.\d+\.\d+", sys.argv[1]):
    sys.exit("Хэрэглээ: python tools/bump_version.py X.Y.Z [тэмдэглэл ...]  эсвэл  --attach-apk путь/app.apk")
ver, notes = sys.argv[1], sys.argv[2:] or ["Сайжруулалт"]

def edit(path, fn):
    p = root / path
    s = p.read_text(encoding="utf-8")
    n = fn(s)
    if n == s:
        sys.exit(f"Өөрчлөлт хийгдсэнгүй: {path}")
    p.write_text(n, encoding="utf-8")

def idx(s):
    s = re.sub(r"const APP_VERSION='[^']*'", f"const APP_VERSION='{ver}'", s, count=1)
    entry = "['" + ver + "'," + json.dumps(notes, ensure_ascii=False) + "],"
    return s.replace("const CHANGELOG=[", "const CHANGELOG=[" + entry, 1)

edit("web/index.html", idx)
edit("web/sw.js", lambda s: re.sub(r"const V='anomos-[^']*'", f"const V='anomos-{ver}'", s, count=1))
vj = root / "web/version.json"
old = json.loads(vj.read_text(encoding="utf-8")) if vj.exists() else {}
new = {"version": ver, "notes": notes}
for k in ("apk", "apkVersionCode"):   # өмнөх APK-ийн мэдээллийг хадгална
    if k in old:
        new[k] = old[k]
vj.write_text(json.dumps(new, ensure_ascii=False, indent=1), encoding="utf-8")
def gradle(s):
    s = re.sub(r'versionName = "[^"]*"', f'versionName = "{ver}"', s, count=1)
    return re.sub(r"versionCode = (\d+)", lambda m: f"versionCode = {int(m.group(1)) + 1}", s, count=1)
edit("android/app/build.gradle.kts", gradle)
shutil.copy(root / "web/index.html", root / "android/app/src/main/assets/index.html")
print(f"Хувилбар {ver} бэлэн боллоо. web/ хавтсыг хостинг дээр дахин байршуулна уу.")
