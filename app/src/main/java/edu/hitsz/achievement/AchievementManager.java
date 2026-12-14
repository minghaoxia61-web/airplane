package edu.hitsz.achievement;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

/**
 * 拓展功能：成就系统管理类（单例）
 *
 * 设计说明：
 * - 游戏逻辑帧中只做"事件上报"（击杀/得分/对局结束），成就判定由本类统一完成，
 *   与游戏主循环解耦（符合单一职责）；
 * - 成就解锁状态用 SharedPreferences 持久化，跨对局累计；
 * - 游戏逻辑运行在子线程，而 Toast 属于 UI 操作：本类自带主线程 Handler
 *   （实验三 Handler 知识点的复用），子线程上报事件后由主线程弹出提示。
 */
public class AchievementManager {

    private static final String TAG = "Achievement";
    private static final String PREFS_NAME = "achievements";

    private static volatile AchievementManager instance;

    private final Context appContext;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    /** 累计统计（跨对局持久化由 SharedPreferences 完成，内存中缓存便于判定） */
    private int totalKills;
    private int totalBossKills;
    private int bestCombo;
    private int bestScore;

    private final SharedPreferences prefs;

    private AchievementManager(Context context) {
        this.appContext = context.getApplicationContext();
        this.prefs = this.appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        totalKills = prefs.getInt("totalKills", 0);
        totalBossKills = prefs.getInt("totalBossKills", 0);
        bestCombo = prefs.getInt("bestCombo", 0);
        bestScore = prefs.getInt("bestScore", 0);
    }

    /** 单例：全局唯一的成就管理器 */
    public static AchievementManager getInstance(Context context) {
        if (instance == null) {
            synchronized (AchievementManager.class) {
                if (instance == null) {
                    instance = new AchievementManager(context);
                }
            }
        }
        return instance;
    }

    //***********************
    //      事件上报接口（游戏子线程调用）
    //***********************

    /**
     * 击落敌机事件。
     * @param isBoss 是否为 Boss 机
     * @param combo  当前连击数
     */
    public void onKill(boolean isBoss, int combo) {
        totalKills++;
        if (isBoss) {
            totalBossKills++;
        }
        if (combo > bestCombo) {
            bestCombo = combo;
        }
        persistStats();
        checkAndUnlock();
    }

    /**
     * 分数变化事件（用于单局得分类成就）。
     */
    public void onScore(int score) {
        if (score > bestScore) {
            bestScore = score;
            persistStats();
            checkAndUnlock();
        }
    }

    /**
     * 对局结束事件。
     */
    public void onGameOver(int score, int maxCombo) {
        if (maxCombo > bestCombo) {
            bestCombo = maxCombo;
        }
        if (score > bestScore) {
            bestScore = score;
        }
        persistStats();
        checkAndUnlock();
    }

    //***********************
    //      成就定义与判定
    //***********************

    /** 单条成就定义：id 用于持久化，title/desc 用于提示展示 */
    private static final String[][] ACHIEVEMENTS = {
            {"first_blood", "首战告捷", "累计击落 1 架敌机"},
            {"kills_50", "渐入佳境", "累计击落 50 架敌机"},
            {"kills_200", "王牌飞行员", "累计击落 200 架敌机"},
            {"first_boss", "Boss猎人", "击落 1 架 Boss 机"},
            {"boss_5", "Boss克星", "击落 5 架 Boss 机"},
            {"combo_10", "十连击", "单局达成 10 连击"},
            {"combo_20", "势不可挡", "单局达成 20 连击"},
            {"score_1000", "千分俱乐部", "单局得分突破 1000"},
    };

    /** 判定某条成就是否已达成（按 id 匹配统计值） */
    private boolean achieved(String id) {
        switch (id) {
            case "first_blood": return totalKills >= 1;
            case "kills_50": return totalKills >= 50;
            case "kills_200": return totalKills >= 200;
            case "first_boss": return totalBossKills >= 1;
            case "boss_5": return totalBossKills >= 5;
            case "combo_10": return bestCombo >= 10;
            case "combo_20": return bestCombo >= 20;
            case "score_1000": return bestScore >= 1000;
            default: return false;
        }
    }

    private void checkAndUnlock() {
        java.util.Set<String> unlocked = prefs.getStringSet("unlocked", new java.util.HashSet<>());
        for (String[] a : ACHIEVEMENTS) {
            String id = a[0];
            if (!unlocked.contains(id) && achieved(id)) {
                // 写入新的解锁集合
                java.util.Set<String> updated = new java.util.HashSet<>(unlocked);
                updated.add(id);
                prefs.edit().putStringSet("unlocked", updated).apply();
                Log.i(TAG, "成就解锁: " + a[1] + " (" + a[2] + ")");
                // Toast 属于 UI 操作：从游戏子线程切回主线程弹出（Handler 知识点复用）
                mainHandler.post(() -> Toast.makeText(appContext,
                        "[成就解锁] " + a[1] + "：" + a[2], Toast.LENGTH_LONG).show());
            }
        }
    }

    private void persistStats() {
        prefs.edit()
                .putInt("totalKills", totalKills)
                .putInt("totalBossKills", totalBossKills)
                .putInt("bestCombo", bestCombo)
                .putInt("bestScore", bestScore)
                .apply();
    }

    /** 已解锁成就数（供后续成就列表页使用） */
    public int getUnlockedCount() {
        return prefs.getStringSet("unlocked", new java.util.HashSet<>()).size();
    }
}
