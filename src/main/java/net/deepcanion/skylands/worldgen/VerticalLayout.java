package net.deepcanion.skylands.worldgen;

/** A resolved, immutable-during-play vertical layout. Registry bootstrap sets it
 * before generation; the synchronized layout registry sets it before client login. */
public final class VerticalLayout {
    private static volatile int offset;
    private static boolean worldLocked;
    private VerticalLayout() { }
    public static int validate(int value) {
        if (value < 0 || value > 1248 || value % 16 != 0)
            throw new IllegalArgumentException("Invalid Sky Lands vertical offset: " + value);
        return value;
    }
    public static synchronized void resolve(int value) {
        value = validate(value);
        if (worldLocked && offset != value) throw new IllegalStateException("Cannot replace the active Sky Lands world layout");
        offset = value;
    }
    public static synchronized void lockWorld() { worldLocked = true; }
    public static synchronized void unlockWorld() { worldLocked = false; }
    public static int offset() { return offset; }
    public static boolean trial() { return offset != 0; }
    public static int at(int originalY) { return originalY + offset; }
    public static int minIslandY() { return at(270); }
    public static int maxIslandY() { return at(510); }
    public static int biomeStartY() { return at(290); }
    public static int sampleY() { return at(350); }
    public static int splitY() { return at(240); }
    public static int fullLightY() { return at(224); }
    public static int buildTop() { return at(528); }
    public static int forTerrainTop(int top) {
        long needed = Math.max(112L, (long) top - 208L);
        if (needed > 1248L) throw new IllegalArgumentException("Terrain is too tall for the supported Sky Lands profile: " + top);
        return validate((int) ((needed + 15L) / 16L * 16L));
    }
}
