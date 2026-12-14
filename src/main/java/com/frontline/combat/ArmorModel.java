package com.frontline.combat;

/**
 * Armor is a separate layer in front of HP (MASTER_SPEC 6.1). While armor remains it absorbs a share of
 * every hit and loses that amount. Values are on the FL 0-100 HP scale.
 */
public final class ArmorModel {
    private final double absorbRatio;
    private double armor;

    public ArmorModel(int maxArmor, double absorbRatio) {
        if (maxArmor < 0 || absorbRatio < 0 || absorbRatio > 1) {
            throw new IllegalArgumentException("invalid armor values");
        }
        this.armor = maxArmor;
        this.absorbRatio = absorbRatio;
    }

    public static ArmorModel standard(int maxArmor) {
        return new ArmorModel(maxArmor, 0.5);
    }

    public int armor() {
        return (int) Math.ceil(armor);
    }

    /** @return damage that still reaches HP after the armor absorbed its share. */
    public double absorb(double flDamage) {
        if (flDamage <= 0 || armor <= 0) {
            return Math.max(0.0, flDamage);
        }
        double absorbed = Math.min(armor, flDamage * absorbRatio);
        armor -= absorbed;
        return flDamage - absorbed;
    }
}
