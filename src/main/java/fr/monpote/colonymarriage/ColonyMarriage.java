package fr.monpote.colonymarriage;

import com.minecolonies.api.IMinecoloniesAPI;
import com.minecolonies.api.eventbus.events.colony.citizens.CitizenDiedModEvent;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(ColonyMarriage.MOD_ID)
public class ColonyMarriage
{
    public static final String MOD_ID = "colonymarriage";

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);

    public static final DeferredItem<Item> ENGAGEMENT_RING =
      ITEMS.registerSimpleItem("engagement_ring", new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> WEDDING_RING =
      ITEMS.registerSimpleItem("wedding_ring", new Item.Properties().stacksTo(16));

    public ColonyMarriage(final IEventBus modBus)
    {
        ITEMS.register(modBus);
        modBus.addListener(this::addToCreativeTab);
        modBus.addListener(this::setup);
        modBus.addListener(MarriageNetwork::register);

        NeoForge.EVENT_BUS.addListener(RingInteraction::onInteract);
        NeoForge.EVENT_BUS.addListener(MarriageCommand::register);
        NeoForge.EVENT_BUS.addListener(MarriageNetwork::onLogin);
        NeoForge.EVENT_BUS.addListener(Births::onServerTick);

        if (FMLEnvironment.dist == Dist.CLIENT)
        {
            fr.monpote.colonymarriage.client.ClientInit.init(modBus);
        }
    }

    private void setup(final FMLCommonSetupEvent event)
    {
        // Si la colon meurt, le joueur redevient libre. MineColonies réutilise les numéros
        // des colons : sans ça, un nouveau colon pourrait "hériter" du mariage.
        event.enqueueWork(() -> IMinecoloniesAPI.getInstance().getEventBus()
          .subscribe(CitizenDiedModEvent.class, died -> MarriageData.onCitizenDied(died.getCitizen())));
    }

    private void addToCreativeTab(final BuildCreativeModeTabContentsEvent event)
    {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES)
        {
            event.accept(ENGAGEMENT_RING.get());
            event.accept(WEDDING_RING.get());
        }
    }
}
