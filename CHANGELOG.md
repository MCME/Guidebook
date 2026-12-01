# Changelog

All notable changes to Guidebook are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/). Versions before 2.0.1 have no entries;
see the GitHub history.

## [2.1.0] - 2026-12-01

### Upgrading from 2.0.1

- After upgrading, choose a Display with `display` in `config.yml` and run `/guidebook reload`.
- On its first start, Guidebook moves the Opted out players from `excludedPlayers` in `config.yml`
  to `opted-out.yml`, and adds `display` to `config.yml` with a comment explaining it. Going back
  to 2.0.1 starts it with nobody Opted out, unless `players` in `opted-out.yml` is first copied
  back to `excludedPlayers` in `config.yml`.
- On its first start, and on each `/guidebook reload`, an Area file whose name matches another's
  ignoring case, in any world folder, is renamed in its own folder to `<name>-duplicate.yml` (then
  `-duplicate2`, …), and both Areas load. Before, two files with the same name in different world
  folders loaded as one Area, and names differing only in case shared one Web map marker. Going
  back to 2.0.1 keeps the new file names. Check for such names, and for symbolic links inside
  `plugins/Guidebook`, before upgrading.
- MiniGames 2.6.x calls Guidebook classes that this version removes (see Removed), so its
  GeoGuessr fails with 2.1.0. Install MiniGames 3.0.0 or newer first.

### Added

- `display` in `config.yml` chooses how Welcomes are shown. `chat` (the default) is the Title then
  the Description in chat, as before. Another plugin adds a Display by registering
  it with the `DisplayRegistry` service. If the chosen one isn't registered or fails, Welcomes
  are shown in chat and the server log says why. A Display that can't show a Welcome for an
  expected reason throws `Display.Unavailable`, which sends it to chat without logging a failure.
- Staff (`guidebook.staff`) who join while the Display chosen in `config.yml` isn't running are
  told so, and that Welcomes are using the Chat display.
- The Edit dialog's Preview shows the Description as the server's Display would. A Display shows
  its own preview by overriding `Display#previewDescription`; by default it previews as chat.
- Staff who join while any Area is a duplicate are told so, with buttons to compare, rename or
  delete it, and `/guidebook reload` lists them too. Names ending in `-duplicate` are kept for these
  duplicates, so `/guidebook create` and rename refuse them.

### Changed

- An Area marker's popup on the Web map is a compact card: the Area name (marked if the Area is
  Disabled), the Title and Subtitle on one line, then the Description, all in the colours players see.
  Missing text shows as a dashed "no Title", "no Subtitle" or "no Description". The Shape is no longer
  listed.
- Re-Enabling an Area Welcomes the players standing in it.
- `/guidebook on` Welcomes you to the Areas you're standing in, instead of waiting for the next
  one you enter.
- `/guidebook reload` no longer undoes `/guidebook on` and `off` used since the server started.
- Guidebook no longer writes `config.yml`, so an edit to it is never undone when the server stops.
- `/guidebook reload` says how many Area files it loaded and how many Areas are Disabled, with a
  short line for each file it couldn't load (hover for the full reason), instead of always saying
  every Area was reloaded. Startup logs the same count. Area files whose names clash ignoring case
  are renamed, and both load (see Upgrading from 2.0.1).
- `/guidebook reload` also picks up a changed `display` in `config.yml`, so choosing a Display no
  longer needs a restart. Its reply ends with the Display Welcomes now use.
- `GuidebookSendEvent` isn't fired for Opted out players.
- Every Area is drawn on the Web map, including one whose world the server hasn't loaded. Guidebook no
  longer waits for Multiverse-Core to start, and no longer logs those Areas as left off the Web map.
- A polygon Area's corners are written to its Area file in the order staff selected them. The
  polygon is unchanged, and older Guidebook versions read it the same.

### Fixed

- An Edit dialog save whose Area file can't be written leaves the Area as it was, as the "NOT
  saved" message says. Before, the new Title, Subtitle, Description, Show title, Boss bar and
  Enabled were already live for players and on the Web map until the next `/guidebook reload`
  undid them.
- A player inside a polygon Area who warps to another world now leaves it, instead of keeping its
  Boss bar and missing the Welcome when they come back.
- Players are Welcomed into polygon Areas on exactly the blocks staff selected with WorldEdit.
  Before, sloped edges could start a Welcome a block early or late.
- An Area file holding no Shape Guidebook knows is now reported in the server log when loading,
  instead of being skipped silently.
- An Area whose world isn't loaded can now be saved (edited or renamed), instead of failing.
- `/guidebook warp` to an Area whose world isn't loaded says so, instead of failing.
- Right after `/guidebook create` or `/guidebook move`, an Area's Warp point, and a sphere's centre,
  sit on whole blocks, as they already did after a `/guidebook reload`.
- Moving an Area checks it for Overlap against every other Area, including one whose name differs
  from it only in case. Before, the Move dialog skipped both.
- An Area file whose `title:` was blanked by hand keeps its Subtitle, Show title, Boss bar and
  Enabled. Before, they were all reset, and a Disabled Area became Enabled.
- An Area file that names no world is reported in the server log when loading, instead of loading
  an Area that broke Welcomes and the Web map.
- `/guidebook reload` no longer Welcomes again the players standing in an Area its files still
  hold, or restarts their cooldowns. A player now far from where the file moved the Area leaves
  it. An Edit or Move dialog open across the reload still saves to the Area.
- `/guidebook on` and `off` are saved straight away, so they survive a server crash. Before, they
  were only saved when the server stopped.
- A malformed player UUID among the Opted out players is skipped and reported in the server log.
  Before, it stopped Guidebook enabling.

### Removed

- The `data`, `listener` and `util` packages, including the static `data.PluginData`. Areas are
  now in `area`, Welcomes in `welcome` and text in `text`. A plugin that used those classes must
  change. To hold back a Welcome, cancel `GuidebookSendEvent` in `events`, which is unchanged.

## [2.0.1] - 2026-10-20

Guidebook for Paper 26.2. Staff edit Areas in dialogs, Area text is MiniMessage, and every Area is
drawn on the web map.

### Upgrading from 1.x

- **This is a one-way upgrade.** On its first start, Guidebook converts every Area file that still
  uses the 1.x markup to MiniMessage and rewrites it. Before converting anything it copies
  `plugins/Guidebook` to `plugins/Guidebook-legacy-backup-<timestamp>`. Going back to 1.x means
  restoring that backup and losing every edit made since.
- Needs Paper 26.2 and Java 25. WorldEdit and PluginUtils are now required (`depend`), so
  Guidebook won't load on a server without them.
- Staff need a 1.21.6 or newer client to edit Areas and to confirm a delete or a move.
- `guidebook.staff` no longer grants `autoteleport.user`.

### Added

- `/guidebook create <area>` and `/guidebook move <area>` place an Area from your WorldEdit
  selection. A Placement dialog checks the placement before anything is saved.
- `/guidebook edit` opens the Edit dialog for the Area you stand in: title, subtitle, show title,
  boss bar, description, enabled, and delete.
- `/guidebook select <area>` sets your WorldEdit selection to the Area's shape.
- When Dynmap is running, every Area is drawn on the web map.
- `GuidebookSendEvent`, which other plugins can cancel to stop a Welcome.
- Releases are published to repo.mcmiddleearth.com as `com.mcmiddleearth:Guidebook`.

### Changed

- Commands are Brigadier commands, with tab completion for Area names.
- Area text is MiniMessage, with a few Guidebook tags. The Edit dialog lists them.
- Built with Gradle instead of Maven.

### Removed

- `/guidebook set` (use `create` or `move`), `title` and `description` (use `edit`), and
  `details`, `enable`, `disable`, `show` and `size`. The console can no longer enable or disable
  an Area.
