# Forgotten Ruins 0.52.3 – Intro-Schrift passt auf den Schirm

Baut auf 0.52.2 auf. Nur eine kleine Änderung, Ressourcenpaket gleich. Bestehende Welt geht.

- Satans Sätze im Intro waren als großer Titel zu breit und liefen über den Bildschirmrand.
- Jetzt erscheinen **lange Sätze als Untertitel** (kleinere Schrift, dunkelrot, fett). „Willkommen in meiner Arena,
  törichte Narren!“ und „Möget ihr geschlachtet werden!“ stehen damit in der kleinen Zeile.
- **Kurze Zeilen bis 16 Zeichen** wie „HA HA HA HA HA!“ bleiben **groß**.
- Die Grenze steht in `balance.yml` unter `bosses.satan.intro.title-max-length` (0 = alles klein).

## Einspielen

Alte JAR (0.52.2) in `D:\MC-test\plugins` löschen, 0.52.3 liegt schon dort.
