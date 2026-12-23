# Forgotten Ruins 0.55.4 – Fix: Galgen ohne Stützen

Baut auf 0.55.3 auf. Ressourcenpaket gleich. **Neue Welt nötig.**

## Fehler

Im Spiel hatte der Galgen keine Stützen, obwohl sie im Bauplan standen.

**Ursache:** Beim Laden einer Kirchen- oder Klostervorlage entfernt das Plugin Baumstämme aus dem Bauplan
(`StructureTemplate.removeTemplateTree`, damit in der Kirche kein Baum wächst). Karmesinstiele zählen dabei als Stamm.
So verschwanden die Pfosten und der Balken des Galgens und auch die Randbalken der Zugbrücke.

## Behoben

- Galgen (Pfosten, Rahmen, Querbalken) und Randbalken der Zugbrücke sind jetzt aus **geschältem** Karmesinstiel. Dieser
  wird nicht als Baum erkannt und bleibt stehen.

## Einspielen

Alte JAR (0.55.3) in `D:\MC-test\plugins` löschen, 0.55.4 liegt schon dort. Neue Welt, dann `/fr nether tp monastery`.
