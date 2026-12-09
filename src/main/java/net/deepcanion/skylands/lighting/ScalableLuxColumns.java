package net.deepcanion.skylands.lighting;

import java.util.BitSet;

/** A skylight decrease can affect neighbouring columns, not only the edited one.
 * Bound refresh work to this native chunk. Cross-chunk revocation is deliberately
 * not attempted by a separate engine call. */
public final class ScalableLuxColumns {
    private ScalableLuxColumns() { }
    public static void addAffected(BitSet columns, int localX, int localZ) {
        int radius = 15;
        for (int z = Math.max(0, localZ - radius); z <= Math.min(15, localZ + radius); z++) {
            int dx = radius - Math.abs(z - localZ);
            int first = Math.max(0, localX - dx), last = Math.min(15, localX + dx);
            columns.set((z << 4) + first, (z << 4) + last + 1);
        }
    }
}
