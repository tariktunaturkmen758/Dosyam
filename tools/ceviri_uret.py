"""tools/ceviri/<dil>.txt çevirilerinden values-<dil>/strings.xml üretir ve denetler.

Çalıştır: python -X utf8 tools/ceviri_uret.py   (depo kökünden)
Biçim: her satır "anahtar|metin"; çoğullar "anahtar#one|...", "anahtar#other|..." (Rusçada few/many de).
Metinde yeni satır için \\n yazılır; kaçış (', ", &) araç tarafından yapılır.
Kaynak: values/strings.xml (İngilizce). Eksik anahtar, fazla anahtar ve %1$s gibi biçim parçalarının uyuşmazlığı hata sayılır.
"""
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
FOLDERS = {"es": "values-es", "pt": "values-pt", "ru": "values-ru", "hi": "values-hi", "id": "values-in", "zh": "values-b+zh+Hans"}
# Dilin gerektirdiği çoğul biçimleri (CLDR, tam sayılar için).
PLURAL_FORMS = {"es": {"one", "other"}, "pt": {"one", "other"}, "ru": {"one", "few", "many", "other"},
                "hi": {"one", "other"}, "id": {"other"}, "zh": {"other"}}
FMT = re.compile(r"%(?:\d+\$)?[-0-9]*[sdf]|%%")


def unescape(s: str) -> str:
    return s.replace("\\'", "'").replace('\\"', '"').replace("\\n", "\n").replace("\\@", "@").replace("\\?", "?")


def escape(s: str) -> str:
    s = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    s = s.replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"').replace("\n", "\\n")
    return "\\" + s if s.startswith(("@", "?")) else s


def source():
    strings, plurals = {}, {}
    for e in ET.parse(RES / "values/strings.xml").getroot():
        if e.get("translatable") == "false":
            continue
        if e.tag == "string":
            strings[e.get("name")] = unescape(e.text or "")
        elif e.tag == "plurals":
            plurals[e.get("name")] = {i.get("quantity"): unescape(i.text or "") for i in e}
    return strings, plurals


def tokens(s: str):
    return sorted(t for t in FMT.findall(s) if t != "%%")


def main():
    strings, plurals = source()
    errors = 0
    for lang, folder in FOLDERS.items():
        src = ROOT / f"tools/ceviri/{lang}.txt"
        if not src.exists():
            print(f"{lang}: çeviri dosyası yok, atlandı")
            continue
        tr_s, tr_p = {}, {}
        for n, line in enumerate(src.read_text(encoding="utf-8").splitlines(), 1):
            if not line.strip() or line.startswith("#"):
                continue
            key, _, text = line.partition("|")
            text = text.replace("\\n", "\n")
            if "#" in key:
                k, q = key.split("#", 1)
                tr_p.setdefault(k, {})[q] = text
            else:
                tr_s[key] = text
        problems = []
        problems += [f"eksik: {k}" for k in strings if k not in tr_s]
        problems += [f"fazla: {k}" for k in tr_s if k not in strings]
        problems += [f"eksik çoğul: {k}" for k in plurals if k not in tr_p]
        problems += [f"fazla çoğul: {k}" for k in tr_p if k not in plurals]
        # Android metnin başındaki/sonundaki boşluğu siler: boşluk gerekiyorsa kodda eklenmeli.
        problems += [f"baş/son boşluk: {k}" for k, v in {**tr_s, **strings}.items() if v != v.strip()]
        for k, v in tr_s.items():
            if k in strings and tokens(v) != tokens(strings[k]):
                problems.append(f"biçim uyuşmuyor: {k}: {tokens(v)} / {tokens(strings[k])}")
        for k, forms in tr_p.items():
            if k not in plurals:
                continue
            need = PLURAL_FORMS[lang]
            if set(forms) != need:
                problems.append(f"çoğul biçimleri: {k}: {sorted(forms)} (gereken {sorted(need)})")
            want = tokens(plurals[k]["other"])
            for q, v in forms.items():
                got = tokens(v)
                # "one" biçimi sayıyı yazmayabilir (ör. "bir öğe"), ama başka argüman eklememeli.
                if got != want and not (q == "one" and set(got) <= set(want)):
                    problems.append(f"biçim uyuşmuyor: {k}#{q}: {got} / {want}")
        if problems:
            errors += len(problems)
            print(f"{lang}: {len(problems)} sorun")
            for p in problems[:30]:
                print("   ", p)
            continue
        out = ['<?xml version="1.0" encoding="utf-8"?>', f"<!-- tools/ceviri/{lang}.txt dosyasından tools/ceviri_uret.py ile üretildi; elle düzenleme. -->", "<resources>"]
        for k in strings:
            v = escape(tr_s[k])
            attr = ' formatted="false"' if "%" in v and not tokens(strings[k]) else ""
            out.append(f'    <string name="{k}"{attr}>{v}</string>')
        for k in plurals:
            # İspanyolca/Portekizce "many" yalnız milyonluk sayılarda kullanılır; "other" ile aynı cümle yeter.
            if lang in ("es", "pt"):
                tr_p[k].setdefault("many", tr_p[k]["other"])
            out.append(f'    <plurals name="{k}">')
            for q in ("zero", "one", "two", "few", "many", "other"):
                if q in tr_p[k]:
                    out.append(f'        <item quantity="{q}">{escape(tr_p[k][q])}</item>')
            out.append("    </plurals>")
        out.append("</resources>")
        d = RES / folder
        d.mkdir(exist_ok=True)
        (d / "strings.xml").write_text("\n".join(out) + "\n", encoding="utf-8", newline="\n")
        print(f"{lang}: {len(tr_s)} metin, {len(tr_p)} çoğul -> {folder}")
    sys.exit(1 if errors else 0)


if __name__ == "__main__":
    main()
