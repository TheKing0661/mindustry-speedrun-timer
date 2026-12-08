# Mindustry Speedrun Timer

A timing-only mod for Mindustry speedruns. It shows a precise on-screen timer and splits LiveSplit automatically, for both Individual Level and Full Game runs.

**It does not change gameplay.** The mod only listens to the game's own events and draws a small timer in the corner. It shows nothing but elapsed time: no wave timers, enemy info or anything else that could give an advantage.

- Mindustry **v154 or newer** (desktop)
- Works with or without LiveSplit

---

## Features

- **RTA** (large): real time. Pauses and loading count.
- **IGT** (small): in-game time. Stops while the game is paused or loading.
- **Two modes**: Individual Level and Full Game.
- **Automatic LiveSplit control**: starts, splits and resets the timer, and sends IGT as Game Time.
- **Fixed-width digits**: the timer never shifts as the numbers change.
- **Version and mode tag** in the corner (`Speedrun Timer v1.2 | IL`) so moderators can verify runs from video. `[LS]` appears when LiveSplit is connected.

## Modes

Switch modes in **Settings → Speedrun Timer → Full Game mode**. IL is the default. Changing the mode during a run only takes effect from the next run.

### Individual Level (IL)

| | When |
|---|---|
| **Start** | The first frame you have control in the sector after it loads. Works the same for Launch, Go, loadout launches and loading a practice save. |
| **End** | The moment the sector is captured ("Sector Captured"). |

> **Practice saves must be from before the sector was captured.** The game only fires "Sector Captured" once per sector, so a save of an already captured sector will never stop the timer.

### Full Game

| | When |
|---|---|
| **Start** | The first frame you have control after launching into the first sector (Ground Zero on Serpulo, Onset on Erekir) in a **fresh campaign**. |
| **Split** | The first time you land on each sector during the run. Re-entering a sector, including after losing it, does not split again. |
| **End** | The moment the final sector is captured (Planetary Terminal on Serpulo, Origin on Erekir). |

- Full Game only starts in a fresh campaign (no other sector on the planet has a base). Losing and relaunching the first sector mid-run does not restart the timer.
- Back up your campaign before starting a fresh one: **Settings → Game Data → Export Data**.
- Your LiveSplit splits need **one segment per new sector** in your route, **plus one final segment** for capturing the final sector.

---

## Installation

1. Download `SpeedrunTimer.jar` from [Releases](../../releases).
2. In Mindustry, open **Mods → Import Mod → Import File** and select the jar.
3. Restart the game.

The timer appears in the bottom-left corner once a run starts.

## LiveSplit (optional)

1. Right click LiveSplit → **Control → Start TCP Server**. The mod connects on port `16834` by itself.
   To start it automatically every time, set the server startup option to **Start TCP Server** in LiveSplit's **Settings**.
2. Open your splits:
   - **IL**: the included `Mindustry_IL.lss` has one segment ("Sector Captured").
   - **Full Game**: one segment per new sector in your route, plus a final segment for capturing the final sector. `Mindustry_FullGame_Example.lss` shows the layout; rename and trim the segments to match your route.
3. To see IGT, add a Timer component set to **Game Time** in **Edit Layout**.

Your layout is entirely up to you. The only required setting is **Start TCP Server**.

You can check the connection before a run in **Settings → Speedrun Timer**: it shows whether LiveSplit is connected. The mod reconnects by itself if LiveSplit is restarted.

> The mod resets LiveSplit at the start of every attempt. If LiveSplit asks whether to save your times, that's normal.

## Troubleshooting

| Problem | Fix |
|---|---|
| "Version mismatch" in the mods list | Update Mindustry to v154 or newer. |
| No timer on screen | Make sure the mod is enabled in **Mods** and restart the game. In Full Game mode, the timer only appears after launching into the first sector of a fresh campaign. |
| IL timer never stops | The practice save is of an already captured sector. Use a save from before the capture. |
| `[LS]` doesn't appear | Start the TCP Server in LiveSplit. The mod retries every few seconds; check the status in **Settings → Speedrun Timer**. |
| LiveSplit ends the run too early or too late | Make the number of segments in your splits match your route. |

---

## Building from source

Requires JDK 17+ and the official desktop `Mindustry.jar` (v154 or newer) from [Mindustry releases](https://github.com/Anuken/Mindustry/releases):

```sh
./build.sh path/to/Mindustry.jar
```

Output: `build/SpeedrunTimer.jar`

## License

MIT © 2026 The_King61. See [LICENSE](LICENSE).
