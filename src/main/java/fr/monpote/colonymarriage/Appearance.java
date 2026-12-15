package fr.monpote.colonymarriage;

/** Les réglages d'apparence de la femme du joueur. Les limites gardent un corps proportionné. */
public record Appearance(float height, float width, float bust)
{
    public static final float MIN_HEIGHT = 0.90f;
    public static final float MAX_HEIGHT = 1.10f;
    public static final float MIN_WIDTH = 0.85f;
    public static final float MAX_WIDTH = 1.15f;
    public static final float MAX_BUST = 1.0f;

    public static final Appearance DEFAULT = new Appearance(1.0f, 1.0f, 0.0f);

    /** Ramène chaque valeur dans ses limites (le serveur ne fait jamais confiance au client). */
    public Appearance clamped()
    {
        if (Float.isNaN(height) || Float.isNaN(width) || Float.isNaN(bust))
        {
            return DEFAULT;
        }
        return new Appearance(
          Math.max(MIN_HEIGHT, Math.min(MAX_HEIGHT, height)),
          Math.max(MIN_WIDTH, Math.min(MAX_WIDTH, width)),
          Math.max(0.0f, Math.min(MAX_BUST, bust)));
    }

    public boolean isDefault()
    {
        return equals(DEFAULT);
    }
}
