import re, glob, json, os
HERE = os.path.dirname(os.path.abspath(__file__))
g = 0; items = []
for p in sorted(glob.glob(os.path.join(HERE, "parts", "*.md"))):
    cur = None; sec = None
    for line in open(p, encoding="utf-8").read().split("\n"):
        m = re.match(r"^## (?:Chapter\s+)?\d+[.:\u2013-]?\s*(.*)$", line)
        if m:
            g += 1; cur = g; continue
        m = re.match(r"^### \d+\.(\d+)\s+(.*)$", line)
        if m and cur:
            sec = {"fig": f"{cur}.{m.group(1)}", "title": m.group(2), "role": "", "url": ""}
            items.append(sec); continue
        if sec and line.startswith("**Role:**"):
            sec["role"] = line
            u = re.search(r"\*\*URL:\*\*\s*(.*)$", line)
            if u:
                mm = re.search(r"(/[A-Za-z0-9_\-/]*)(\?[A-Za-z0-9_=&\-]*)?", u.group(1))
                if mm: sec["url"] = mm.group(0)
json.dump(items, open(os.path.join(HERE, "manifest.json"), "w"), indent=1)
print(len(items), sum(1 for i in items if i["url"]))
