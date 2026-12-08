package speedruntimer;

import arc.Core;
import arc.Events;
import arc.graphics.Color;
import arc.scene.ui.Label;
import arc.util.Align;
import mindustry.content.SectorPresets;
import mindustry.game.EventType.ClientLoadEvent;
import mindustry.game.EventType.SectorCaptureEvent;
import mindustry.game.EventType.SectorLaunchEvent;
import mindustry.game.EventType.Trigger;
import mindustry.game.EventType.WorldLoadEvent;
import mindustry.gen.Icon;
import mindustry.mod.Mod;
import mindustry.type.Sector;
import mindustry.ui.Fonts;
import mindustry.ui.Styles;
import mindustry.ui.dialogs.SettingsMenuDialog;

import java.util.HashSet;

import static mindustry.Vars.*;

/**
 * Speedrun Timer for Mindustry. Timing only: it never changes gameplay.
 *
 * IL mode (default):
 *   Start: first frame the player has control in a campaign sector after it loads
 *          (Launch, Go, loadout launches and saved IL practice files all behave the same).
 *   End:   SectorCaptureEvent for that sector ("Sector Captured").
 *
 * Full Game mode:
 *   Start: first playable frame after launching into the planet's first sector
 *          (Ground Zero on Serpulo, Onset on Erekir) in a fresh campaign, i.e. no other sector
 *          on that planet has a base. Relaunching a lost first sector mid-run does not restart.
 *   Split: the first time the player lands on each sector during the run. Re-entering a sector
 *          (e.g. after losing it, which the game reports as a new launch) does not split again.
 *   End:   capture of the planet's final sector (Planetary Terminal on Serpulo, Origin on Erekir).
 *
 * RTA = real time (pauses and loading included).
 * IGT = in-game time: advances only while a world is loaded and the game is not paused,
 *       using the same formula as the game's own tick counter. Accumulates across sectors.
 *       The frame right after a world load is skipped so loading time never counts.
 */
public class SpeedrunTimerMod extends Mod{
    public static final String VERSION = "1.2";
    public static final String SETTING_FULL_GAME = "speedruntimer-fullgame";

    private static final Color FINISHED_COLOR = Color.valueOf("8ae68a");

    private final LiveSplitClient liveSplit = new LiveSplitClient();

    private boolean pendingStart = false;
    private boolean running = false;
    private boolean finished = false;
    private boolean runIsFullGame = false;
    private Sector runSector;
    /** Sectors already entered during the current Full Game run, as "planet:id". */
    private final HashSet<String> visited = new HashSet<>();
    /** Frames whose delta must not count toward IGT (the hitch after a world load). */
    private int skipIgtFrames = 0;

    private long startNanos;
    private long rtaNanos;
    private double igtTicks;
    private long lastGameTimeSync;

    public SpeedrunTimerMod(){
        //IL: every sector load arms a new attempt
        Events.on(WorldLoadEvent.class, e -> {
            //the next frame's delta includes the loading time, never count it as IGT
            skipIgtFrames = 1;
            if(fullGameActive()) return;
            running = false;
            finished = false;
            pendingStart = state.isCampaign();
        });

        //Full Game: first landing on a sector
        Events.on(SectorLaunchEvent.class, e -> {
            if(!fullGameActive()) return;

            if(isFirstSector(e.sector) && isFreshCampaign(e.sector)){
                //a launch into the first sector of a fresh campaign starts a new run
                running = false;
                finished = false;
                pendingStart = true;
                visited.clear();
                visited.add(key(e.sector));
            }else if(running && visited.add(key(e.sector))){
                //first time on this sector during the run
                split();
            }
        });

        Events.on(SectorCaptureEvent.class, e -> {
            if(!running) return;

            if(runIsFullGame){
                if(isFinalSector(e.sector)) finish();
            }else if(e.sector == runSector){
                finish();
            }
        });

        Events.run(Trigger.update, this::update);

        Events.on(ClientLoadEvent.class, e -> {
            buildSettings();
            buildHud();
        });
    }

    static boolean fullGameMode(){
        return Core.settings.getBool(SETTING_FULL_GAME, false);
    }

    /** The mode of the run in progress; changing the setting mid-run only affects the next run. */
    private boolean fullGameActive(){
        return running ? runIsFullGame : fullGameMode();
    }

    static boolean isFirstSector(Sector sector){
        if(sector == null) return false;
        //the planet's own start sector, plus the presets by name in case a version moves it
        return sector == sector.planet.getStartSector()
            || (sector.preset != null && (sector.preset == SectorPresets.groundZero || sector.preset == SectorPresets.onset));
    }

    /** True when no other sector on the planet has a base, i.e. a new campaign. */
    static boolean isFreshCampaign(Sector sector){
        for(Sector other : sector.planet.sectors){
            if(other != sector && other.hasBase()) return false;
        }
        return true;
    }

    static String key(Sector sector){
        return sector.planet.name + ":" + sector.id;
    }

    static boolean isFinalSector(Sector sector){
        return sector != null && sector.preset != null
            && (sector.preset == SectorPresets.planetaryTerminal || sector.preset == SectorPresets.origin);
    }

    private void update(){
        float delta = Core.graphics.getDeltaTime();
        boolean countIgt = skipIgtFrames == 0;
        if(skipIgtFrames > 0) skipIgtFrames--;

        if(state.isMenu()){
            pendingStart = false;
            //IL: leaving the sector abandons the attempt.
            //Full Game: the run keeps going (RTA counts time spent in menus, IGT does not).
            if(running && !runIsFullGame) running = false;
        }

        if(pendingStart && state.isCampaign() && state.rules.sector != null && !state.isPaused()){
            start();
            return;
        }

        if(running){
            rtaNanos = System.nanoTime() - startNanos;

            //same formula as Logic.update's state.tick
            if(countIgt && state.isGame() && !state.isPaused() && !Float.isNaN(delta) && !Float.isInfinite(delta)){
                igtTicks += delta * 60f;
            }

            long now = System.currentTimeMillis();
            if(now - lastGameTimeSync >= 100){
                lastGameTimeSync = now;
                liveSplit.sendGameTime("setgametime " + format(igtTicks / 60.0, true));
            }
        }
    }

    private void start(){
        pendingStart = false;
        running = true;
        finished = false;
        runIsFullGame = fullGameMode();
        runSector = state.rules.sector;
        startNanos = System.nanoTime();
        rtaNanos = 0;
        igtTicks = 0;

        liveSplit.send("reset");
        liveSplit.send("starttimer");
        liveSplit.send("initgametime");
        //game time is driven by the mod, so stop LiveSplit from counting it on its own
        liveSplit.send("pausegametime");
    }

    private void split(){
        liveSplit.sendGameTime("setgametime " + format(igtTicks / 60.0, true));
        liveSplit.send("split");
    }

    private void finish(){
        rtaNanos = System.nanoTime() - startNanos;
        running = false;
        finished = true;

        liveSplit.sendGameTime("setgametime " + format(igtTicks / 60.0, true));
        liveSplit.send("split");
    }

    private boolean visible(){
        return state.isGame() && (running || finished);
    }

    private boolean showHours(){
        return runIsFullGame || rtaNanos >= 3_600_000_000_000L;
    }

    private void buildSettings(){
        if(headless || ui == null || ui.settings == null) return;

        ui.settings.addCategory("Speedrun Timer", Icon.settings, t -> {
            t.checkPref(SETTING_FULL_GAME, false);

            //LiveSplit connection status, so runners can check it before starting.
            //Added as a Setting so it survives the table being rebuilt.
            t.pref(new SettingsMenuDialog.SettingsTable.Setting("speedruntimer-livesplit"){
                @Override
                public void add(SettingsMenuDialog.SettingsTable table){
                    Label status = new Label("");
                    status.update(() -> status.setText(liveSplit.isConnected()
                        ? "[lightgray]LiveSplit: [accent]connected"
                        : "[lightgray]LiveSplit: [scarlet]not connected [gray](Control > Start TCP Server)"));
                    table.add(status).left().padTop(10f).padLeft(10f);
                    table.row();
                }
            });
        });
    }

    private void buildHud(){
        if(headless || ui == null || ui.hudGroup == null) return;

        Label.LabelStyle white = new Label.LabelStyle(Fonts.outline, Color.white);
        Label.LabelStyle gray = new Label.LabelStyle(Fonts.outline, Color.lightGray);

        ui.hudGroup.fill(root -> {
            root.bottom().left();
            root.visible(this::visible);

            root.table(Styles.black6, t -> {
                t.margin(4f, 8f, 4f, 8f);
                t.defaults().left();

                //RTA: main time, big, fixed-width digits so nothing shifts
                t.add(new FixedWidthText(white, 1.3f,
                    () -> format(rtaNanos / 1e9, false, showHours()),
                    () -> finished ? FINISHED_COLOR : Color.white)).row();

                //IGT: secondary, small
                t.table(igt -> {
                    igt.left();
                    Label prefix = new Label("IGT ", gray);
                    prefix.setFontScale(0.8f);
                    igt.add(prefix);
                    igt.add(new FixedWidthText(gray, 0.8f,
                        () -> format(igtTicks / 60.0, false, showHours()),
                        () -> Color.lightGray));
                }).padTop(2f).row();

                //version + mode tag so moderators can see what was used in the video
                Label tag = new Label("", new Label.LabelStyle(Fonts.outline, Color.gray));
                tag.setFontScale(0.55f);
                tag.setAlignment(Align.left);
                tag.update(() -> tag.setText("Speedrun Timer v" + VERSION
                    + ((running || finished) ? (runIsFullGame ? " | Full Game" : " | IL") : "")
                    + (liveSplit.isConnected() ? "  [LS]" : "")));
                t.add(tag).padTop(3f);
            }).margin(0f).pad(8f);
        });
    }

    private static StringBuilder pad(StringBuilder b, long value, int digits){
        if(digits == 3 && value < 100) b.append('0');
        if(value < 10) b.append('0');
        return b.append(value);
    }

    static String format(double seconds, boolean forLiveSplit){
        return format(seconds, forLiveSplit, false);
    }

    /** h:mm:ss.mmm for LiveSplit and long runs, mm:ss.mmm otherwise. */
    static String format(double seconds, boolean forLiveSplit, boolean hours){
        if(seconds < 0) seconds = 0;
        long totalMillis = (long)Math.floor(seconds * 1000.0);
        long h = totalMillis / 3_600_000;
        long m = (totalMillis / 60_000) % 60;
        long s = (totalMillis / 1000) % 60;
        long ms = totalMillis % 1000;

        StringBuilder b = new StringBuilder(12);
        if(forLiveSplit || hours || h > 0){
            b.append(h).append(':');
        }
        pad(b, m, 2).append(':');
        pad(b, s, 2).append('.');
        pad(b, ms, 3);
        return b.toString();
    }
}
