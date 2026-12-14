package edu.hitsz.prop;

import edu.hitsz.aircraft.HeroAircraft;

/**
 * 拓展功能：护盾道具
 * 拾取后为英雄机提供一层护盾，可抵挡下一次敌机子弹伤害（不损失生命、连击不清零）。
 * @author hitsz
 */
public class ShieldProp extends AbstractProp {

    public ShieldProp(int locationX, int locationY, int speedX, int speedY) {
        super(locationX, locationY, speedX, speedY);
    }

    @Override
    public void active() {
        HeroAircraft hero = HeroAircraft.getInstance();
        hero.activateShield();
        System.out.println("ShieldSupply active! Hero gets a shield.");
    }

}
