package edu.hitsz.server;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 实验五独立服务端。
 * 端口 8888：TCP 双人联机对战
 * 端口 8080：HTTP 云排行榜
 *
 * 启动：
 *   .\run-server.ps1
 */
public final class GameServer {

    public static final int BATTLE_PORT = 8888;
    public static final int HTTP_PORT = 8080;

    private static final Object PAIR_LOCK = new Object();
    private static final List<CloudRank> CLOUD_RANKS = new CopyOnWriteArrayList<>();
    private static final Path DATA_DIR = Path.of("server-data");
    private static final Path CLOUD_RANKS_FILE = DATA_DIR.resolve("cloud-ranks.tsv");

    private static ClientHandler waitingClient;

    private GameServer() {
    }

    public static void main(String[] args) throws Exception {
        int battlePort = BATTLE_PORT;
        int httpPort = HTTP_PORT;
        for (int i = 0; i + 1 < args.length; i++) {
            if ("--battle-port".equals(args[i])) {
                battlePort = Integer.parseInt(args[++i]);
            } else if ("--http-port".equals(args[i])) {
                httpPort = Integer.parseInt(args[++i]);
            }
        }

        loadCloudRanks();
        try {
            startHttpServer(httpPort);
        } catch (IOException e) {
            log("云排行榜端口 " + httpPort + " 启动失败: " + e.getMessage());
            log("联机对战服务仍将继续启动。可改用 --http-port 指定其他端口。");
        }
        startBattleServer(battlePort);

        System.out.println("========================================");
        System.out.println("AircraftWar2026 实验五服务端已启动");
        System.out.println("联机对战 TCP: 0.0.0.0:" + battlePort);
        System.out.println("云排行榜 HTTP: http://0.0.0.0:" + httpPort + "/api/ranks");
        System.out.println("模拟器访问宿主机请使用 10.0.2.2");
        System.out.println("========================================");
    }

    private static void startBattleServer(int battlePort) {
        Thread thread = new Thread(() -> {
            try (ServerSocket serverSocket = new ServerSocket(battlePort)) {
                log("等待客户端连接...");
                while (true) {
                    Socket socket = serverSocket.accept();
                    ClientHandler client = new ClientHandler(socket);
                    new Thread(client, "client-" + socket.getRemoteSocketAddress()).start();
                }
            } catch (IOException e) {
                log("对战服务器异常: " + e.getMessage());
            }
        }, "battle-server");
        thread.start();
    }

    private static void startHttpServer(int httpPort) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(httpPort), 0);
        server.createContext("/api/ranks", GameServer::handleRanks);
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
        server.start();
    }

    private static void handleRanks(HttpExchange exchange) throws IOException {
        addCorsHeaders(exchange);
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            return;
        }

        try {
            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                String name = Json.string(body, "name");
                int score = Json.integer(body, "score", 0);
                if (name == null || name.trim().isEmpty()) {
                    name = "玩家";
                }
                insertCloudRank(name.trim(), Math.max(0, score));
                reply(exchange, 200, "{\"code\":200}");
                return;
            }

            if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                reply(exchange, 200, cloudRanksJson());
                return;
            }

            reply(exchange, 405, "{\"code\":405,\"message\":\"Method Not Allowed\"}");
        } catch (Exception e) {
            log("云排行榜请求异常: " + e.getMessage());
            reply(exchange, 500, "{\"code\":500,\"message\":" + Json.quote(e.getMessage()) + "}");
        } finally {
            exchange.close();
        }
    }

    private static void addCorsHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET,POST,OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
    }

    private static void reply(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static void insertCloudRank(String name, int score) {
        CLOUD_RANKS.add(new CloudRank(name, score));
        saveCloudRanks();
        log("云排行榜新增: " + name + " " + score);
    }

    private static String cloudRanksJson() {
        List<CloudRank> ranks = new ArrayList<>(CLOUD_RANKS);
        ranks.sort(Comparator.comparingInt(CloudRank::score).reversed());
        int limit = Math.min(50, ranks.size());
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < limit; i++) {
            if (i > 0) {
                json.append(',');
            }
            CloudRank rank = ranks.get(i);
            json.append("{\"name\":").append(Json.quote(rank.name()))
                    .append(",\"score\":").append(rank.score()).append('}');
        }
        return json.append(']').toString();
    }

    private static void loadCloudRanks() {
        try {
            Files.createDirectories(DATA_DIR);
            if (!Files.exists(CLOUD_RANKS_FILE)) {
                return;
            }
            for (String line : Files.readAllLines(CLOUD_RANKS_FILE, StandardCharsets.UTF_8)) {
                String[] parts = line.split("\\t", -1);
                if (parts.length == 2) {
                    CLOUD_RANKS.add(new CloudRank(parts[0], Integer.parseInt(parts[1])));
                }
            }
            log("已加载云排行榜 " + CLOUD_RANKS.size() + " 条");
        } catch (Exception e) {
            log("加载云排行榜失败: " + e.getMessage());
        }
    }

    private static void saveCloudRanks() {
        try {
            Files.createDirectories(DATA_DIR);
            List<String> lines = new ArrayList<>();
            for (CloudRank rank : CLOUD_RANKS) {
                lines.add(rank.name() + "\t" + rank.score());
            }
            Files.write(CLOUD_RANKS_FILE, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            log("保存云排行榜失败: " + e.getMessage());
        }
    }

    private static void log(String message) {
        System.out.println("[Server] " + message);
    }

    private static final class ClientHandler implements Runnable {
        private final Socket socket;
        private PrintWriter out;
        private String name = "玩家";
        private volatile Match match;

        private ClientHandler(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(
                    socket.getInputStream(), StandardCharsets.UTF_8))) {
                out = new PrintWriter(new java.io.OutputStreamWriter(
                        socket.getOutputStream(), StandardCharsets.UTF_8), true);

                String join = in.readLine();
                if (join == null) {
                    return;
                }
                String type = Json.string(join, "type");
                if (!"JOIN".equalsIgnoreCase(type)) {
                    send("{\"type\":\"ERROR\",\"message\":\"请先发送 JOIN\"}");
                    return;
                }
                String requestedName = Json.string(join, "name");
                if (requestedName != null && !requestedName.trim().isEmpty()) {
                    name = requestedName.trim();
                }
                log(name + " 加入对战");

                pair(this);

                String line;
                while ((line = in.readLine()) != null) {
                    if (match != null) {
                        match.handle(this, line);
                    }
                }
            } catch (IOException e) {
                log(name + " 连接结束: " + e.getMessage());
            } finally {
                close();
            }
        }

        private void send(String message) {
            if (out != null) {
                synchronized (out) {
                    out.println(message);
                }
            }
        }

        private void close() {
            synchronized (PAIR_LOCK) {
                if (waitingClient == this) {
                    waitingClient = null;
                }
            }
            if (match != null) {
                match.disconnect(this);
            }
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static void pair(ClientHandler client) {
        ClientHandler opponent = null;
        synchronized (PAIR_LOCK) {
            if (waitingClient == null) {
                waitingClient = client;
                client.send("{\"type\":\"WAITING\"}");
                log(client.name + " 等待对手");
                return;
            }
            opponent = waitingClient;
            waitingClient = null;
        }

        Match match = new Match(opponent, client);
        opponent.match = match;
        client.match = match;
        match.sendStart();
        log("匹配成功: " + opponent.name + " VS " + client.name);
    }

    private static final class Match {
        private final ClientHandler first;
        private final ClientHandler second;
        private int firstScore;
        private int secondScore;
        private boolean firstOver;
        private boolean secondOver;
        private boolean ended;

        private Match(ClientHandler first, ClientHandler second) {
            this.first = first;
            this.second = second;
        }

        private void sendStart() {
            first.send(startJson(1, second.name));
            second.send(startJson(2, first.name));
        }

        private String startJson(int playerId, String opponentName) {
            return "{\"type\":\"START\",\"playerId\":" + playerId
                    + ",\"opponentName\":" + Json.quote(opponentName)
                    + ",\"difficulty\":\"NORMAL\"}";
        }

        private void handle(ClientHandler sender, String message) {
            log("收到消息 " + sender.name + ": " + message);
            String type = Json.string(message, "type");
            if ("SCORE".equalsIgnoreCase(type)) {
                int score = Math.max(0, Json.integer(message, "score", 0));
                if (sender == first) {
                    firstScore = score;
                } else {
                    secondScore = score;
                }
                ClientHandler other = sender == first ? second : first;
                other.send("{\"type\":\"OPPONENT_SCORE\",\"score\":" + score + "}");
                return;
            }

            if ("GAME_OVER".equalsIgnoreCase(type)) {
                int score = Math.max(0, Json.integer(message, "score", 0));
                if (sender == first) {
                    firstScore = score;
                    firstOver = true;
                } else {
                    secondScore = score;
                    secondOver = true;
                }
                ClientHandler other = sender == first ? second : first;
                other.send("{\"type\":\"OPPONENT_GAME_OVER\",\"score\":" + score + "}");
                if (firstOver && secondOver) {
                    finish();
                }
            }
        }

        private void finish() {
            if (ended) {
                return;
            }
            ended = true;
            first.send(endJson(firstScore, secondScore, second.name));
            second.send(endJson(secondScore, firstScore, first.name));
            log("对战结束: " + first.name + "=" + firstScore
                    + ", " + second.name + "=" + secondScore);
        }

        private String endJson(int yourScore, int opponentScore, String opponentName) {
            String result;
            if (yourScore > opponentScore) {
                result = "WIN";
            } else if (yourScore < opponentScore) {
                result = "LOSE";
            } else {
                result = "DRAW";
            }
            return "{\"type\":\"MATCH_END\",\"yourScore\":" + yourScore
                    + ",\"opponentScore\":" + opponentScore
                    + ",\"opponentName\":" + Json.quote(opponentName)
                    + ",\"result\":\"" + result + "\"}";
        }

        private void disconnect(ClientHandler who) {
            if (ended) {
                return;
            }
            ended = true;
            ClientHandler other = who == first ? second : first;
            if (other != null) {
                other.send("{\"type\":\"OPPONENT_LEFT\",\"message\":\"对手已断开连接\"}");
            }
        }
    }

    private record CloudRank(String name, int score) {
    }

    private static final class Json {
        private static String string(String json, String key) {
            Pattern pattern = Pattern.compile("\"" + Pattern.quote(key)
                    + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");
            Matcher matcher = pattern.matcher(json);
            return matcher.find() ? unescape(matcher.group(1)) : null;
        }

        private static int integer(String json, String key, int defaultValue) {
            Pattern pattern = Pattern.compile("\"" + Pattern.quote(key)
                    + "\"\\s*:\\s*(-?\\d+)");
            Matcher matcher = pattern.matcher(json);
            if (!matcher.find()) {
                return defaultValue;
            }
            try {
                return Integer.parseInt(matcher.group(1));
            } catch (NumberFormatException e) {
                return defaultValue;
            }
        }

        private static String quote(String value) {
            if (value == null) {
                return "null";
            }
            StringBuilder result = new StringBuilder("\"");
            for (char c : value.toCharArray()) {
                switch (c) {
                    case '"' -> result.append("\\\"");
                    case '\\' -> result.append("\\\\");
                    case '\n' -> result.append("\\n");
                    case '\r' -> result.append("\\r");
                    case '\t' -> result.append("\\t");
                    default -> result.append(c);
                }
            }
            return result.append('"').toString();
        }

        private static String unescape(String value) {
            StringBuilder result = new StringBuilder();
            boolean escaped = false;
            for (int i = 0; i < value.length(); i++) {
                char c = value.charAt(i);
                if (escaped) {
                    switch (c) {
                        case 'n' -> result.append('\n');
                        case 'r' -> result.append('\r');
                        case 't' -> result.append('\t');
                        case '"' -> result.append('"');
                        case '\\' -> result.append('\\');
                        default -> result.append(c);
                    }
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else {
                    result.append(c);
                }
            }
            return result.toString();
        }
    }
}