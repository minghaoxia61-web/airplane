package edu.hitsz.network;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 实验五云排行榜 HTTP 客户端：GET 查询、POST 上传。
 */
public final class CloudRankClient {

    private CloudRankClient() {
    }

    public static List<CloudRankEntry> fetchRanks(String host, int port)
            throws IOException {
        HttpURLConnection connection = open(host, port, "GET");
        try {
            int code = connection.getResponseCode();
            String body = readBody(code >= 400
                    ? connection.getErrorStream()
                    : connection.getInputStream());
            if (code < 200 || code >= 300) {
                throw new IOException("HTTP " + code + ": " + body);
            }
            List<CloudRankEntry> result = new ArrayList<>();
            JSONArray array = new JSONArray(body);
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                result.add(new CloudRankEntry(
                        item.optString("name", "玩家"),
                        item.optInt("score", 0)
                ));
            }
            return result;
        } catch (Exception e) {
            if (e instanceof IOException ioException) {
                throw ioException;
            }
            throw new IOException("云排行榜数据解析失败", e);
        } finally {
            connection.disconnect();
        }
    }

    public static void uploadRank(String host, int port, String name, int score)
            throws IOException {
        HttpURLConnection connection = open(host, port, "POST");
        try {
            JSONObject json = new JSONObject();
            json.put("name", name);
            json.put("score", score);
            byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
            connection.setDoOutput(true);
            connection.setFixedLengthStreamingMode(bytes.length);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (OutputStream output = connection.getOutputStream()) {
                output.write(bytes);
            }
            int code = connection.getResponseCode();
            String body = readBody(code >= 400
                    ? connection.getErrorStream()
                    : connection.getInputStream());
            if (code < 200 || code >= 300) {
                throw new IOException("HTTP " + code + ": " + body);
            }
        } catch (Exception e) {
            if (e instanceof IOException ioException) {
                throw ioException;
            }
            throw new IOException("上传云排行榜失败", e);
        } finally {
            connection.disconnect();
        }
    }

    private static HttpURLConnection open(String host, int port, String method)
            throws IOException {
        String normalized = host == null ? "" : host.trim();
        if (normalized.startsWith("http://")) {
            normalized = normalized.substring("http://".length());
        }
        if (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        URL url = new URL("http://" + normalized + ":" + port + "/api/ranks");
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(8000);
        connection.setRequestProperty("Accept", "application/json");
        return connection;
    }

    private static String readBody(InputStream input) throws IOException {
        if (input == null) {
            return "";
        }
        StringBuilder result = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                result.append(line);
            }
        }
        return result.toString();
    }
}