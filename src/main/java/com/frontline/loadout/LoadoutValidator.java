package com.frontline.loadout;

/** Server-side loadout check: a client may only request a primary weapon the class actually offers. */
public final class LoadoutValidator {
    private LoadoutValidator() {}

    public static boolean isValid(ClassDefinition cls, String primaryId) {
        return cls != null && primaryId != null && cls.primaries().contains(primaryId);
    }
}
