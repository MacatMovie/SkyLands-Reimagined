package net.deepcanion.skylands.compat;

/** Exact inspected NeoForge 1.21.1 binaries only. Keep the early Mixin gate,
 * runtime eligibility and startup diagnostics on this same policy. */
public final class ScalableLuxVersions {
    public static final String RELEASE = "0.1.0.1+neoforge.1cb1e91";
    public static final String ALPHA = "0.3.0-alpha.0.8+1.21.1";
    private ScalableLuxVersions() { }
    public static boolean supported(String version) {
        return RELEASE.equals(version) || ALPHA.equals(version);
    }
}
