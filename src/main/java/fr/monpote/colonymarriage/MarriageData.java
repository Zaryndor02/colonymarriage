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

    public record Couple(ResourceKey<Level> dimension, int colonyId, int citizenId, String name, boolean married)
    {
        boolean isWith(final ICitizen citizen)
        {
            return citizenId == citizen.getId()
              && colonyId == citizen.getColony().getID()
              && dimension.equals(citizen.getColony().getDimension());
        }
    }

    private final Map<UUID, Couple> couples = new HashMap<>();

    public static MarriageData get(final MinecraftServer server)
    {
        return server.overworld().getDataStorage()
          .computeIfAbsent(new SavedData.Factory<>(MarriageData::new, MarriageData::load), NAME);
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

    public void put(final UUID player, final ICitizen citizen, final boolean married)
    {
        couples.put(player, new Couple(citizen.getColony().getDimension(), citizen.getColony().getID(),
          citizen.getId(), citizen.getName(), married));
        setDirty();
    }

    public void remove(final UUID player)
    {
        if (couples.remove(player) != null)
        {
            setDirty();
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
            list.add(entry);
        });
        tag.put("couples", list);
        return tag;
    }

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
              entry.getBoolean("married")));
        }
        return data;
    }
}
