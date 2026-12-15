package fr.monpote.colonymarriage;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.HiringMode;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.managers.interfaces.ICitizenManager;
import com.minecolonies.core.colony.buildings.modules.LivingBuildingModule;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingTownHall;
import com.minecolonies.core.colony.eventhooks.citizenEvents.CitizenBornEvent;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static com.minecolonies.api.util.constant.StatisticsConstants.BIRTH;

/** Les bébés : on demande avec un gâteau, le bébé naît après un délai dans une maison de la colonie. */
public final class Births
{
    /** Délai entre la demande et la naissance : 3 minutes. */
    private static final long BIRTH_DELAY = 3 * 60 * 20L;

    /** Délai avant de pouvoir demander un autre bébé, une fois le premier né : 20 minutes. */
    private static final long BABY_COOLDOWN = 20 * 60 * 20L;

    /** Joueurs déjà prévenus que leur bébé attend un lit (pour ne pas répéter le message). */
    private static final Set<UUID> WARNED = new HashSet<>();

    private Births()
    {
    }

    /** Clic droit avec un gâteau sur sa femme. */
    public static void request(final ServerPlayer player, final Entity entity, final ICitizenData wife, final ItemStack cake)
    {
        final MarriageData data = MarriageData.get(player.server);
        final MarriageData.Couple couple = data.coupleOf(player.getUUID());
        if (couple == null || !couple.isWith(wife) || !couple.married())
        {
            return;
        }

        final long now = player.server.overworld().getGameTime();
        final IColony colony = wife.getColony();

        if (couple.pregnant())
        {
            warn(player, "colonymarriage.baby.already", wife.getName());
        }
        else if (now < couple.nextBabyAt())
        {
            final long minutes = Math.max(1, (couple.nextBabyAt() - now + 1199) / 1200);
            warn(player, "colonymarriage.baby.cooldown", minutes);
        }
        else if (blocker(colony) != null)
        {
            warn(player, blocker(colony));
        }
        else if (findHome(colony, wife) == null)
        {
            warn(player, "colonymarriage.baby.no_bed");
        }
        else
        {
            data.setBirth(player.getUUID(), now + BIRTH_DELAY, couple.nextBabyAt());
            WARNED.remove(player.getUUID());
            if (!player.getAbilities().instabuild)
            {
                cake.shrink(1);
            }
            player.serverLevel().sendParticles(ParticleTypes.HEART,
              entity.getX(), entity.getY() + 1.8, entity.getZ(), 8, 0.5, 0.4, 0.5, 0.0);
            player.serverLevel().playSound(null, entity.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0f, 1.4f);
            player.sendSystemMessage(Component.translatable("colonymarriage.baby.asked", wife.getName()));
        }
    }

    /** Toutes les 5 secondes, regarde si un bébé doit naître. */
    public static void onServerTick(final ServerTickEvent.Post event)
    {
        final MinecraftServer server = event.getServer();
        if (server.getTickCount() % 100 != 0)
        {
            return;
        }

        final MarriageData data = MarriageData.get(server);
        final long now = server.overworld().getGameTime();
        data.all().forEach((playerId, couple) -> {
            if (couple.pregnant() && now >= couple.birthAt())
            {
                tryBirth(server, data, playerId, couple, now);
            }
        });
    }

    private static void tryBirth(final MinecraftServer server, final MarriageData data, final UUID playerId,
      final MarriageData.Couple couple, final long now)
    {
        final IColony colony = IColonyManager.getInstance().getColonyByDimension(couple.colonyId(), couple.dimension());
        if (colony == null)
        {
            return;
        }

        final ICitizenData wife = colony.getCitizenManager().getCivilian(couple.citizenId());
        if (wife == null)
        {
            data.remove(playerId);
            return;
        }

        final ServerPlayer player = server.getPlayerList().getPlayer(playerId);
        final IBuilding home = blocker(colony) == null ? findHome(colony, wife) : null;
        if (home == null)
        {
            // Pas de place pour l'instant : on réessaie plus tard, en prévenant une seule fois.
            if (player != null && WARNED.add(playerId))
            {
                player.sendSystemMessage(Component.translatable("colonymarriage.baby.waiting", wife.getName()));
            }
            return;
        }

        final ICitizenData child = giveBirth(colony, wife, home, couple.playerName());
        data.setBirth(playerId, 0L, now + BABY_COOLDOWN);
        WARNED.remove(playerId);
        if (player != null)
        {
            player.sendSystemMessage(Component.translatable("colonymarriage.baby.born", wife.getName(), child.getName()));
        }
    }

    /** Même déroulé que la naissance de MineColonies, avec ta femme et toi comme parents. */
    private static ICitizenData giveBirth(final IColony colony, final ICitizenData wife, final IBuilding home, final String playerName)
    {
        final Random random = new Random();
        final ICitizenManager citizens = colony.getCitizenManager();
        final LivingBuildingModule module = home.getFirstModuleOccurance(LivingBuildingModule.class);

        final ICitizenData child = citizens.createAndRegisterCivilianData();
        child.getCitizenSkillHandler().init(colony, wife, null, random);
        child.setIsChild(true);

        child.addSiblings(wife.getChildren().toArray(new Integer[0]));
        wife.addChildren(child.getId());
        child.setParents(wife.getName(), playerName);
        child.generateName(random, wife.getName(), playerName, colony.getCitizenNameFile());
        module.assignCitizen(child);

        for (final int sibling : child.getSiblings())
        {
            final ICitizenData siblingData = citizens.getCivilian(sibling);
            if (siblingData != null)
            {
                siblingData.addSiblings(child.getId());
            }
        }

        child.setSuffix(wife.getTextureSuffix());
        citizens.spawnOrCreateCitizen(child, colony.getWorld(), home.getPosition());
        child.setHeightModifier(((wife.getHeightModifier() + 1.0) / 2.0 + 1.0) / 2.0 + 0.047 * random.nextGaussian());
        wife.markDirty(0);
        child.markDirty(0);

        colony.getEventDescriptionManager().addEventDescription(new CitizenBornEvent(home.getPosition(), child.getName()));
        colony.getStatisticsManager().increment(BIRTH, colony.getDay());
        return child;
    }

    /** Clé du message si la colonie ne peut pas accueillir de bébé, sinon null. */
    private static String blocker(final IColony colony)
    {
        if (!colony.getSettings().getSetting(BuildingTownHall.MOVE_IN).getValue())
        {
            return "colonymarriage.baby.no_move_in";
        }
        if (colony.getCitizenManager().getCurrentCitizenCount() >= colony.getCitizenManager().getMaxCitizens())
        {
            return "colonymarriage.baby.colony_full";
        }
        return null;
    }

    /** Sa maison si elle a un lit libre, sinon n'importe quelle maison avec un lit libre. */
    private static IBuilding findHome(final IColony colony, final ICitizenData wife)
    {
        final IBuilding own = wife.getHomeBuilding();
        if (hasSpareBed(own))
        {
            return own;
        }
        return colony.getServerBuildingManager().getHouseWithSpareBed();
    }

    private static boolean hasSpareBed(final IBuilding building)
    {
        if (building == null || !building.hasModule(LivingBuildingModule.class))
        {
            return false;
        }
        final LivingBuildingModule module = building.getFirstModuleOccurance(LivingBuildingModule.class);
        return !HiringMode.LOCKED.equals(module.getHiringMode()) && !module.isFull();
    }

    private static void warn(final ServerPlayer player, final String key, final Object... args)
    {
        player.displayClientMessage(Component.translatable(key, args), true);
    }
}
