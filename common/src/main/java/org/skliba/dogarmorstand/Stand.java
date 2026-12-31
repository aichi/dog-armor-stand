package org.skliba.dogarmorstand;

/** Platform-independent identifiers, model alignment and interaction rules. */
public final class Stand {
    public static final String NAMESPACE = "dogarmorstand";
    public static final String PATH = "dog_armor_stand";
    public static final String ID = NAMESPACE + ":" + PATH;
    public static final String TRANSLATION = "block." + NAMESPACE + "." + PATH;
    public static final float ARMOR_HEIGHT = 3f / 16;

    public enum Action { INSERT, TAKE, NONE }

    public static Action action(boolean occupied, boolean holdingArmor, boolean emptyMainHand) {
        if (!occupied && holdingArmor) return Action.INSERT;
        if (occupied && emptyMainHand) return Action.TAKE;
        return Action.NONE;
    }

    private Stand() {}
}
