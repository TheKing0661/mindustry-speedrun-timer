package speedruntimer;

import arc.Events;
import arc.graphics.Color;
import arc.scene.ui.Label;
import arc.scene.ui.layout.Table;
import arc.util.Align;
import mindustry.game.EventType.ClientLoadEvent;
import mindustry.game.EventType.SectorCaptureEvent;
import mindustry.game.EventType.Trigger;
import mindustry.game.EventType.WorldLoadEvent;
import mindustry.mod.Mod;
import mindustry.type.Sector;
import mindustry.ui.Fonts;
import mindustry.ui.Styles;

import java.util.Locale;

import static mindustry.Vars.*;

/**
 * Speedrun Timer for Mindustry. Timing only: it never changes gameplay.
 *
 * Start: first frame the player has control in a campaign sector after it loads
 *        (works for Launch, Go, loadout launches and saved IL practice files).
 * End:   the moment the game fires SectorCaptureEvent for that sector ("Sector Captured").
 *
 * RTA = real time between start and end (pauses included).
 * IGT = the game's own clock (state.tick): stops while paused or loading.
 */
public class SpeedrunTimerMod extends Mod{
    public static final String VERSION = "1.1";
    private static final Color FINISHED_COLOR = Color.valueOf("8ae68a");

    private final LiveSplitClient liveSplit = new LiveSplitClient();

    private boolean pendingStart = false;
    private boolean running = false;
    private boolean finished = false;
    private Sector runSector;

    private long startNanos;
    private long rtaNanos;
    private double startTick;
    private double igtTicks;
    private long lastGameTimeSync;

    public SpeedrunTimerMod(){
        //a sector finished loading: arm the timer, it starts on the first playable frame
        Events.on(WorldLoadEvent.class, e -> {
            running = false;
            finished = false;
            pendingStart = state.isCampaign();
        });

        Events.on(SectorCaptureEvent.class, e -> {
            if(running && e.sector == runSector){
                finish();
            }
        });

        Events.run(Trigger.update, this::update);

        Events.on(ClientLoadEvent.class, e -> buildHud());
    }

    private void update(){
        if(state.isMenu()){
            //left the game: abandon the run, LiveSplit is reset on the next start
            pendingStart = false;
            running = false;
            return;
        }

        if(pendingStart && state.isCampaign() && state.rules.sector != null && !state.isPaused()){
            start();
        }

        if(running){
            rtaNanos = System.nanoTime() - startNanos;
            igtTicks = Math.max(0, state.tick - startTick);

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
        runSector = state.rules.sector;
        startNanos = System.nanoTime();
        startTick = state.tick;
        rtaNanos = 0;
        igtTicks = 0;

        liveSplit.send("reset");
        liveSplit.send("starttimer");
        liveSplit.send("initgametime");
        //game time is driven by the mod, so stop LiveSplit from counting it on its own
        liveSplit.send("pausegametime");
    }

    private void finish(){
        rtaNanos = System.nanoTime() - startNanos;
        igtTicks = Math.max(0, state.tick - startTick);
        running = false;
        finished = true;

        liveSplit.sendGameTime("setgametime " + format(igtTicks / 60.0, true));
        liveSplit.send("split");
    }

    private boolean visible(){
        return state.isGame() && (running || finished);
    }

    private void buildHud(){
        if(headless || ui == null || ui.hudGroup == null) return;

        ui.hudGroup.fill(root -> {
            root.bottom().left();
            root.visible(this::visible);

            root.table(Styles.black6, t -> {
                t.margin(4f, 8f, 4f, 8f);
                t.defaults().left();

                //RTA: main time, big
                //text and color are set in one updater: Label(Prov) uses update() internally,
                //so a separate update() call would replace the text updater
                Label rta = new Label("");
                rta.setStyle(new Label.LabelStyle(Fonts.outline, Color.white));
                rta.setFontScale(1.3f);
                rta.update(() -> {
                    rta.setText(format(rtaNanos / 1e9, false));
                    rta.setColor(finished ? FINISHED_COLOR : Color.white);
                });
                t.add(rta).row();

                //IGT: secondary, small
                Label igt = new Label(() -> "IGT " + format(igtTicks / 60.0, false));
                igt.setStyle(new Label.LabelStyle(Fonts.outline, Color.lightGray));
                igt.setFontScale(0.8f);
                t.add(igt).padTop(2f).row();

                //version tag so moderators can see what was used in the video
                Label tag = new Label(() -> "Speedrun Timer v" + VERSION + (liveSplit.isConnected() ? "  [LS]" : ""));
                tag.setStyle(new Label.LabelStyle(Fonts.outline, Color.gray));
                tag.setFontScale(0.55f);
                tag.setAlignment(Align.left);
                t.add(tag).padTop(3f);
            }).margin(0f).pad(8f);
        });
    }

    /** h:mm:ss.mmm for LiveSplit, mm:ss.mmm (or h:mm:ss.mmm) for display. */
    static String format(double seconds, boolean forLiveSplit){
        if(seconds < 0) seconds = 0;
        long totalMillis = (long)Math.floor(seconds * 1000.0);
        long hours = totalMillis / 3_600_000;
        long minutes = (totalMillis / 60_000) % 60;
        long secs = (totalMillis / 1000) % 60;
        long millis = totalMillis % 1000;

        if(forLiveSplit || hours > 0){
            return String.format(Locale.ROOT, "%d:%02d:%02d.%03d", hours, minutes, secs, millis);
        }
        return String.format(Locale.ROOT, "%02d:%02d.%03d", minutes, secs, millis);
    }
}
