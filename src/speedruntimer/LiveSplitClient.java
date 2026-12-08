package speedruntimer;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Sends commands to LiveSplit's TCP server (LiveSplit: Control -> Start TCP Server, port 16834).
 * Runs on its own thread so the game never waits on the network.
 * Keeps trying to connect in the background, so the connection status is known before a run starts.
 * If LiveSplit is not running, commands are dropped and the on-screen timer still works.
 */
public class LiveSplitClient{
    public static final String HOST = "127.0.0.1";
    public static final int PORT = 16834;
    private static final long RETRY_MS = 3000;

    private final LinkedBlockingQueue<String> queue = new LinkedBlockingQueue<>();
    private volatile boolean connected = false;
    private volatile Socket socket;
    private OutputStream out;
    private long lastAttempt = 0;

    public LiveSplitClient(){
        Thread thread = new Thread(this::run, "SpeedrunTimer-LiveSplit");
        thread.setDaemon(true);
        thread.start();
    }

    public boolean isConnected(){
        return connected;
    }

    public void send(String command){
        queue.offer(command);
    }

    /** Replaces any pending game time update, so updates never pile up. */
    public void sendGameTime(String command){
        queue.removeIf(c -> c.startsWith("setgametime"));
        queue.offer(command);
    }

    private void run(){
        while(true){
            String command;
            try{
                command = queue.poll(1, TimeUnit.SECONDS);
            }catch(InterruptedException e){
                return;
            }

            //idle: keep the connection (and the [LS] status) up to date
            if(command == null){
                ensureConnected();
                continue;
            }

            if(!ensureConnected()) continue;

            if(!write(command)){
                //LiveSplit may have been restarted: retry once on a fresh connection
                close(socket);
                lastAttempt = 0;
                if(ensureConnected()) write(command);
            }
        }
    }

    private boolean write(String command){
        try{
            out.write((command + "\r\n").getBytes(StandardCharsets.UTF_8));
            out.flush();
            return true;
        }catch(Exception e){
            return false;
        }
    }

    private boolean ensureConnected(){
        if(connected) return true;
        long now = System.currentTimeMillis();
        if(now - lastAttempt < RETRY_MS) return false;
        lastAttempt = now;
        try{
            Socket s = new Socket();
            s.connect(new InetSocketAddress(HOST, PORT), 300);
            s.setTcpNoDelay(true);
            socket = s;
            out = s.getOutputStream();
            connected = true;
            startWatcher(s);
        }catch(Exception e){
            connected = false;
        }
        return connected;
    }

    /** Detects LiveSplit closing the connection right away, instead of on the next write. */
    private void startWatcher(Socket s){
        Thread watcher = new Thread(() -> {
            try{
                InputStream in = s.getInputStream();
                byte[] buffer = new byte[256];
                //the commands we send have no replies; this only waits for the connection to close
                while(in.read(buffer) != -1){
                }
            }catch(Exception ignored){
            }
            close(s);
        }, "SpeedrunTimer-LiveSplit-watch");
        watcher.setDaemon(true);
        watcher.start();
    }

    private synchronized void close(Socket s){
        if(s == null) return;
        try{
            s.close();
        }catch(Exception ignored){
        }
        //only mark disconnected if this is still the active connection
        if(s == socket){
            connected = false;
            socket = null;
        }
    }
}
