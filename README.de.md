# InfiniteBow — Unendlicher Bogen für Paper

**[English](README.md)** | Deutsch

**InfiniteBow** ist ein serverseitiges Plugin für Paper-Server. Es fügt den **Unendlichen Bogen** hinzu: ein unzerstörbarer Bogen, dem nie die Pfeile ausgehen, und jeder Pfeil macht maximalen Schaden — ein Schuss, ein Treffer, ein Tod.

> Wichtig: Auf einem Paper-Server ist das technisch ein **Plugin**, kein Client-Mod. Es funktioniert dadurch auch mit Browser-Clients wie Eaglercraft, weil die Änderung auf dem Server passiert.

Der Bogen ist das Gegenstück zu
[InfiniteDamage](https://github.com/timoholm/InfiniteDamage) und folgt demselben Aufbau:
Ein persistentes Daten-Tag markiert den Gegenstand, der Schaden wird auf dem Server gesetzt.

## Funktionen

- `/infinitebow give [Spieler]` gibt dir den **Unendlichen Bogen**.
- **Unendliche Munition:** Pfeile werden nicht verbraucht, kein Pfeile-Hort, kein Kocher nötig.
- Schaden standardmäßig **`Float.MAX_VALUE`** — der größte Wert, den Minecraft verarbeiten kann.
- Geschossene Pfeile verschwinden nach dem Treffer und liegen nicht herum.
- Der Bogen ist **unzerstörbar**.
- Erkennung über ein persistentes Daten-Tag: Umbenennen oder Umräumen im Inventar ist ungefährlich.
- Funktioniert auch für Kreaturen: Ein Skelett mit diesem Bogen schießt mit demselben Effekt.
- `/infinitebow selftest` prüft die Einrichtung, `/infinitebow selftest scharf` löst einen echten Schuss aus.
- Konfigurierbar: Schaden, PvP, Creative, Kreaturen als Schützen, Munition, Pfeil-Entfernen, Name und Lore.
- Keine Installation auf dem Client nötig.

## Installation

1. `InfiniteBow.jar` aus dem [neuesten Release](../../releases/latest) herunterladen.
2. Server stoppen.
3. Die JAR-Datei in den Ordner `plugins/` des Servers legen.
4. Server starten.
5. Im Spiel ausführen:

```mcfunction
/infinitebow give
```

Als Administrator für einen bestimmten Spieler:

```mcfunction
/infinitebow give Spielername
```

### Installation prüfen

Schritt eins, ohne zweiten Spieler im Spiel:

```mcfunction
/infinitebow selftest
```

Das prüft den Gegenstand selbst: Marker, Erkennung und den Schadenswert, den ein Pfeil
bekommt. Erwartete Ausgabe:

```text
PASS Bogen hat Marker und ist unzerstoerbar
PASS Bogen wird erkannt, ein normaler Bogen nicht
PASS Pfeile bekommen den Maximalschaden und sind nicht aufsammelbar
PASS ein normaler Pfeil behaelt seinen Schadenswert
Selftest erfolgreich.
```

Schritt zwei, der echte Schuss:

```mcfunction
/infinitebow selftest scharf
```

Das Plugin setzt ein Skelett mit einem Schaf als Ziel und lässt es zweimal schießen —
erst mit dem unendlichen Bogen, dann mit einem normalen. Nur der Bogen unterscheidet die
beiden Phasen, deshalb ist der Vergleich ehrlich. Das Ergebnis kommt etwa eine halbe
Minute später:

```text
PASS Ein Schuss aus dem unendlichen Bogen toetet sofort
PASS derselbe Schuetze mit normalem Bogen toetet nicht (Kontrolle)
PASS es wurden keine Pfeile verbraucht (vorher 16, nachher 16)
Scharfer Schuss erfolgreich: der Bogen funktioniert.
```

## Kommandos

| Kommando | Beschreibung |
|---|---|
| `/infinitebow` | Gibt dem Absender den Bogen. |
| `/infinitebow give [Spieler]` | Gibt den Bogen einem Spieler. |
| `/infinitebow reload` | Lädt `config.yml` neu. |
| `/infinitebow info` | Zeigt die aktuelle Konfiguration. |
| `/infinitebow selftest` | Prüft Marker, Erkennung und Schadenswert. |
| `/infinitebow selftest scharf` | Löst einen echten Schuss aus, Ergebnis nach ein paar Sekunden. |

Kurzformen: `/ibow`, `/unendbogen`, `/unendlicherbogen`

## Berechtigungen

| Berechtigung | Standard | Beschreibung |
|---|---|---|
| `infinitebow.use` | alle Spieler | Darf `/infinitebow info` verwenden. |
| `infinitebow.give` | op | Darf den Bogen geben. |
| `infinitebow.reload` | op | Darf die Plugin-Konfiguration neu laden. |
| `infinitebow.selftest` | op | Darf die Selbsttests ausführen. |

## Konfiguration

Nach dem ersten Start wird `plugins/InfiniteBow/config.yml` angelegt.

```yaml
damage: 3.4028234663852886E38
pvp: true
ignore-creative: true
mob-damagers: true
infinite-ammo: true
arrow-despawn: true
debug: false
display-name: "§6Unendlicher Bogen"
lore:
  - "§7Unendliche Munition"
  - "§8Ein Schuss genügt"
```

### damage

Standard: `3.4028234663852886E38` (= `Float.MAX_VALUE`).

**Wichtig:** Minecraft rechnet Schaden als `float`. Werte über `Float.MAX_VALUE`
laufen zu `Infinity`, und **Minecraft ignoriert nicht-endliche Schadenswerte
vollständig** — ein Bogen mit `damage: 1.0E300` macht dann GARKEINEN Schaden. Das
Plugin begrenzt den konfigurierten Wert deshalb automatisch auf `Float.MAX_VALUE`.
Für einen normalen "Ein-Schuss-Töter" reichen `1000000`.

### pvp

- `true`: Pfeile dürfen Spieler verletzen.
- `false`: Pfeile wirken nur gegen Kreaturen und andere Nicht-Spieler.

### ignore-creative

- `true`: Spieler im Creative-Modus werden nicht getroffen.
- `false`: Creative-Spieler werden von einem Pfeil getötet.

### mob-damagers

- `true`: Der Bogen wirkt auch, wenn eine **Kreatur** ihn hält (zum Beispiel ein Skelett).
- `false`: Nur Spieler lösen den unendlichen Schaden aus.

### infinite-ammo

- `true`: Schießen verbraucht keine Pfeile.
- `false`: Pfeile werden ganz normal verbraucht.

### arrow-despawn

- `true`: Ein geschossener Pfeil verschwindet direkt nach dem Treffer und ist nicht aufsammelbar.
- `false`: Pfeile bleiben wie normale im Spiel.

### debug

- `true`: Jeder Schuss und jeder Treffer wird ins Server-Log geschrieben (`logs/latest.log`). Hilfreich, wenn der Bogen nicht zu wirken scheint.
- `false`: kein zusätzliches Protokoll.

## Aus dem Quellcode bauen

Voraussetzungen:

- Java 21 oder neuer
- die Paper-API (am einfachsten: der Ordner `libraries` des Servers)

Die Paper-API verweist auf weitere Bibliotheken (`adventure-key`, Guava,
JetBrains-Annotationen). Am einfachsten übergibt man den gesamten Bibliotheksordner
des Servers — das Build-Skript sammelt daraus automatisch alle JAR-Dateien.

Linux/macOS:

```bash
./build.sh /path/to/server/libraries
```

Windows PowerShell:

```powershell
.\build.ps1 -Jars C:\path\to\libraries
```

`libraries` ist der gleichnamige Ordner neben `paper.jar` im Serververzeichnis.

Einzelne JAR-Dateien gehen als Alternative auch:

```bash
./build.sh /path/to/paper-api.jar /path/to/adventure-key.jar
```

Die fertige Datei liegt dann hier:

```text
dist/InfiniteBow.jar
```

## Projektstruktur

```text
InfiniteBow/
├── README.md
├── README.de.md
├── LICENSE
├── build.sh
├── build.ps1
└── src/main/
    ├── java/dev/timoholm/infinitebow/
    │   └── InfiniteBowPlugin.java
    └── resources/
        ├── plugin.yml
        └── config.yml
```

Die gebaute `dist/InfiniteBow.jar` ist nicht Teil des Repositorys — sie wird als
Release-Datei veröffentlicht.

## Wie es funktioniert

Zwei Ebenen arbeiten zusammen:

1. **Beim Schuss** (`EntityShootBowEvent`): Der Pfeil bekommt einen Marker, sein Schaden wird auf den konfigurierten Wert gesetzt, und der Pfeil wird nicht verbraucht.
2. **Beim Treffer** (`EntityDamageByEntityEvent`): Der Schaden wird noch einmal angehoben. Das erfasst auch Pfeile, die schon in der Luft waren, bevor das Plugin lud, oder deren Schütze den Bogen inzwischen weggelegt hat.

Weil der Marker auf dem Pfeil sitzt, bleibt die Wirkung eines Pfeils aus dem unendlichen Bogen erhalten — auch wenn der Bogen in der Zwischenzeit den Besitzer wechselt.

## Fehlerbehebung

### Plugin lädt nicht

- Prüfen, dass die JAR wirklich in `plugins/` liegt.
- Ins Server-Log schauen: `logs/latest.log`.
- Prüfen, dass der Server Paper/Spigot/Bukkit unterstützt.
- Prüfen, dass Java 21 oder neuer installiert ist.

### Der Bogen macht keinen Schaden

- `/infinitebow selftest` und danach `/infinitebow selftest scharf` ausführen — zusammen zeigen sie, ob Marker, Schadenswert und echter Schuss funktionieren.
- **`damage` in `config.yml` darf `Float.MAX_VALUE` nicht überschreiten.** Größere Werte laufen zu `Infinity` und werden von Minecraft ignoriert; der Pfeil macht dann gar keinen Schaden.
- Sicherstellen, dass der Bogen mit `/infinitebow give` erzeugt wurde (ein selbst gegebenes Bogen-Stück trägt keinen Marker).
- Für PvP prüfen, dass `pvp: true` gesetzt ist.
- Gegen Creative-Spieler prüfen, dass `ignore-creative: false` gesetzt ist.
- Mit `debug: true` in `config.yml` landet jeder Schuss und Treffer mit Details im Server-Log.

### Pfeile scheinen verbraucht zu werden

- Prüfen, dass `infinite-ammo: true` gesetzt ist.
- Ein Bogen ohne Marker (zum Beispiel ein normal hergestellter) ist ein normaler Bogen und verbraucht Pfeile ganz normal.

### Warum nicht den Schaden mit `/damage` testen?

Weil es nicht geht. Der `/damage`-Befehl hat in aktuellen Paper-Versionen kein `from`
mehr, und weder `/damage` noch `Entity#damage(...)` erzeugt einen
`EntityDamageByEntityEvent` mit dem Pfeil als Verursacher. Ein simulierter Pfeiltreffer
sieht immer aus wie ein Treffer ohne Schützen — genau deshalb schießt
`selftest scharf` einen echten Pfeil, statt ihn zu simulieren.

### Eaglercraft-Clients zeigen den Bogen nicht

Das Plugin ist serverseitig. Der Client muss nur einen normalen Bogen mit Namen und Lore
anzeigen. Bei sehr alten Clients ist die Anzeige von Lore eingeschränkt — der Schaden
funktioniert trotzdem.

## Lizenz

MIT — siehe [LICENSE](LICENSE).
