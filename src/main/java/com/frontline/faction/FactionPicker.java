package com.frontline.faction;

/** Picks the opponent faction: always a different one when at least two exist. */
public final class FactionPicker {
    private FactionPicker() {}

    public static int normalize(int index, int count) {
        return count <= 0 ? 0 : Math.floorMod(index, count);
    }

    public static int enemyOf(int ownIndex, int count) {
        if (count <= 1) {
            return 0;
        }
        return (normalize(ownIndex, count) + 1) % count;
    }
}
