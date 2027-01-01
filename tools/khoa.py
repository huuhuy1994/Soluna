"""Đọc khóa ký từ secret KHOA_KY (một dòng JSON) và ghi ra tệp tạm của máy dựng. Không in giá trị nào ra log.

JSON gồm: ks (tệp khóa, base64), pass, alias; có thể thêm old và oldpass khi chuyển từ khóa cũ sang khóa mới.
"""
import base64, json, os, pathlib, shlex, sys

raw = os.environ.get("KHOA_KY", "").strip()
if not raw:
    sys.exit(0)
try:
    k = json.loads(raw)
    files = {"KHOA_TEP": base64.b64decode(k["ks"], validate=True)}
    if k.get("old"):
        files["KHOA_CU_TEP"] = base64.b64decode(k["old"], validate=True)
    text = {"KHOA_MAT_KHAU": k["pass"], "KHOA_TEN": k.get("alias", "")}
    if k.get("oldpass"):
        text["KHOA_CU_MAT_KHAU"] = k["oldpass"]
except Exception as e:
    print(f"::error::Secret KHOA_KY không đúng định dạng ({type(e).__name__}). Sao chép lại nguyên dòng rồi lưu lại.")
    sys.exit(1)
for v in [k["ks"], k.get("old")] + [text["KHOA_MAT_KHAU"], text.get("KHOA_CU_MAT_KHAU")]:
    if v and len(v) > 8:
        print(f"::add-mask::{v}")
tmp = pathlib.Path(os.environ.get("RUNNER_TEMP", "/tmp"))
os.umask(0o077)
lines = []
for name, data in files.items():
    (tmp / name.lower()).write_bytes(data)
    lines.append(f"export {name}={shlex.quote(str(tmp / name.lower()))}")
lines += [f"export {n}={shlex.quote(v)}" for n, v in text.items()]
(tmp / "khoa.env").write_text("\n".join(lines) + "\n")
print("Đã đọc khóa ký từ Secrets.")
