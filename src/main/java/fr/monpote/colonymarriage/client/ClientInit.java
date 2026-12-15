package fr.monpote.colonymarriage.client;

import com.minecolonies.api.entity.ModEntities;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.mojang.blaze3d.platform.InputConstants;
import fr.monpote.colonymarriage.Appearance;
import fr.monpote.colonymarriage.ClientCouples;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/** Tout ce qui n'existe que côté client : touche, menu, taille/carrure et poitrine. Chargé seulement sur un client. */
public final class ClientInit
{
    private static final KeyMapping APPEARANCE_KEY =
      new KeyMapping("key.colonymarriage.appearance", InputConstants.KEY_K, "key.categories.colonymarriage");

    /** Colons dont l'échelle a été modifiée pendant ce rendu (pour la défaire ensuite). */
    private static final Set<Object> SCALED = Collections.newSetFromMap(new IdentityHashMap<>());

    private ClientInit()
    {
    }

    public static void init(final IEventBus modBus)
    {
        modBus.addListener(ClientInit::registerKeys);
        modBus.addListener(ClientInit::addLayers);
        NeoForge.EVENT_BUS.addListener(ClientInit::onClientTick);
        NeoForge.EVENT_BUS.addListener(ClientInit::onRenderPre);
        NeoForge.EVENT_BUS.addListener(ClientInit::onRenderPost);
    }

    /** Les réglages d'un colon, ou null s'il n'est ni fiancé ni marié à un joueur. */
    static Appearance appearanceOf(final AbstractEntityCitizen citizen)
    {
        final ClientCouples.Entry entry = entryOf(citizen);
        return entry == null ? null : entry.appearance();
    }

    private static ClientCouples.Entry entryOf(final AbstractEntityCitizen citizen)
    {
        return ClientCouples.find(citizen.level().dimension(),
          citizen.getCitizenColonyHandler().getColonyId(), citizen.getCivilianID());
    }

    private static void registerKeys(final RegisterKeyMappingsEvent event)
    {
        event.register(APPEARANCE_KEY);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addLayers(final EntityRenderersEvent.AddLayers event)
    {
        final Object renderer = event.getRenderer((EntityType) ModEntities.CITIZEN);
        if (renderer instanceof LivingEntityRenderer living)
        {
            living.addLayer(new BustLayer(living));
        }
    }

    private static void onClientTick(final ClientTickEvent.Post event)
    {
        while (APPEARANCE_KEY.consumeClick())
        {
            final Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null || mc.screen != null)
            {
                continue;
            }

            if (mc.crosshairPickEntity instanceof AbstractEntityCitizen citizen)
            {
                final ClientCouples.Entry entry = entryOf(citizen);
                if (entry != null && entry.married() && entry.player().equals(mc.player.getGameProfile().getName()))
                {
                    mc.setScreen(new AppearanceScreen(citizen, entry));
                    continue;
                }
            }
            mc.player.displayClientMessage(Component.translatable("colonymarriage.screen.look_at_wife"), true);
        }
    }

    private static void onRenderPre(final RenderLivingEvent.Pre<?, ?> event)
    {
        if (event.getEntity() instanceof AbstractEntityCitizen citizen)
        {
            final Appearance appearance = appearanceOf(citizen);
            if (appearance != null && (appearance.width() != 1.0f || appearance.height() != 1.0f))
            {
                event.getPoseStack().pushPose();
                event.getPoseStack().scale(appearance.width(), appearance.height(), appearance.width());
                SCALED.add(citizen);
            }
        }
    }

    private static void onRenderPost(final RenderLivingEvent.Post<?, ?> event)
    {
        if (SCALED.remove(event.getEntity()))
        {
            event.getPoseStack().popPose();
        }
    }
}
