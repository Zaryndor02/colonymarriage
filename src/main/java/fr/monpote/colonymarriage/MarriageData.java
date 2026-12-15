package fr.monpote.colonymarriage;

import com.minecolonies.api.colony.ICitizen;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Les couples, sauvegardés avec le monde. Un joueur a au plus une partenaire, et inversement. */
public class MarriageData extends SavedData
{
    private static final String NAME = ColonyMarriage.MOD_ID;

    /**
     * @param birthAt    heure du monde de la naissance attendue, 0 si elle n'attend pas de bébé
     * @param nextBabyAt heure du monde avant laquelle on ne peut pas demander un autre bébé
     */
    public record Couple(ResourceKey<Level> dimension, int colonyId, int citizenId, String name, boolean married,
                         String playerName, long birthAt, long nextBabyAt, Appearance appearance)
    {
        boolean isWith(final ICitizen citizen)
        {
            return citizenId == citizen.getId()
              && colonyId == citizen.getColony().getID()
              && dimension.equals(citizen.getColony().getDimension());
        }

        boolean pregnant()
        {
            return birthAt > 0;
        }

        Couple withBirth(final long newBirthAt, final long newNextBabyAt)
        {
            return new Couple(dimension, colonyId, citizenId, name, married, playerName, newBirthAt, newNextBabyAt, appearance);
        }

        Couple withPlayerName(final String newPlayerName)
        {
            return new Couple(dimension, colonyId, citizenId, name, married, newPlayerName, birthAt, nextBabyAt, appearance);
        }

        Couple withAppearance(final Appearance newAppearance)
        {
            return new Couple(dimension, colonyId, citizenId, name, married, playerName, birthAt, nextBabyAt, newAppearance);
        }
    }

    private final Map<UUID, Couple> couples = new HashMap<>();

    public static MarriageData get(final MinecraftServer server)
    {
        return server.overworld().getDataStorage()
          .computeIfAbsent(new SavedData.Factory<>(MarriageData::new, MarriageData::load), NAME);
    }

    /** Copie des couples, pour pouvoir les parcourir pendant qu'on les modifie. */
    public Map<UUID, Couple> all()
    {
        return new HashMap<>(couples);
    }

    /** La partenaire du joueur, ou null. Oublie le couple si la colon n'existe plus. */
    public Couple coupleOf(final UUID player)
    {
        final Couple couple = couples.get(player);
        if (couple == null)
        {
            return null;
        }

        final IColony colony = IColonyManager.getInstance().getColonyByDimension(couple.colonyId(), couple.dimension());
        if (colony != null)
        {
            final ICitizenData citizen = colony.getCitizenManager().getCivilian(couple.citizenId());
            if (citizen == null)
            {
                remove(player);
                return null;
            }
        }
        return couple;
    }

    public boolean isTaken(final ICitizen citizen)
    {
        return couples.values().stream().anyMatch(couple -> couple.isWith(citizen));
    }

    /** Fiançailles ou mariage. Garde la grossesse en cours si c'est la même colon. */
    public void put(final UUID player, final ICitizen citizen, final boolean married, final String playerName)
    {
        final Couple old = couples.get(player);
        final boolean same = old != null && old.isWith(citizen);
        couples.put(player, new Couple(citizen.getColony().getDimension(), citizen.getColony().getID(),
          citizen.getId(), citizen.getName(), married, playerName,
          same ? old.birthAt() : 0L, same ? old.nextBabyAt() : 0L, same ? old.appearance() : Appearance.DEFAULT));
        changed(true);
    }

    public void remove(final UUID player)
    {
        if (couples.remove(player) != null)
        {
            changed(true);
        }
    }

    public void setBirth(final UUID player, final long birthAt, final long nextBabyAt)
    {
        final Couple couple = couples.get(player);
        if (couple != null)
        {
            couples.put(player, couple.withBirth(birthAt, nextBabyAt));
            changed(false);
        }
    }

    /** Seule une femme mariée peut être modifiée. Retourne false sinon. */
    public boolean setAppearance(final UUID player, final Appearance appearance)
    {
        final Couple couple = couples.get(player);
        if (couple == null || !couple.married())
        {
            return false;
        }
        couples.put(player, couple.withAppearance(appearance.clamped()));
        changed(true);
        return true;
    }

    /** Un joueur peut changer de pseudo : on met à jour ce que voient les autres. */
    public void refreshPlayerName(final UUID player, final String playerName)
    {
        final Couple couple = couples.get(player);
        if (couple != null && !playerName.equals(couple.playerName()))
        {
            couples.put(player, couple.withPlayerName(playerName));
            changed(true);
        }
    }

    private void changed(final boolean visible)
    {
        setDirty();
        if (visible)
        {
            MarriageNetwork.broadcast(ServerLifecycleHooks.getCurrentServer(), this);
        }
    }

    static void onCitizenDied(final ICitizen citizen)
    {
        final MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null)
        {
            return;
        }

        final MarriageData data = get(server);
        final List<UUID> widowed = new ArrayList<>();
        data.couples.forEach((player, couple) -> {
            if (couple.isWith(citizen))
            {
                widowed.add(player);
            }
        });

        for (final UUID id : widowed)
        {
            data.remove(id);
            final ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null)
            {
                player.sendSystemMessage(Component.translatable("colonymarriage.died", citizen.getName()));
            }
        }
    }

    @Override
    public CompoundTag save(final CompoundTag tag, final HolderLookup.Provider registries)
    {
        final ListTag list = new ListTag();
        couples.forEach((player, couple) -> {
            final CompoundTag entry = new CompoundTag();
            entry.putUUID("player", player);
            entry.putString("dimension", couple.dimension().location().toString());
            entry.putInt("colony", couple.colonyId());
            entry.putInt("citizen", couple.citizenId());
            entry.putString("name", couple.name());
            entry.putBoolean("married", couple.married());
            entry.putString("playerName", couple.playerName());
            entry.putLong("birthAt", couple.birthAt());
            entry.putLong("nextBabyAt", couple.nextBabyAt());
            entry.putFloat("height", couple.appearance().height());
            entry.putFloat("width", couple.appearance().width());
            entry.putFloat("bust", couple.appearance().bust());
            list.add(entry);
        });
        tag.put("couples", list);
        return tag;
    }

    /** Relit aussi les couples des versions précédentes, qui n'avaient ni pseudo, ni grossesse, ni apparence. */
    private static MarriageData load(final CompoundTag tag, final HolderLookup.Provider registries)
    {
        final MarriageData data = new MarriageData();
        final ListTag list = tag.getList("couples", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++)
        {
            final CompoundTag entry = list.getCompound(i);
            data.couples.put(entry.getUUID("player"), new Couple(
              ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(entry.getString("dimension"))),
              entry.getInt("colony"),
              entry.getInt("citizen"),
              entry.getString("name"),
              entry.getBoolean("married"),
              entry.getString("playerName"),
              entry.getLong("birthAt"),
              entry.getLong("nextBabyAt"),
              entry.contains("height")
                ? new Appearance(entry.getFloat("height"), entry.getFloat("width"), entry.getFloat("bust")).clamped()
                : Appearance.DEFAULT));
        }
        return data;
    }
}
