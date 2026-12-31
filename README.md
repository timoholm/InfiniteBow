# InfiniteBow — infinite bow for Paper

**English** | [Deutsch](README.de.md)

**InfiniteBow** is a server-side plugin for Paper servers. It adds the **infinite bow**: an unbreakable bow that never runs out of arrows, and every arrow it fires deals the maximum possible damage — one shot, one kill.

> Important: on a Paper server this is technically a **plugin**, not a client-side mod. It therefore works with browser clients such as Eaglercraft as well, because the change happens on the server.

It is the ranged companion to [InfiniteDamage](https://github.com/timoholm/InfiniteDamage) and follows the same design: a persistent data tag marks the item, and the damage is applied on the server.

## Features

- `/infinitebow give [player]` gives you the **infinite bow**.
- **Infinite ammunition**: arrows are not consumed, so you never need a chest of arrows or a furnace.
- Damage defaults to **`Float.MAX_VALUE`** — the largest value Minecraft can handle.
- Fired arrows are removed after the hit, so nothing litters the ground.
- The bow is **unbreakable**.
- Recognised via a persistent data tag, so renaming it or moving it around the inventory stays safe.
- Works for mobs too: a skeleton that holds the bow shoots with the same effect.
- `/infinitebow selftest` checks the configuration, `/infinitebow selftest scharf` fires a real shot.
- Configurable: damage, PvP, creative handling, mob damage dealers, ammo, despawn, display name and lore.
- No client installation required.

## Installation

1. Download `InfiniteBow.jar` from the [latest release](../../releases/latest).
2. Stop the server.
3. Put the JAR file into the server's `plugins/` folder.
4. Start the server.
5. Run in game:

```mcfunction
/infinitebow give
```

Or, as an administrator, for a specific player:

```mcfunction
/infinitebow give PlayerName
```

### Verifying the installation

Step one, without a second player in the game:

```mcfunction
/infinitebow selftest
```

This checks the item itself: marker, detection, and the damage value put on an arrow. Expected output (the plugin's messages are German):

```text
PASS Bogen hat Marker und ist unzerstoerbar
PASS Bogen wird erkannt, ein normaler Bogen nicht
PASS Pfeile bekommen den Maximalschaden und sind nicht aufsammelbar
PASS ein normaler Pfeil behaelt seinen Schadenswert
Selftest erfolgreich.
```

Step two, the real shot:

```mcfunction
/infinitebow selftest scharf
```

The plugin spawns one skeleton archer with a sheep as its target and lets it shoot twice — first with the infinite bow, then with a plain bow. Only the bow differs, so the comparison is honest. Results arrive about half a minute later:

```text
PASS Ein Schuss aus dem unendlichen Bogen toetet sofort
PASS derselbe Schuetze mit normalem Bogen toetet nicht (Kontrolle)
PASS es wurden keine Pfeile verbraucht (vorher 16, nachher 16)
Scharfer Schuss erfolgreich: der Bogen funktioniert.
```

## Commands

| Command | Description |
|---|---|
| `/infinitebow` | Gives the bow to the sender. |
| `/infinitebow give [player]` | Gives the bow to a player. |
| `/infinitebow reload` | Reloads `config.yml`. |
| `/infinitebow info` | Shows the current configuration. |
| `/infinitebow selftest` | Checks marker, detection and arrow damage. |
| `/infinitebow selftest scharf` | Fires a real shot and reports a few seconds later. |

Aliases: `/ibow`, `/unendbogen`, `/unendlicherbogen`

## Permissions

| Permission | Default | Description |
|---|---|---|
| `infinitebow.use` | all players | May use `/infinitebow info`. |
| `infinitebow.give` | op | May give the bow. |
| `infinitebow.reload` | op | May reload the plugin configuration. |
| `infinitebow.selftest` | op | May run the self tests. |

## Configuration

After the first start, `plugins/InfiniteBow/config.yml` is created.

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

Default: `3.4028234663852886E38` (= `Float.MAX_VALUE`).

**Important:** Minecraft computes damage as a `float`. Values above
`Float.MAX_VALUE` overflow to `Infinity`, and **Minecraft ignores non-finite
damage values entirely** — a bow with `damage: 1.0E300` then deals no damage at
all. The plugin therefore clamps the configured value to `Float.MAX_VALUE`
automatically. For a regular "one-shot" bow, `1000000` is plenty.

### pvp

- `true`: arrows may hurt players.
- `false`: arrows only affect mobs and other non-players.

### ignore-creative

- `true`: players in creative mode are not hit.
- `false`: creative players are killed by an arrow as well.

### mob-damagers

- `true`: the bow also works when a **mob** holds it (for example a skeleton).
- `false`: only players trigger the infinite damage.

### infinite-ammo

- `true`: shooting does not consume arrows.
- `false`: arrows are used up normally.

### arrow-despawn

- `true`: a fired arrow disappears right after the hit and cannot be picked up.
- `false`: arrows stay in the world like normal ones.

### debug

- `true`: every shot and every hit is written to the server log (`logs/latest.log`). Useful when the bow does not seem to work.
- `false`: no extra logging.

## Building from source

Requirements:

- Java 21 or newer
- the Paper API (easiest: the server's `libraries` folder)

The Paper API references further libraries (`adventure-key`, Guava, JetBrains
annotations). It is easiest to pass the server's entire library folder — the build
script collects every JAR from it automatically.

Linux/macOS:

```bash
./build.sh /path/to/server/libraries
```

Windows PowerShell:

```powershell
.\build.ps1 -Jars C:\path\to\libraries
```

`libraries` is the folder of that name sitting next to `paper.jar` in the server directory.

Individual JARs work as an alternative too:

```bash
./build.sh /path/to/paper-api.jar /path/to/adventure-key.jar
```

The finished file is then located at:

```text
dist/InfiniteBow.jar
```

## Project structure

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

The built `dist/InfiniteBow.jar` is not part of the repository — it is published as a release asset.

## How it works

Two layers work together:

1. **On the shot** (`EntityShootBowEvent`): the arrow gets a marker, its damage is set to the configured value, and the arrow is not consumed.
2. **On the hit** (`EntityDamageByEntityEvent`): the damage is raised again. This also catches arrows that were already in the air before the plugin loaded, or whose shooter has put the bow away.

Because the marker lives on the arrow, an arrow loosed by the infinite bow keeps its effect even if the bow changes hands in the meantime.

## Troubleshooting

### Plugin does not load

- Check that the JAR really is in `plugins/`.
- Read the server log: `logs/latest.log`.
- Check that the server supports Paper/Spigot/Bukkit.
- Check that Java 21 or newer is installed.

### The bow deals no damage

- Run `/infinitebow selftest` and then `/infinitebow selftest scharf` — together they show whether the marker, the damage value and the real shot work.
- **`damage` in `config.yml` must not exceed `Float.MAX_VALUE`.** Larger values overflow to `Infinity` and Minecraft ignores them; the arrow then deals no damage at all.
- Make sure the bow was created with `/infinitebow give` (a bow you `give` yourself does not carry the marker).
- For PvP, check that `pvp: true` is set.
- Against creative players, check that `ignore-creative: false` is set.
- With `debug: true` in `config.yml`, every shot and hit lands in the server log with details.

### Arrows seem to be consumed

- Check that `infinite-ammo: true` is set.
- A bow without the marker (for example one crafted normally) is a normal bow and uses arrows normally.

### Why not test the damage with `/damage`?

Because it cannot be done. In current Paper versions the `/damage` command has no
`from` argument any more, and neither `/damage` nor `Entity#damage(...)` produces an
`EntityDamageByEntityEvent` with the arrow as the damage dealer. A simulated arrow hit
always looks like a hit with no shooter, which is exactly why `selftest scharf` fires a
real arrow instead of simulating one.

### Eaglercraft clients do not show the bow

The plugin is server-side. The client only has to display a normal bow with a name and lore. If the client is very old, showing lore may be limited — the damage still works.

## License

MIT — see [LICENSE](LICENSE).
