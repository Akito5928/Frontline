package com.frontline.combat;

/** FL shows HP on a 0-100 scale. Minecraft HP (20) is kept so TACZ damage values stay balanced; 1 MC HP = 5 FL HP. */
public final class HealthScale {
    public static final double FL_PER_MC = 5.0;

    private HealthScale() {}

    public static int toFl(double mcHealth, double mcMaxHealth) {
        if (mcMaxHealth <= 0) {
            return 0;
        }
        return (int) Math.ceil(Math.max(0.0, Math.min(mcHealth, mcMaxHealth)) / mcMaxHealth * 100.0);
    }
}
