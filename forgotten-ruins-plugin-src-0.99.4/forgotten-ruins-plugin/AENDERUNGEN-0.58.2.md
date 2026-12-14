# Forgotten Ruins 0.58.2 – Satans Trophäen: Korrekturen und neue Keulen-Angriffe

Stand 24.11.2026 · baut auf 0.58.1 auf (Paket 1K weiter im Test) · gegen Paper 26.3 (Build 193) übersetzt,
**im Spiel noch nicht getestet**. Ressourcenpaket neu laden. Neue Welt wie immer.

## Rückmeldung zu 0.58.1 umgesetzt

- **Gesicht saß hinten:** Der Schädel ist um 180° gedreht, das Gesicht zeigt nach vorn.
- **Kopf zu klein:** Der Schädel ist jetzt **12 Pixel** breit (Spielerkopf 8, vorher 8), also anderthalbmal so groß.
  Die Hörner wachsen mit (gut 2,5 Blöcke Spannweite).
- **Symbole im Minecraft-Stil:** Schädel, Schwert und Statue des Satans haben jetzt **16 × 16**-Symbole wie das Herz,
  von Hand gezeichnet mit dunklem Umriss: Kopf mit Hörnern und drei roten Augen, Keule schräg mit Glutrissen, Satan
  von vorn mit Hörnern, Pentagramm, Bockbeinen und Keule.

## Keule des Satans: neue Angriffe mit Magma

Der Feuerschweif ist weg. Stattdessen reißt der Boden auf wie im Bosskampf: **Magmablöcke**, die Block für Block
wachsen und nach 4 Sekunden wieder zum alten Boden werden.

- **Hauptangriff (Linksklick):** Bei voll geladenem Schlag (Anzeige unter dem Fadenkreuz) läuft ein **Magma-Riss
  14 Blöcke nach vorn**, auch wenn der Hieb ein Wesen trifft. Höchstens alle 1,5 Sekunden.
- **Zweitangriff (Rechtsklick):** Der Spieler **springt hoch** und schlägt beim Aufkommen die Keule auf den Boden:
  ein Krater unter ihm und **Magma-Risse in fünf Richtungen** (der erste in Blickrichtung), 8 Blöcke lang. Wesen im
  Umkreis von 3,5 Blöcken nehmen 8 Schaden, werden weggeschleudert und brennen. Kein Fallschaden durch den eigenen
  Sprung. Abklingzeit 5 Sekunden (wie bisher, auf dem Item sichtbar). Im Wasser oder in Lava fällt der Schlag aus.
- Reißt ein Block unter einem Wesen auf, nimmt es 3 Schaden und brennt. Danach brennt das Magma wie normales Magma.
  **Der Träger selbst** verbrennt sich nicht an seinen eigenen Rissen. Spieler werden nie getroffen.
- Unverändert: Jeder Hieb setzt das Ziel in Brand, Schaden und Tempo der Waffe.

**Was nie zu Magma wird:** Truhen und andere Blöcke mit Inhalt, Spawner, Grundgestein, Obsidian und weinender
Obsidian (Portalrahmen), Endportalrahmen, verstärkter Tiefenschiefer, Blöcke unter Türen, Portalen oder Wasser.
Der Riss folgt dem Gelände (eine Stufe hoch, bis zu vier hinunter) und endet an Wänden und Abgründen. Beim Abschalten
des Servers wird jeder Riss sofort zurückgesetzt.

Werte (`balance.yml` Stand 17, ältere Dateien werden ergänzt): `items.rewards.sword.trail-length` (Risslänge
Hauptangriff), `.trail-damage`, `.main-cooldown-seconds`, `.crack-seconds`, `.cooldown-seconds`,
`.slam.jump`, `.slam.rays`, `.slam.length`, `.slam.crater`, `.slam.radius`, `.slam.damage`, `.slam.knockback`.

## Hinweis

Der violette Schimmer auf deinen Bildern kommt vom **Verzauberungsglanz** des Helms. Auf Wunsch blende ich ihn bei
Helmen mit Schädel-Skin aus, die Verzauberungen bleiben dann trotzdem wirksam.

## Technik

- `reward/ClubCracks` (neu): Magma-Risse im Gelände (Linie, Stern mit Krater), Rücksetzen nach Zeit und beim
  Abschalten, Besitzer je Block.
- `RewardManager`: `clubSwing` (Linksklick und `PrePlayerAttackEntityEvent`), `startSlam`/`clubTick`/`slam`,
  `clubCrackOpened`, `onOwnMagma`. Der Feuerschweif (`RewardEffects.fireTrail`) wird nicht mehr aufgerufen.
- `tools/gen_satan_items.py`: Gesicht nach Süden (Drehung nur um die senkrechte Achse), `SKULL_WIDTH_PX = 12`,
  Symbole als Pixelvorlagen (`ICON_SKULL`, `ICON_CLUB`, `ICON_STATUE`) mit automatischem Umriss.

## Bitte prüfen

1. Schädel aufsetzen: Gesicht vorn? Größe jetzt passend?
2. Symbole im Inventar: Schädel, Schwert, Statue des Satans.
3. Schwert: voll geladen in die Luft schlagen und auf einen Mob: läuft der Riss nach vorn, wird er wieder zu Boden?
4. Rechtsklick: Sprung, Schlag, fünf Risse, Mobs fliegen weg? Kein Fallschaden? Auf den eigenen Rissen laufen.
5. Riss gegen eine Truhe, ein Netherportal oder Obsidian laufen lassen: bleibt alles heil?
