# Forgotten Ruins 0.84.2 – Labor: normale Herzanzeige, gefüllte Zonen mit Schadensstufen

Stand 09.12.2026 · baut auf 0.84.1 auf · Ressourcenpaket und `balance.yml` unverändert.

## 1. Herzen verdecken den Bildschirm nicht mehr

Im Labor hast du weiter 1024 Leben, die Anzeige ist aber auf **10 Herzen** skaliert. Beim Verlassen wird sie wieder normal.

## 2. Zonen sind gefüllt und zeigen Schadensstufen

- Jede Trefferzone ist jetzt **flächig gefüllt**, nicht nur umrandet: Kreise, Kegel, Streifen, Felder, Ophaniels Ringe.
  Laufende Druckwellen erscheinen als gefüllter Streifen an der Front.
- **Farben:**
  - **rot** = voller Schaden (100 %)
  - **orange** = abgeschwächter Schaden
  - **gelb** = Zone ohne Stufe (überall gleicher Schaden)
- **Abstufungen:** Nur zwei Angriffe machen weiter außen weniger Schaden. Beide zeigen jetzt einen roten Innenkreis und
  einen orangen Außenring mit Beschriftung:
  - **Satans Drop:** innen `16,0 (100 %)`, außen `9,6 (60 %)`
  - **Sturzflug des Löwen (Ophaniel):** innen `12,0 (100 %)`, außen `7,2 (60 %)`
- Alle anderen Angriffe treffen in der ganzen Zone gleich stark. Bei den Hauptangriffen steht der Schaden trotzdem als
  Zahl an der Zone: Satans Schlag von oben, Seitenschlag und Stampfer, Michaels Schwert, Behemoths Axt und Stampfer.

## 3. Satan und Ophaniel

Weiter über `/fr labor arena satan [phase]` bzw. `/fr labor arena ophaniel [phase]` in ihrer eigenen Arena. Der Hinweis
steht jetzt auch in der Begrüßung von `/fr labor`.

---

*Für Claude:* `LabZones`: Zone mit `pct` und `label` (TextDisplay, je Besitzer+Text höchstens alle 30 Ticks), neue Form
`ANNULUS`, `circle/annulus/cone(…, pct, label)`, Füllung per Raster (`step()`, ≤ ~450 Punkte). `DamageLab`:
`setHealthScale(20)`.
