package speedruntimer;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Sends commands to LiveSplit's TCP server (LiveSplit: Control -> Start TCP Server, port 16834).
 * Runs on its own thread so the game never waits on the network.
 * If LiveSplit is not running, commands are dropped silently and the on-screen timer still works.
 */
public class LiveSplitClient{
    public static final String HOST = "127.0.0.1";
    public static final int PORT = 16834;
    private static final long RETRY_MS = 3000;

    private final LinkedBlockingQueue<String> queue = new LinkedBlockingQueue<>();
    private volatile boolean connected = false;
    private Socket socket;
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

    /** Drops pending periodic updates so they never pile up while LiveSplit is closed. */
    public void sendGameTime(String command){
        queue.removeIf(c -> c.startsWith("setgametime"));
        queue.offer(command);
    }

    private void run(){
        while(true){
            String command;
            try{
                command = queue.take();
            }catch(InterruptedException e){
                return;
            }

            if(!ensureConnected()) continue;

            try{
                out.write((command + "\r\n").getBytes(StandardCharsets.UTF_8));
                out.flush();
            }catch(Exception e){
                close();
                //retry once with a fresh connection, e.g. after LiveSplit restarted
                if(ensureConnected()){
                    try{
                        out.write((command + "\r\n").getBytes(StandardCharsets.UTF_8));
                        out.flush();
                    }catch(Exception ignored){
                        close();
                    }
                }
            }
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
        }catch(Exception e){
            close();
        }
        return connected;
    }

    private void close(){
        connected = false;
        try{
            if(socket != null) socket.close();
        }catch(Exception ignored){
        }
        socket = null;
        out = null;
    }
}
