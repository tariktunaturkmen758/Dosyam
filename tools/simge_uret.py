"""Dosyam uygulama simgelerini (uyarlanabilir simge: zemin + ön plan + tek renk) her renk için üretir.

Çalıştır: python -X utf8 tools/simge_uret.py   (depo kökünden)
Biçim: 108x108 ızgarada çapraz dizilmiş üç dosya kartı (D7 taslağı).
"""
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "app/src/main/res"

# anahtar: (zemin üst, zemin alt, arka kart, orta kart, ön kart, ön kart çizgi 1, çizgi 2)
PALETTES = {
    "lacivert": ("#1B2A4A", "#0E172B", "#16A3B8", "#2F7BF6", "#FFFFFF", "#2F7BF6", "#C9D6EA"),
    "gunbatimi": ("#3A1F3D", "#1E0F22", "#FF8A3D", "#F2546B", "#FFF7F2", "#F2546B", "#EBD3CC"),
    "orman": ("#16352B", "#0B1E18", "#B6E35A", "#2FBF8F", "#F4FBF6", "#2FBF8F", "#CFE3D6"),
    "gece": ("#0A0A0B", "#0A0A0B", "#3A3B40", "#6B6D75", "#F2F2F3", "#FF6A3D", "#C9CACE"),
    "acik": ("#F4F6FB", "#F4F6FB", "#9FE3EE", "#7FA9FF", "#2F7BF6", "#FFFFFF", "#BFD3FF"),
    "amber": ("#2A2B30", "#17181B", "#F2B33D", "#E0782F", "#FFFFFF", "#E0782F", "#E5DED3"),
}


def rect(x, y, w, h, r):
    return (f"M{x + r},{y} h{w - 2 * r} a{r},{r} 0 0 1 {r},{r} v{h - 2 * r} a{r},{r} 0 0 1 -{r},{r} "
            f"h-{w - 2 * r} a{r},{r} 0 0 1 -{r},-{r} v-{h - 2 * r} a{r},{r} 0 0 1 {r},-{r} z")


CARDS = [rect(47, 28, 28, 38, 5), rect(42, 33, 28, 38, 5), rect(37, 38, 28, 38, 5)]
LINES = [rect(42, 46, 16, 3, 1.5), rect(42, 53, 18, 3, 1.5), rect(42, 60, 12, 3, 1.5)]


def vector(body):
    return f"""<?xml version="1.0" encoding="utf-8"?>
<!-- tools/simge_uret.py ile üretildi; elle düzenleme. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
{body}
</vector>
"""


def group(paths):
    inner = "\n".join(paths)
    return f"""    <group android:pivotX="54" android:pivotY="54" android:scaleX="1.18" android:scaleY="1.18">
{inner}
    </group>"""


def path(d, color):
    return f'        <path android:fillColor="{color}" android:pathData="{d}" />'


def background(top, bottom):
    if top == bottom:
        return vector(f'    <path android:fillColor="{top}" android:pathData="M0,0 h108 v108 h-108 z" />')
    return vector(f"""    <path android:pathData="M0,0 h108 v108 h-108 z">
        <aapt:attr name="android:fillColor">
            <gradient android:type="linear" android:startX="0" android:startY="0" android:endX="0" android:endY="108"
                android:startColor="{top}" android:endColor="{bottom}" />
        </aapt:attr>
    </path>""")


def main():
    for key, (top, bottom, c1, c2, card, l1, l2) in PALETTES.items():
        fg = [path(CARDS[0], c1), path(CARDS[1], c2), path(CARDS[2], card),
              path(LINES[0], l1), path(LINES[1], l2), path(LINES[2], l2)]
        (RES / f"drawable/ic_launcher_fg_{key}.xml").write_text(vector(group(fg)), encoding="utf-8", newline="
")
        (RES / f"drawable/ic_launcher_bg_{key}.xml").write_text(background(top, bottom), encoding="utf-8", newline="
")
        (RES / f"mipmap-anydpi/ic_launcher_{key}.xml").write_text(f"""<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_bg_{key}" />
    <foreground android:drawable="@drawable/ic_launcher_fg_{key}" />
    <monochrome android:drawable="@drawable/ic_launcher_mono" />
</adaptive-icon>
""", encoding="utf-8", newline="
")
    # Tek renkli (temalı simge): sistem boyar; kartlar ayrık görünsün diye ön kartın çizgileri boşluk olarak oyulur.
    mono = [path(CARDS[0], "#FF000000"), path(CARDS[1], "#FF000000"),
            f'        <path android:fillColor="#FF000000" android:fillType="evenOdd" android:pathData="{CARDS[2]} {LINES[0]} {LINES[1]} {LINES[2]}" />']
    (RES / "drawable/ic_launcher_mono.xml").write_text(vector(group(mono)), encoding="utf-8", newline="
")



# Simge kısayolları (uzun basınca çıkan menü): açık zemin üstünde lacivert glif, uyarlanabilir simge olarak.
SHORTCUT_GLYPHS = {
    "depolama": "M11,2v20c-5.07,-0.5 -9,-4.79 -9,-10s3.93,-9.5 9,-10zM13.03,2v8.99H22c-0.47,-4.74 -4.24,-8.52 -8.97,-8.99zM13.03,13.01V22c4.74,-0.47 8.5,-4.25 8.97,-8.99h-8.97z",
    "cop": "M6,19c0,1.1 0.9,2 2,2h8c1.1,0 2,-0.9 2,-2V7H6v12zM19,4h-3.5l-1,-1h-5l-1,1H5v2h14V4z",
    "kasa": "M18,8h-1V6c0,-2.76 -2.24,-5 -5,-5S7,3.24 7,6v2H6c-1.1,0 -2,0.9 -2,2v10c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V10c0,-1.1 -0.9,-2 -2,-2zM12,17c-1.1,0 -2,-0.9 -2,-2s0.9,-2 2,-2 2,0.9 2,2 -0.9,2 -2,2zM15.1,8H8.9V6c0,-1.71 1.39,-3.1 3.1,-3.1 1.71,0 3.1,1.39 3.1,3.1v2z",
    "ara": "M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5 16,5.91 13.09,3 9.5,3S3,5.91 3,9.5 5.91,16 9.5,16c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19l-4.99,-5zM9.5,14C7.01,14 5,11.99 5,9.5S7.01,5 9.5,5 14,7.01 14,9.5 11.99,14 9.5,14z",
}


def shortcuts():
    for key, d in SHORTCUT_GLYPHS.items():
        # 24'lük glif 108'lik ızgaranın ortasına (güvenli bölge) 1.75 kat büyütülerek konur.
        fg = f"""    <group android:translateX="33" android:translateY="33" android:scaleX="1.75" android:scaleY="1.75">
        <path android:fillColor="#1B2A4A" android:pathData="{d}" />
    </group>"""
        (RES / f"drawable/ks_{key}_fg.xml").write_text(vector(fg), encoding="utf-8", newline="
")
        (RES / f"drawable/ks_{key}.xml").write_text(f"""<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ks_zemin" />
    <foreground android:drawable="@drawable/ks_{key}_fg" />
</adaptive-icon>
""", encoding="utf-8", newline="
")
    # Bildirim/kutucuk simgesi: 24'lük tek renk deste.
    stat = [rect(10.5, 2.5, 10, 13.5, 2), rect(8, 5, 10, 13.5, 2), rect(5.5, 7.5, 10, 13.5, 2)]
    body = "\n".join([
        f'    <path android:fillColor="#FFFFFFFF" android:fillAlpha="0.45" android:pathData="{stat[0]}" />',
        f'    <path android:fillColor="#FFFFFFFF" android:fillAlpha="0.7" android:pathData="{stat[1]}" />',
        f'    <path android:fillColor="#FFFFFFFF" android:pathData="{stat[2]}" />',
    ])
    (RES / "drawable/ic_stat_dosyam.xml").write_text(f"""<?xml version="1.0" encoding="utf-8"?>
<!-- tools/simge_uret.py ile üretildi; elle düzenleme. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp" android:height="24dp"
    android:viewportWidth="24" android:viewportHeight="24">
{body}
</vector>
""", encoding="utf-8", newline="
")


if __name__ == "__main__":
    main()
    shortcuts()
