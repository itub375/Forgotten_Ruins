# Forgotten Ruins 0.53.1 – Satans Rede vor dem Sprung

Baut auf 0.53.0 auf. Ressourcenpaket gleich.

## Rede vor dem Sprung

Nach Welle 6 springt Satan nicht mehr sofort:

1. Die Ränge verstummen, 1,5 s Stille.
2. Rote Schrift (wie im Intro), Satan grollt dazu auf dem Thron:
   - „Ihr konntet meine Gladiatoren“ / darunter „besiegen, aber …“ (3,5 s)
   - „Wie sieht es“ / darunter fett „mit MIR aus!“ (3 s)
3. Danach „Satan erhebt sich“, er steht auf und springt.
4. **Beim Absprung jubeln die Ränge** (Klang und Springen/Arme hoch wie beim normalen Jubel).

Gilt auch für `/fr boss sprung`. Stirbt die Gruppe während der Rede, setzt sich alles wie gewohnt zurück.

## balance.yml auf Stand 13

Neuer Abschnitt `bosses.satan.pre-jump` (wird beim Start in deine Datei eingetragen):

```yaml
pre-jump:
  enabled: true
  delay-seconds: 1.5
  lines:                      # „oben|unten“ wie beim Intro
    - "Ihr konntet meine Gladiatoren|besiegen, aber …"
    - "Wie sieht es|mit MIR aus!"
  line-seconds: [3.5, 3.0]
```

Ohne `|` wird ein kurzer Satz (bis 16 Zeichen) groß, ein längerer klein angezeigt – z. B. `"Wie sieht es mit MIR aus!"`
käme klein; willst du ihn groß und einzeilig, schreib `"Wie sieht es mit MIR aus!|"`.

## Einspielen

Alte JAR (0.53.0) in `D:\MC-test\plugins` löschen, 0.53.1 liegt schon dort.
