"""Builds MahaRecruitment-User-Manual.pdf (A4) from docs/manual/parts/*.md.

Screenshots: put PNG/JPG files in docs/manual/screenshots/ named after the figure
number shown in the manual, e.g. 3.2.png. Missing images render as a labelled frame.
Run:  python docs/manual/build_manual.py
"""
import html, re, subprocess, sys, glob, os, base64
import markdown

HERE = os.path.dirname(os.path.abspath(__file__))
PARTS = sorted(glob.glob(os.path.join(HERE, "parts", "*.md")))
SHOTS = os.path.join(HERE, "screenshots")
OUT_HTML = os.path.join(HERE, "manual.html")
OUT_PDF = os.path.join(HERE, "MahaRecruitment-User-Manual.pdf")
EDGE = r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"

shot_re = re.compile(r"^\s*`?\[Screenshot:\s*([^\u2013\-\]]*?)\s*[\u2013\-]\s*(.*?)\]`?\s*$", re.M)


def find_image(num):
    for ext in ("png", "jpg", "jpeg"):
        p = os.path.join(SHOTS, f"{num}.{ext}")
        if os.path.exists(p):
            mime = "image/png" if ext == "png" else "image/jpeg"
            return f"data:{mime};base64," + base64.b64encode(open(p, "rb").read()).decode()
    return None


def shot_sub(m):
    num, cap = m.group(1).strip(), m.group(2).strip()
    img = find_image(num)
    body = (f'<img src="{img}" alt="Figure {num}">' if img else
            f'<div class="ph">Insert screenshot here<br><small>{html.escape(cap)}</small></div>')
    return (f'\n<figure>{body}<figcaption><b>Figure {html.escape(num)}</b> &ndash; '
            f'{html.escape(cap)}</figcaption></figure>\n')


md = markdown.Markdown(extensions=["tables", "sane_lists", "toc"], extension_configs={"toc": {"toc_depth": "2"}})


def render(text):
    text = shot_re.sub(lambda m: "@@FIG@@" + shot_sub(m).replace("\n", " ") + "@@END@@", text)
    out = md.convert(text)
    out = re.sub(r"<p>@@FIG@@(.*?)@@END@@</p>", r"\1", out, flags=re.S)
    return out.replace("@@FIG@@", "").replace("@@END@@", "")


intro = open(os.path.join(HERE, "intro.md"), encoding="utf-8").read()
payroll = open(os.path.join(HERE, "payroll-pointer.md"), encoding="utf-8").read()
_g = [0]


def renumber(text):
    """Give every chapter a unique global number; rewrite section and figure numbers."""
    out, cur = [], None
    for line in text.split("\n"):
        m = re.match(r"^## (?:Chapter\s+)?\d+[.:\u2013-]?\s*(.*)$", line)
        if m:
            _g[0] += 1
            cur = _g[0]
            out.append("## %d. %s" % (cur, m.group(1).strip(" -\u2013:.")))
            continue
        if cur is not None:
            line = re.sub(r"^(### )\d+\.(\d+)", lambda k: "%s%d.%s" % (k.group(1), cur, k.group(2)), line)
            line = re.sub(r"(\[Screenshot:\s*)\d+\.(\d+)", lambda k: "%s%d.%s" % (k.group(1), cur, k.group(2)), line)
        out.append(line)
    return "\n".join(out)


chapters = [intro] + [renumber(open(q, encoding="utf-8").read()) for q in PARTS]
head, rest = payroll.split("\n", 1)
chapters.append("## %d. %s\n%s" % (_g[0] + 1, head[3:], rest))

body, toc = [], []
for text in chapters:
    for t in re.findall(r"^## (.+)$", text, re.M):
        toc.append(t)
    body.append(render(text))

# number the chapters visibly via CSS counter on h2; build toc
toc_html = "<ol>" + "".join(f"<li>{html.escape(t)}</li>" for t in toc) + "</ol>"

CSS = """
@page { size: A4; margin: 18mm 16mm 18mm 16mm; }
body { font-family: 'Segoe UI', Arial, sans-serif; font-size: 10pt; color:#1d2733; line-height:1.45; counter-reset: ch; }
.cover { height: 255mm; display:flex; flex-direction:column; justify-content:center; page-break-after: always;
  border-left: 10px solid #0b5394; padding-left: 14mm; }
.cover h1 { font-size: 30pt; margin:0 0 6mm; color:#0b5394; }
.cover p { font-size: 13pt; margin: 2mm 0; color:#41505f; }
.tocpage { page-break-after: always; }
.tocpage h2 { color:#0b5394; border-bottom:2px solid #0b5394; padding-bottom:2mm; }
h2 { counter-increment: ch; color:#fff; background:#0b5394; padding:3mm 4mm; font-size:16pt; page-break-before: always; margin-top:0; }
.tocpage h2, h2.first { page-break-before: avoid; }
h3 { color:#0b5394; font-size:12pt; border-bottom:1px solid #c9d6e4; padding-bottom:1mm; margin:7mm 0 2mm; page-break-after: avoid; }
h4 { margin: 3mm 0 1mm; }
table { border-collapse: collapse; width:100%; margin:2mm 0 3mm; font-size:9pt; page-break-inside: auto; }
tr { page-break-inside: avoid; }
th { background:#e7eef6; text-align:left; }
th, td { border:1px solid #b9c7d6; padding:1.5mm 2mm; vertical-align: top; }
figure { margin:3mm 0 4mm; page-break-inside: avoid; text-align:center; }
figure img { max-width:100%; max-height:120mm; border:1px solid #9fb2c6; }
.ph { border:2px dashed #8aa2bd; background:#f4f7fb; color:#5a6c80; padding:14mm 4mm; font-weight:600; }
.ph small { font-weight:400; }
figcaption { font-size:8.5pt; color:#41505f; margin-top:1mm; }
code { background:#eef2f6; padding:0 1mm; border-radius:2px; }
blockquote { border-left:4px solid #e0a800; background:#fff8e1; margin:2mm 0; padding:2mm 4mm; }
"""

cover = """<div class="cover"><h1>MahaRecruitment Portal</h1>
<p><b>User Functional Document (User Manual)</b></p>
<p>Role-wise, step-by-step guide: login to process completion</p>
<p style="margin-top:20mm">Version 1.0 &nbsp;|&nbsp; December 2026</p>
<p>Maharashtra Information Technology Corporation</p></div>"""

doc = (f"<!DOCTYPE html><html><head><meta charset='utf-8'><title>MahaRecruitment User Manual</title>"
       f"<style>{CSS}</style></head><body>{cover}"
       f"<div class='tocpage'><h2>Contents</h2>{toc_html}</div>{''.join(body)}</body></html>")
open(OUT_HTML, "w", encoding="utf-8").write(doc)

subprocess.run([EDGE, "--headless=new", "--disable-gpu", "--no-pdf-header-footer",
                f"--print-to-pdf={OUT_PDF}", "file:///" + OUT_HTML.replace("\\", "/")], check=True)
print("PDF:", OUT_PDF, os.path.getsize(OUT_PDF))
