package net.deepcanion.skylands.client;

/** No Minecraft or client-only classes: safe to use in common config definitions. */
public enum XaeroLayerMode {
    SURFACE, SKY, AUTOMATIC;
    public XaeroLayerMode next() {
        return switch (this) { case AUTOMATIC -> SURFACE; case SURFACE -> SKY; case SKY -> AUTOMATIC; };
    }
}
