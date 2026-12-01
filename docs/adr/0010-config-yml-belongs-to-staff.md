# config.yml belongs to staff, and Guidebook keeps its own state in its own files

Guidebook reads config.yml and never writes it: staff own it, and an edit they make while the server runs takes effect on the next restart, or for `display` on the next `/guidebook reload` (which re-reads only that key, so staff needn't restart to choose a Display). Guidebook ships a config.yml, copied only to a server that has none. State Guidebook changes itself, such as the Opted out players, goes in a file of its own, saved when it changes. The one exception is the upgrade from 2.0.1, which on a start that finds `excludedPlayers` in config.yml moves those players to their own file and writes config.yml once without them. It runs before config.yml is first read, so no staff edit can be lost.

## Considered Options

- **Keep the Opted out players in config.yml and save it on shutdown** (as 2.0.1 did): staff edits made while the server runs are written over, and a crash loses every opt-in and opt-out since the server started.
- **Keep them in config.yml, re-reading it before each save:** Guidebook would still write a file staff edit, and could race a half-finished edit.
- **Leave `excludedPlayers` in config.yml after moving it:** nothing writes config.yml then, but staff would see a key that does nothing.

## Consequences

A new setting Guidebook changes at runtime gets its own file, never a key in config.yml. Those files are Guidebook's, the mirror of config.yml being staff's: Guidebook reads them only at startup and writes over them, so a hand edit to `opted-out.yml` while the server runs is lost at the next `/guidebook on` or `off`. Players manage their own opt-outs, so nobody needs to edit it, and staff who must should stop the server first. A server going back to 2.0.1 starts with nobody Opted out, since 2.0.1 reads only config.yml. Once every server has started 2.1.0 or later, the upgrade can be deleted, and config.yml is then never written at all.
