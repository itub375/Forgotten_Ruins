"""0.82.1: Intro-Editor (FR-Intro-Schrift*.json) -> Abschnitte fuer die balance.yml (als JSON-Struktur je Pfad).
Ophaniel: letzte Zeile = Befehl (command/command-seconds/command-style). Zeilen mit „HA“ zittern, wenn die Notiz
„zittern“ enthaelt; sonst steuert „shake“ in ownStyle."""
import json, sys
KEEP = ("size", "color", "bold", "italic", "underline", "shadow", "dx")

def clean(st):
    out = {}
    for k in KEEP:
        if k in st:
            v = st[k]
            if k == "color": v = str(v).upper()
            if k == "dx" and not v: continue
            out[k] = v
    return out

def convert(path):
    d = json.load(open(path, encoding="utf-8"))
    note = (d.get("note") or "").lower()
    res = {}
    for fid, f in d["fights"].items():
        key = f["balanceKey"]
        style = {"fade-in-ms": f.get("fadeInMs", 300), "fade-out-ms": f.get("fadeOutMs", 400),
                 "top": clean(f["style"]["top"]), "bottom": clean(f["style"]["bottom"])}
        lines, secs, ls = [], [], []
        for ln in f["lines"]:
            # 0.95: „|unten“, wenn nur unten Text steht (ymlLine des Editors verliert das, dann zeigt das Spiel ihn gross oben)
            top, bottom = (ln.get("top") or "").strip(), (ln.get("bottom") or "").strip()
            if "top" in ln or "bottom" in ln:
                ln["ymlLine"] = f"{ln.get('top') or ''}|{ln.get('bottom')}" if bottom else (ln.get("top") or "")
            lines.append(ln["ymlLine"])
            secs.append(ln["seconds"])
            own = ln.get("ownStyle", {})
            o = {}
            for part in ("top", "bottom"):
                if part in own and clean(own[part]): o[part] = clean(own[part])
            text = ln["ymlLine"].replace("|", "")
            if own.get("shake") or ("zitter" in note and text.replace(" ", "").replace("!", "").upper().strip("HA") == ""
                                    and "HA" in text.upper()):
                o["shake"] = True
            ls.append(o)
        sec = {"style": style}
        if fid.startswith("ophaniel"):
            sec["command"] = lines.pop(); sec["command-seconds"] = secs.pop(); sec["command-style"] = ls.pop()
        sec["lines"] = lines; sec["line-seconds"] = secs; sec["line-styles"] = ls
        res[key] = sec
    return res

if __name__ == "__main__":
    print(json.dumps(convert(sys.argv[1]), ensure_ascii=False, indent=1))
