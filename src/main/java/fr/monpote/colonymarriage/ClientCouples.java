package fr.monpote.colonymarriage;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Ce que le client sait des couples (envoyé par le serveur). Aucune classe client ici : sans danger sur un serveur. */
public final class ClientCouples
{
    public record Entry(String dimension, int colony, int citizen, String player, boolean married)
    {
    }

    private static volatile Map<String, Entry> entries = Map.of();

    private ClientCouples()
    {
    }

    private static String key(final String dimension, final int colony, final int citizen)
    {
        return dimension + "|" + colony + "|" + citizen;
    }

    static void set(final List<Entry> list)
    {
        final Map<String, Entry> map = new HashMap<>();
        for (final Entry entry : list)
        {
            map.put(key(entry.dimension(), entry.colony(), entry.citizen()), entry);
        }
        entries = map;
    }

    public static Entry find(final ResourceKey<Level> dimension, final int colony, final int citizen)
    {
        return entries.get(key(dimension.location().toString(), colony, citizen));
    }
}
