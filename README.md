# Mindustry Speedrun Timer

A timing-only mod for Mindustry speedruns. It shows a precise on-screen timer and splits LiveSplit automatically when a sector is captured.

**It does not change gameplay.** The mod only listens to the game's own events and draws a small timer in the corner. It adds no blocks, units, keybinds or UI that affect play.

- Mindustry **v154 or newer** (desktop)
- Works with or without LiveSplit

---

## Features

- **RTA** (large): real time from start to end. Pauses count.
- **IGT** (small): the game's own clock. Stops while the game is paused or loading.
- **Automatic LiveSplit control**: starts, splits and resets the timer, and sends IGT as Game Time.
- **Version tag** in the corner (`Speedrun Timer v1.1`) so moderators can verify it in videos. `[LS]` appears when LiveSplit is connected.

## Timing

| | When |
|---|---|
| **Start** | The first frame you have control in the sector after it loads. Works the same for Launch, Go, loadout launches and loading a practice save. |
| **End** | The moment the sector is captured (the game's `SectorCaptureEvent`, shown as "Sector Captured"). |

The timer turns green when the sector is captured.

---

## Installation

1. Download `SpeedrunTimer.jar` from [Releases](../../releases) (or the `release/` folder).
2. In Mindustry, open **Mods → Import Mod → Import File** and select the jar.
3. Restart the game.

That's it. The timer appears in the bottom-left corner once you enter a sector.

## LiveSplit (optional)

1. Right click LiveSplit → **Control → Start TCP Server**. The mod connects on port `16834` by itself.
2. Open the included `Mindustry_IL.lss` (right click → **Open Splits → From File**), or use your own splits.
3. To see IGT, add a Timer component set to **Game Time** in **Edit Layout**.

Your layout is entirely up to you. The only required setting is **Start TCP Server**.

> If LiveSplit asks whether to save your times when a new attempt starts, that's normal: the mod resets LiveSplit at the start of every attempt.

## Troubleshooting

| Problem | Fix |
|---|---|
| "Version mismatch" in the mods list | Update Mindustry to v154 or newer. |
| No timer on screen | Make sure the mod is enabled in **Mods** and restart the game. |
| `[LS]` doesn't appear | Start the TCP Server in LiveSplit. The mod retries every few seconds. |
| LiveSplit doesn't split | Check that your splits have at least one segment. |

---

## Building from source

Requires JDK 17+ and the official desktop `Mindustry.jar` (v154 or newer) from [Mindustry releases](https://github.com/Anuken/Mindustry/releases):

```sh
./build.sh path/to/Mindustry.jar
```

Output: `build/SpeedrunTimer.jar`

## License

MIT © 2026 The_King61. See [LICENSE](LICENSE).
