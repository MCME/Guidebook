# Guidebook

Guidebook tells players about the places they walk into on MCME. Staff define named regions of the world, and each one welcomes a player who enters it.

## Language

**Guidebook**:
The plugin and the system as a whole. It never refers to one region.
_Avoid_: "a guidebook" meaning one area

**Area**:
A named region of a world with its own Title, Subtitle and Description. Player-facing text may call it a "Guidebook area".
_Avoid_: guidebook, info area, region (when you mean the whole thing rather than its shape)

**Area name**:
The identifier of an Area. It is unique ignoring case and may contain only letters, digits and `_ - . +`. By convention it is written `<world>-<project>-<place>`, and each hyphen-separated segment can be searched on its own. A name ending in `-duplicate` (optionally followed by digits) is given only by Guidebook, to an Area whose file's name clashed with another's ignoring case on load. Such an Area is a **duplicate**, and its name without that ending is its **original name**. Staff are told about each duplicate until it is renamed or deleted.

**Shape**:
The geometry of an Area: a sphere, a cuboid, or a prism (a polygon extruded between two heights).
_Avoid_: size, region

**Warp point**:
The spot `warp` takes a player to: where the staff member stood when the Area was created or last moved. For a sphere it is also the centre.
_Avoid_: location, centre (for a cuboid or prism)

**Overlap**:
Two Areas overlap when at least one block lies inside both. A player standing there gets both Welcomes. Areas that only touch do not overlap.

**Title**:
The short name of an Area, shown at the centre of the screen when a player enters it (if Show title is on). It is written in MiniMessage, and its length limit counts only the visible text.

**Show title**:
Whether an Area's Title and Subtitle appear on screen when a player enters it.

**Boss bar**:
An optional bar at the top of the screen that shows the Area's Title for as long as the player stays inside the Area.
_Avoid_: scoreboard

**Subtitle**:
The line shown under the Title on entry. It is written in MiniMessage, and its length limit counts only the visible text.

**Description**:
The body text of an Area, shown to the player after the Title when they enter it. It is written in MiniMessage. By convention it opens with the `<guide>` tag (`Guide:` in dark aqua followed by white text), and a new Area starts with that opening.

**Legacy markup**:
How Titles, Subtitles and Descriptions were written before MiniMessage: `§` colour codes (typed as `#`), `#RRGGBB` hex colours, and `[Click="…"]`/`[Hover="…"]` tags. Each Area is converted from it to MiniMessage once, keeping exactly what players saw.
_Avoid_: old format, PluginUtils markup

**Guidebook tags**:
MiniMessage tags of Guidebook's own, usable in a Title, Subtitle or Description alongside the standard ones. They are permanent once stored text uses them (ADR 0004).

| Tag                | Renders as                                                                                     |
|--------------------|------------------------------------------------------------------------------------------------|
| `<guide>`          | `Guide: ` in dark aqua, then the text after it in white (the house opening)                    |
| `<date>…</date>`   | The text in yellow                                                                             |
| `<term:'meaning'>` | The text in gold and underlined, with the meaning in grey on hover                             |
| `<wiki:page>`      | The text in aqua and underlined, opening the page on Tolkien Gateway                           |
| `<warp:name>`      | The text in green and underlined, running `/warp <name>`; the name is letters, digits, single spaces and `' _ - .` |
| `<bullet>`         | A grey `▸ ` list marker                                                                        |

**Welcome**:
What a player receives when they enter an Area: the Title, then the Description, shown by the server's Display. Welcomes have a cooldown per player per Area.

**Watchman**:
The part of Guidebook that keeps watch over every Area, noticing players entering and leaving. A player who enters gets a Welcome when the Area is Enabled, the cooldown has passed, the player isn't Opted out, and no other plugin has cancelled it. The Watchman hands the Welcome to the Display to show.
_Avoid_: Greeter, Welcoming

**Leave**:
A player inside an Area leaves it when they go more than 10 blocks beyond its Shape, or change world. For a prism, beyond is measured from its bounding box. Until then they keep its Boss bar and can't be Welcomed to it again.
_Avoid_: exit

**Display**:
How a Welcome is shown to a player. The server uses one Display for every Area, falling back to the Chat display when the chosen one isn't available. Each Display owns its own look and settings.
_Avoid_: style, renderer, frontend

**Chat display**:
The original Display: the Title and Subtitle on screen, then the Description as a chat message.

**Typewriter display**:
A Display that types the Welcome into a framed box over the chat, in Pages the player turns and closes with a key. It needs the Typewriter plugin, and isn't part of Guidebook's own jar.

**Page**:
One screenful of a Welcome in the Typewriter display. The player turns it, or closes the Welcome on the last one, with a key.
_Avoid_: Typewriter's own "page" (a saved group of Typewriter entries): always call that a "Typewriter page"

**Enabled / Disabled**:
Whether an Area welcomes anyone. This is set by staff for each Area.

**Opted out**:
A player who has chosen, for themselves, not to receive any Welcomes.
_Avoid_: excluded, off

**Web map**:
A browser map of the server's worlds (currently Dynmap). Guidebook draws every Area on it so staff can scan Areas and check their text without visiting them. It is a staff tool, not a way for players to discover Areas.
_Avoid_: Dynmap (when you mean any web map), map (that's the in-game item)

**Area marker**:
One Area drawn on the Web map: its Shape's outline seen from above, marked as Enabled or Disabled, labelled with its Title, and showing its Area name, Title, Subtitle and Description in their colours when clicked. An Area whose footprint holds another Area's is drawn as an outline only, so the Area inside can still be clicked.
