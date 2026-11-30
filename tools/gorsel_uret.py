"""README görsellerini üretir: docs/banner.svg (İngilizce), docs/banner-tr.svg, docs/simgeler.svg.

Çalıştır: python -X utf8 tools/gorsel_uret.py   (depo kökünden)
Simge biçimi tools/simge_uret.py ile aynı (çapraz dizilmiş üç dosya kartı, 108'lik ızgara).
"""
from pathlib import Path
from xml.sax.saxutils import escape

ROOT = Path(__file__).resolve().parent.parent
DOCS = ROOT / "docs"
FONT = "system-ui, -apple-system, 'Segoe UI', Roboto, 'Helvetica Neue', Arial, sans-serif"

# tools/simge_uret.py ile aynı renkler: (zemin üst, zemin alt, arka, orta, ön kart, çizgi 1, çizgi 2)
PALETTES = {
    "Navy": ("#1B2A4A", "#0E172B", "#16A3B8", "#2F7BF6", "#FFFFFF", "#2F7BF6", "#C9D6EA"),
    "Sunset": ("#3A1F3D", "#1E0F22", "#FF8A3D", "#F2546B", "#FFF7F2", "#F2546B", "#EBD3CC"),
    "Forest": ("#16352B", "#0B1E18", "#B6E35A", "#2FBF8F", "#F4FBF6", "#2FBF8F", "#CFE3D6"),
    "Night": ("#0A0A0B", "#0A0A0B", "#3A3B40", "#6B6D75", "#F2F2F3", "#FF6A3D", "#C9CACE"),
    "Light": ("#F4F6FB", "#F4F6FB", "#9FE3EE", "#7FA9FF", "#2F7BF6", "#FFFFFF", "#BFD3FF"),
    "Amber": ("#2A2B30", "#17181B", "#F2B33D", "#E0782F", "#FFFFFF", "#E0782F", "#E5DED3"),
}


def icon(pid: str, p, x: float, y: float, size: float) -> str:
    """Yuvarlak köşeli kare simge; (x, y) sol üst köşe."""
    top, bottom, c1, c2, card, l1, l2 = p
    s = size / 108
    return f"""<g transform="translate({x} {y}) scale({s})">
  <defs><linearGradient id="g{pid}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="{top}"/><stop offset="1" stop-color="{bottom}"/></linearGradient></defs>
  <rect width="108" height="108" rx="26" fill="url(#g{pid})"/>
  <g transform="translate(54 54) scale(1.18) translate(-54 -54)">
    <rect x="47" y="28" width="28" height="38" rx="5" fill="{c1}"/>
    <rect x="42" y="33" width="28" height="38" rx="5" fill="{c2}"/>
    <rect x="37" y="38" width="28" height="38" rx="5" fill="{card}"/>
    <rect x="42" y="46" width="16" height="3" rx="1.5" fill="{l1}"/>
    <rect x="42" y="53" width="18" height="3" rx="1.5" fill="{l2}"/>
    <rect x="42" y="60" width="12" height="3" rx="1.5" fill="{l2}"/>
  </g>
</g>"""


def chip(x: float, y: float, text: str, color: str) -> tuple[str, float]:
    w = 26 + len(text) * 9.4
    return (f'<g transform="translate({x} {y})"><rect width="{w:.0f}" height="38" rx="19" fill="#FFFFFF" fill-opacity="0.08" stroke="#FFFFFF" stroke-opacity="0.16"/>'
            f'<circle cx="18" cy="19" r="5" fill="{color}"/>'
            f'<text x="32" y="25" font-family="{FONT}" font-size="16" font-weight="600" fill="#E6EEFB">{escape(text)}</text></g>'), w


def banner(tagline: str, chips: list[str]) -> str:
    W, H = 1280, 400
    parts = [f"""<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">
<defs>
  <linearGradient id="bg" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#1B2A4A"/><stop offset="1" stop-color="#0A1222"/></linearGradient>
  <radialGradient id="glow" cx="0.82" cy="0.35" r="0.55"><stop offset="0" stop-color="#2F7BF6" stop-opacity="0.35"/><stop offset="1" stop-color="#2F7BF6" stop-opacity="0"/></radialGradient>
</defs>
<rect width="{W}" height="{H}" rx="28" fill="url(#bg)"/>
<rect width="{W}" height="{H}" rx="28" fill="url(#glow)"/>"""]
    # Sağda dağınık, soluk dosya kartları (simgenin dili).
    for i, (cx, cy, rot, col, op) in enumerate([
        (1010, 120, -16, "#16A3B8", 0.55), (1085, 150, 10, "#2F7BF6", 0.7), (1040, 190, -3, "#FFFFFF", 0.95),
        (1170, 70, 22, "#F2546B", 0.35), (900, 270, -24, "#2FBF8F", 0.3), (1180, 285, 14, "#F2B33D", 0.35),
    ]):
        parts.append(f'<g transform="translate({cx} {cy}) rotate({rot})" opacity="{op}"><rect x="-55" y="-75" width="110" height="150" rx="16" fill="{col}"/>'
                     + (f'<rect x="-35" y="-40" width="60" height="9" rx="4.5" fill="#2F7BF6"/><rect x="-35" y="-18" width="70" height="9" rx="4.5" fill="#C9D6EA"/><rect x="-35" y="4" width="44" height="9" rx="4.5" fill="#C9D6EA"/>' if col == "#FFFFFF" else "")
                     + "</g>")
    parts.append('<rect x="70" y="70" width="136" height="136" rx="34" fill="none" stroke="#FFFFFF" stroke-opacity="0.22" stroke-width="2"/>')
    parts.append(icon("b", PALETTES["Navy"], 72, 72, 132))
    parts.append(f'<text x="236" y="160" font-family="{FONT}" font-size="84" font-weight="800" fill="#FFFFFF" letter-spacing="-1">Dosyam</text>')
    parts.append(f'<text x="76" y="262" font-family="{FONT}" font-size="30" font-weight="500" fill="#C9D6EA">{escape(tagline)}</text>')
    x = 76
    for text, color in zip(chips, ["#2FBF8F", "#2F7BF6", "#F2B33D", "#F2546B"]):
        svg, w = chip(x, 300, text, color)
        parts.append(svg)
        x += w + 14
    parts.append("</svg>")
    return "\n".join(parts)


def showcase() -> str:
    n, size, gap = len(PALETTES), 132, 44
    W = n * size + (n - 1) * gap + 2 * 48
    H = size + 2 * 40 + 40
    parts = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">',
             f'<rect width="{W}" height="{H}" rx="24" fill="#EEF2F8"/>']
    for i, (name, p) in enumerate(PALETTES.items()):
        x = 48 + i * (size + gap)
        parts.append(f'<rect x="{x + 4}" y="{40 + 8}" width="{size}" height="{size}" rx="{size * 26 / 108:.1f}" fill="#0E172B" opacity="0.12"/>')
        parts.append(icon(f"s{i}", p, x, 40, size))
        parts.append(f'<text x="{x + size / 2}" y="{40 + size + 34}" text-anchor="middle" font-family="{FONT}" font-size="20" font-weight="600" fill="#1B2A4A">{name}</text>')
    parts.append("</svg>")
    return "\n".join(parts)


def main():
    DOCS.mkdir(exist_ok=True)
    (DOCS / "banner.svg").write_text(banner(
        "The ad-free, offline file manager for Android",
        ["No internet permission", "Encrypted vault", "Duplicate & similar photo finder", "8 languages"]), encoding="utf-8", newline="\n")
    (DOCS / "banner-tr.svg").write_text(banner(
        "Android için reklamsız, internetsiz dosya yöneticisi",
        ["İnternet izni yok", "Şifreli kasa", "Kopya ve benzer fotoğraf bulucu", "8 dil"]), encoding="utf-8", newline="\n")
    (DOCS / "simgeler.svg").write_text(showcase(), encoding="utf-8", newline="\n")
    print("docs/banner.svg, docs/banner-tr.svg, docs/simgeler.svg")


if __name__ == "__main__":
    main()
