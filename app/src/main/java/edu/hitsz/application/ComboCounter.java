package edu.hitsz.application;

/**
 * 拓展功能：连击计分计数器（纯逻辑，可单元测试）
 *
 * 规则：
 * - 击落敌机时连击 +1，要求两次击杀间隔不超过 COMBO_WINDOW_MS，否则连击重新从 1 开始；
 * - 英雄机受到任何伤害时连击清零；
 * - 得分倍率：每累计 5 连击提升 1 倍，上限 COMBO_MAX_MULTIPLIER（x3）。
 *
 * 供 BaseGame 在逻辑帧中调用，与 UI 完全解耦。
 */
public class ComboCounter {

    /** 连击有效窗口：超过该时长没有新击杀则连击中断 */
    public static final long COMBO_WINDOW_MS = 3000;
    /** 每多少连击提升一档倍率 */
    public static final int MULTIPLIER_STEP = 5;
    /** 倍率上限 */
    public static final int MAX_MULTIPLIER = 3;
    /** 拓展：连击火热阈值，达到后击落任意敌机必掉高级道具 */
    public static final int HOT_STREAK_THRESHOLD = 10;

    private int combo;
    private long lastKillTime;
    private int maxCombo;

    /**
     * 击落敌机时调用。若距上次击杀超过有效窗口则连击重新计数。
     */
    public void onKill(long now) {
        if (combo > 0 && now - lastKillTime <= COMBO_WINDOW_MS) {
            combo++;
        } else {
            combo = 1;
        }
        lastKillTime = now;
        if (combo > maxCombo) {
            maxCombo = combo;
        }
    }

    /**
     * 英雄机受击时调用：连击清零。
     */
    public void onHeroHit() {
        combo = 0;
    }

    /** 当前连击数 */
    public int getCombo() {
        return combo;
    }

    /** 本局历史最高连击（供成就系统统计） */
    public int getMaxCombo() {
        return maxCombo;
    }

    /**
     * 当前得分倍率：combo 0-4 → x1，5-9 → x2，10+ → x3（封顶）。
     */
    public int getMultiplier() {
        if (combo <= 0) {
            return 1;
        }
        int multiplier = 1 + combo / MULTIPLIER_STEP;
        return Math.min(multiplier, MAX_MULTIPLIER);
    }

    /**
     * 拓展：连击火热状态（连击达到 HOT_STREAK_THRESHOLD）。
     * 火热期间击落任意敌机必掉高级道具，与道具掉落系统联动。
     */
    public boolean isHotStreak() {
        return combo >= HOT_STREAK_THRESHOLD;
    }
}
