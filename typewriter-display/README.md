# Guidebook's Typewriter display

A [Typewriter](https://typewritermc.com) extension that types each [Guidebook](../README.md)
Welcome into a framed box over the chat: the Title in the top border ("Guide" for an Area with no
Title), the Description on Pages of 8 lines, and the key that turns the Page or closes the box in
the bottom border. It's its own jar, released on `typewriter-v*` tags ([ADR 0008](../docs/adr/0008-welcomes-shown-through-a-display.md)).
Whenever it can't show a Welcome, that Welcome uses the Chat display instead.

## Trying it in this repo

```sh
./gradlew runServer                        # a test server in run/ with Typewriter and this extension
./gradlew runServer -PwithoutTypewriter    # the same, without Typewriter
```

`runServer` installs Typewriter, its dependencies, a fresh build of this extension and its
Typewriter page. After the first start, set `display: typewriter` in
`run/plugins/Guidebook/config.yml` and run `/guidebook reload`. The log then says "The Typewriter display is
registered with Guidebook".

- **Web panel:** off in a fresh `run/`. Set `enabled: true` and `panel: enabled: true` in
  `run/plugins/Typewriter/config.yml` for `/tw connect`.
- **Typewriter page:** only copied when missing, to keep panel edits. After changing
  `guidebook.json` in the repo, delete the copy in `run/plugins/Typewriter/pages/`.

## Installing on a server

Needs Guidebook, PacketEvents, and the exact Typewriter build the release notes name (Typewriter
only loads an extension built for its running build), with BasicExtension from that same Modrinth
release in `plugins/Typewriter/extensions/`.

1. Put the jar from the [GitHub release](https://github.com/MCME/Guidebook/releases) in
   `plugins/Typewriter/extensions/`
2. On first install, put `guidebook.json` in `plugins/Typewriter/pages/`
3. Set `display: typewriter` in `plugins/Guidebook/config.yml`, and restart

The footer names Typewriter's `confirmationKey`, whichever it is. Restart after any change. If the
extension can't run, the log says why in one line and staff are told when they join.

**Upgrading:** replace the jar. Keep your `guidebook.json` unless the release notes say to replace
it, since replacing it loses staff's panel edits. **Reloading** Typewriter is fine; reloading
Guidebook alone leaves Welcomes on the Chat display until Typewriter reloads.

## Settings

On the Guidebook Welcome entry, in Typewriter's web panel. They apply to every Area.

| Setting                                    | Default                                |
|--------------------------------------------|----------------------------------------|
| `typingSpeed`                              | 20ms per character, spaces not counted |
| `pageTypingCap`                            | 4s per Page                            |
| `headerColor`                              | `#e3c77d`                              |
| `titleTicksPerCharacter`                   | 2                                      |
| `titleSubtitlePauseTicks`                  | 6 ticks                                |
| `descriptionDelayTicks` (after Subtitle)   | 24 ticks                               |

The entry ships in a Typewriter page rather than being built in code, so its settings stay in the
panel; there must be exactly one, or there's no telling whose settings apply.

## Known limits

- The box fits default chat settings only; the server can't see a player's chat width or scale.
- Its blank shape lingers briefly after closing, as a server can't delete chat.
- Every Typewriter update needs a rebuilt extension.
- A Page holds roughly 400 characters.

## A new Typewriter beta

Typewriter's beta repository has no per-build versions: it republishes every beta as engine
`0.9.0`, and the old one is gone. So once a newer beta is out, nothing can build this extension
for the old build any more. CI notices, because the engine's checksum no longer matches
`typewriterEngineSha1`, and fails every build except Guidebook's own releases, which leave this
extension out. To move to the new build:

1. Set `typewriter` in [`libs.versions.toml`](../gradle/libs.versions.toml) to the new build:
   its [tag](https://github.com/gabber235/Typewriter/tags) without the `v`, such as
   `0.9.0-beta-178`.
2. Set `typewriterEngineSha1` beside it to the new engine's checksum:
   ```sh
   curl -s https://maven.typewritermc.com/beta/com/typewritermc/engine-paper/0.9.0/engine-paper-0.9.0.jar.sha1
   ```
3. Build with `./gradlew build --refresh-dependencies`. Gradle keeps the engine it downloaded
   first and never checks for a newer `0.9.0`, so without the flag you'd still be building against
   the old one.
4. Fix anything the new build broke, then run `./gradlew runServer`, which installs the new
   Typewriter, and check that a Welcome appears in its box.
5. Merge. Release when the server is ready to move to the new build too (see Releasing): the jar
   only loads on the build it names.

## Releasing

Set `version` in [`build.gradle.kts`](build.gradle.kts), date its section in
[`CHANGELOG.md`](CHANGELOG.md) using the template there, merge into `master`, then tag the merge
commit `typewriter-v<version>` and push the tag. CI checks the notes against the jar and creates
the GitHub release with the jar, its SHA-256 and `guidebook.json`.
