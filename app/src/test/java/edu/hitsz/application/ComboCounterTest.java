package edu.hitsz.application;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * 拓展功能：连击计分单元测试。
 * 验证连击累计、时间窗口中断、受击清零与得分倍率档位。
 */
public class ComboCounterTest {

    @Test
    public void 连续击杀累计连击() {
        ComboCounter counter = new ComboCounter();
        long t = 1000;
        counter.onKill(t);
        counter.onKill(t + 1000);
        counter.onKill(t + 2000);
        assertEquals(3, counter.getCombo());
    }

    @Test
    public void 超过时间窗口连击重新计数() {
        ComboCounter counter = new ComboCounter();
        counter.onKill(1000);
        counter.onKill(2000);
        // 距上次击杀超过 3 秒窗口，连击从 1 重新开始
        counter.onKill(1000 + 3001 + 1000);
        assertEquals(1, counter.getCombo());
    }

    @Test
    public void 受击清零连击() {
        ComboCounter counter = new ComboCounter();
        counter.onKill(1000);
        counter.onKill(1500);
        counter.onKill(2000);
        counter.onHeroHit();
        assertEquals(0, counter.getCombo());
    }

    @Test
    public void 受击清零后再次击杀从1开始() {
        ComboCounter counter = new ComboCounter();
        counter.onKill(1000);
        counter.onKill(1500);
        counter.onHeroHit();
        counter.onKill(3000);
        assertEquals(1, counter.getCombo());
    }

    @Test
    public void 倍率档位为x1_x2_x3封顶() {
        ComboCounter counter = new ComboCounter();
        long t = 1000;
        // 0 连击：x1
        assertEquals(1, counter.getMultiplier());
        // 5 连击：x2
        for (int i = 0; i < 5; i++) {
            counter.onKill(t);
            t += 500;
        }
        assertEquals(5, counter.getCombo());
        assertEquals(2, counter.getMultiplier());
        // 10 连击：x3
        for (int i = 0; i < 5; i++) {
            counter.onKill(t);
            t += 500;
        }
        assertEquals(10, counter.getCombo());
        assertEquals(3, counter.getMultiplier());
        // 15 连击：仍然封顶 x3
        for (int i = 0; i < 5; i++) {
            counter.onKill(t);
            t += 500;
        }
        assertEquals(15, counter.getCombo());
        assertEquals(3, counter.getMultiplier());
    }

    @Test
    public void 历史最高连击不受清零影响() {
        ComboCounter counter = new ComboCounter();
        long t = 1000;
        for (int i = 0; i < 7; i++) {
            counter.onKill(t);
            t += 500;
        }
        counter.onHeroHit();
        assertEquals(7, counter.getMaxCombo());
    }

    @Test
    public void 连击达到阈值进入火热状态() {
        ComboCounter counter = new ComboCounter();
        long t = 1000;
        // 9 连击：未达火热阈值
        for (int i = 0; i < 9; i++) {
            counter.onKill(t);
            t += 500;
        }
        assertEquals(9, counter.getCombo());
        assertEquals(false, counter.isHotStreak());
        // 第 10 连击：进入火热状态
        counter.onKill(t);
        assertEquals(10, counter.getCombo());
        assertEquals(true, counter.isHotStreak());
    }

    @Test
    public void 受击清零后退出火热状态() {
        ComboCounter counter = new ComboCounter();
        long t = 1000;
        for (int i = 0; i < 12; i++) {
            counter.onKill(t);
            t += 500;
        }
        assertEquals(true, counter.isHotStreak());
        counter.onHeroHit();
        assertEquals(false, counter.isHotStreak());
    }
}
