package edu.hitsz.network;

/**
 * 实验五网络配置默认值。
 * Android 模拟器访问宿主机使用 10.0.2.2；真机请填写电脑局域网 IP。
 */
public final class NetworkConfig {

    public static final String DEFAULT_HOST = "10.0.2.2";
    public static final int DEFAULT_BATTLE_PORT = 8888;
    public static final int DEFAULT_HTTP_PORT = 8080;

    private NetworkConfig() {
    }
}