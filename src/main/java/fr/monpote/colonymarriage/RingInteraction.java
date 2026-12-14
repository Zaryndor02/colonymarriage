package fr.monpote.colonymarriage;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Clic droit sur une colon avec un anneau en main. */
public final class RingInteraction
{
    private RingInteraction()
    {
    }

    public static void onInteract(final PlayerInteractEvent.EntityInteractSpecific event)
    {
        final ItemStack stack = event.getItemStack();
        final boolean engagement = stack.is(ColonyMarriage.ENGAGEMENT_RING.get());
        final boolean wedding = stack.is(ColonyMarriage.WEDDING_RING.get());
        if ((!engagement && !wedding) || !(event.getTarget() instanceof AbstractEntityCitizen citizen))
        {
            return;
        }

        // On bloque la fenêtre de MineColonies, des deux côtés.
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));

        if (!(event.getEntity() instanceof ServerPlayer player))
        {
            return;
        }

        final ICitizenData data = citizen.getCitizenData();
        if (data == null)
        {
            return;
        }

        if (data.isChild())
        {
            tell(player, "colonymarriage.child", data.getName());
        }
        else if (!data.isFemale())
        {
            tell(player, "colonymarriage.not_female", data.getName());
        }
        else if (!data.getColony().getPermissions().getRank(player).isColonyManager())
        {
            tell(player, "colonymarriage.not_your_colony", data.getName());
        }
        else if (engagement)
        {
            engage(player, citizen, data, stack);
        }
        else
        {
            marry(player, citizen, data, stack);
        }
    }

    private static void engage(final ServerPlayer player, final Entity entity, final ICitizenData data, final ItemStack ring)
    {
        final MarriageData marriages = MarriageData.get(player.server);
        final MarriageData.Couple couple = marriages.coupleOf(player.getUUID());
        if (couple != null)
        {
            tell(player, couple.married() ? "colonymarriage.already_married" : "colonymarriage.already_engaged", couple.name());
        }
        else if (marriages.isTaken(data))
        {
            tell(player, "colonymarriage.taken", data.getName());
        }
        else
        {
            marriages.put(player.getUUID(), data, false);
            celebrate(player, entity, ring, "colonymarriage.engaged", data.getName());
        }
    }

    private static void marry(final ServerPlayer player, final Entity entity, final ICitizenData data, final ItemStack ring)
    {
        final MarriageData marriages = MarriageData.get(player.server);
        final MarriageData.Couple couple = marriages.coupleOf(player.getUUID());
        if (couple == null || !couple.isWith(data))
        {
            tell(player, "colonymarriage.not_your_fiancee", data.getName());
        }
        else if (couple.married())
        {
            tell(player, "colonymarriage.already_married", couple.name());
        }
        else
        {
            marriages.put(player.getUUID(), data, true);
            celebrate(player, entity, ring, "colonymarriage.married", data.getName());
        }
    }

    private static void celebrate(final ServerPlayer player, final Entity entity, final ItemStack ring,
      final String message, final String name)
    {
        ring.shrink(1);
        player.serverLevel().sendParticles(ParticleTypes.HEART,
          entity.getX(), entity.getY() + 1.8, entity.getZ(), 12, 0.5, 0.4, 0.5, 0.0);
        player.serverLevel().playSound(null, entity.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0f, 1.2f);
        player.sendSystemMessage(Component.translatable(message, name));
    }

    private static void tell(final ServerPlayer player, final String key, final String name)
    {
        player.displayClientMessage(Component.translatable(key, name), true);
    }
}
