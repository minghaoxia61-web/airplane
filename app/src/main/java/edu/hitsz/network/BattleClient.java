package edu.hitsz.network;

import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * TCP 联机对战客户端。
 * 主线程只负责把消息放入发送队列，实际 Socket 读写都在后台线程完成。
 */
public class BattleClient {

    private static final String TAG = "BattleClient";
    private static final String CLOSE_MESSAGE = "__CLOSE__";

    public interface Listener {
        void onWaiting();

        void onMatchStart(int playerId, String opponentName, String difficulty);

        void onOpponentScore(int score);

        void onOpponentGameOver(int score);

        void onMatchEnd(int yourScore, int opponentScore,
                        String opponentName, String result);

        void onOpponentLeft(String message);

        void onError(String message);
    }

    private final String host;
    private final int port;
    private final String playerName;
    private final Listener listener;
    private final AtomicBoolean closing = new AtomicBoolean(false);
    private final BlockingQueue<String> sendQueue = new LinkedBlockingQueue<>();

    private volatile Socket socket;
    private volatile OutputStream outputStream;
    private Thread readerThread;
    private Thread writerThread;

    public BattleClient(String host, int port, String playerName, Listener listener) {
        this.host = host;
        this.port = port;
        this.playerName = playerName;
        this.listener = listener;
    }

    public void connect() {
        readerThread = new Thread(this::runConnection, "battle-reader");
        readerThread.start();
    }

    private void runConnection() {
        try {
            Socket newSocket = new Socket();
            newSocket.connect(new InetSocketAddress(host, port), 5000);
            newSocket.setTcpNoDelay(true);
            socket = newSocket;
            outputStream = newSocket.getOutputStream();

            writerThread = new Thread(this::writeLoop, "battle-writer");
            writerThread.start();

            JSONObject join = new JSONObject();
            join.put("type", "JOIN");
            join.put("name", playerName);
            send(join.toString());

            BufferedReader reader = new BufferedReader(new InputStreamReader(
                    newSocket.getInputStream(), StandardCharsets.UTF_8));
            String line;
            while (!closing.get() && (line = reader.readLine()) != null) {
                dispatch(line);
            }
        } catch (Exception e) {
            if (!closing.get()) {
                listener.onError("连接服务器失败：" + e.getMessage());
            }
        }
    }

    private void writeLoop() {
        try {
            while (!closing.get()) {
                String message = sendQueue.take();
                if (CLOSE_MESSAGE.equals(message)) {
                    return;
                }
                OutputStream current = outputStream;
                if (current == null) {
                    continue;
                }
                Log.i(TAG, "send: " + message);
                current.write(message.getBytes(StandardCharsets.UTF_8));
                current.write('\n');
                current.flush();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            if (!closing.get()) {
                listener.onError("发送消息失败：" + e.getMessage());
            }
        }
    }

    private void dispatch(String line) {
        try {
            Log.i(TAG, "recv: " + line);
            JSONObject json = new JSONObject(line);
            String type = json.optString("type");
            switch (type) {
                case "WAITING" -> listener.onWaiting();
                case "START" -> listener.onMatchStart(
                        json.optInt("playerId"),
                        json.optString("opponentName", "对手"),
                        json.optString("difficulty", "NORMAL")
                );
                case "OPPONENT_SCORE" ->
                        listener.onOpponentScore(json.optInt("score"));
                case "OPPONENT_GAME_OVER" ->
                        listener.onOpponentGameOver(json.optInt("score"));
                case "MATCH_END" -> listener.onMatchEnd(
                        json.optInt("yourScore"),
                        json.optInt("opponentScore"),
                        json.optString("opponentName", "对手"),
                        json.optString("result", "DRAW")
                );
                case "OPPONENT_LEFT" ->
                        listener.onOpponentLeft(json.optString("message", "对手已离开"));
                case "ERROR" ->
                        listener.onError(json.optString("message", "服务器错误"));
                default -> {
                }
            }
        } catch (Exception e) {
            listener.onError("消息解析失败：" + e.getMessage());
        }
    }

    public void sendScore(int score) {
        sendScoreMessage("SCORE", score);
    }

    public void sendGameOver(int score) {
        sendScoreMessage("GAME_OVER", score);
    }

    private void sendScoreMessage(String type, int score) {
        try {
            JSONObject json = new JSONObject();
            json.put("type", type);
            json.put("score", score);
            send(json.toString());
        } catch (Exception e) {
            listener.onError("构造消息失败：" + e.getMessage());
        }
    }

    private void send(String message) {
        if (!closing.get()) {
            Log.i(TAG, "queue: " + message);
            sendQueue.offer(message);
        }
    }

    public void close() {
        if (!closing.compareAndSet(false, true)) {
            return;
        }
        sendQueue.offer(CLOSE_MESSAGE);
        if (writerThread != null) {
            writerThread.interrupt();
        }
        if (readerThread != null) {
            readerThread.interrupt();
        }
        try {
            Socket current = socket;
            if (current != null) {
                current.close();
            }
        } catch (IOException ignored) {
        }
    }
}