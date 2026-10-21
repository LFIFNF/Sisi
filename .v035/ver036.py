from pathlib import Path
p = Path(r"E:\sisi\app\build.gradle.kts")
t = p.read_text(encoding="utf-8")
t = t.replace("versionCode = 50", "versionCode = 51")
t = t.replace('versionName = "0.3.5"', 'versionName = "0.3.6"')
p.write_text(t, encoding="utf-8")
print([line for line in t.splitlines() if "version" in line])
