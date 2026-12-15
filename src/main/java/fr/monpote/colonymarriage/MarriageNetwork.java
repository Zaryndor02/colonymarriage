package fr.monpote.colonymarriage;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.List;

/** Envoie la liste des couples aux joueurs, pour que l'onglet Family Tree affiche le bon partenaire. */
public final class MarriageNetwork
{
    private MarriageNetwork()
    {
    }

    public record CouplesPayload(List<ClientCouples.Entry> entries) implements CustomPacketPayload
    {
        public static final Type<CouplesPayload> TYPE =
          new Type<>(ResourceLocation.fromNamespaceAndPath(ColonyMarriage.MOD_ID, "couples"));

        public static final StreamCodec<FriendlyByteBuf, CouplesPayload> CODEC = StreamCodec.of(CouplesPayload::write, CouplesPayload::read);

        private static void write(final FriendlyByteBuf buf, final CouplesPayload payload)
        {
            buf.writeVarInt(payload.entries.size());
            for (final ClientCouples.Entry entry : payload.entries)
            {
                buf.writeUtf(entry.dimension());
                buf.writeVarInt(entry.colony());
                buf.writeVarInt(entry.citizen());
                buf.writeUtf(entry.player());
                buf.writeBoolean(entry.married());
            }
        }

        private static CouplesPayload read(final FriendlyByteBuf buf)
        {
            final int size = buf.readVarInt();
            final List<ClientCouples.Entry> list = new ArrayList<>();
            for (int i = 0; i < size; i++)
            {
                list.add(new ClientCouples.Entry(buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readUtf(), buf.readBoolean()));
            }
            return new CouplesPayload(list);
        }

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    public static void register(final RegisterPayloadHandlersEvent event)
    {
        final PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(CouplesPayload.TYPE, CouplesPayload.CODEC,
          (payload, context) -> ClientCouples.set(payload.entries()));
    }

    private static CouplesPayload payloadOf(final MarriageData data)
    {
        final List<ClientCouples.Entry> list = new ArrayList<>();
        data.all().values().forEach(couple -> {
            if (!couple.playerName().isEmpty())
            {
                list.add(new ClientCouples.Entry(couple.dimension().location().toString(), couple.colonyId(),
                  couple.citizenId(), couple.playerName(), couple.married()));
            }
        });
        return new CouplesPayload(list);
    }

    public static void broadcast(final MinecraftServer server, final MarriageData data)
    {
        if (server != null)
        {
            PacketDistributor.sendToAllPlayers(payloadOf(data));
        }
    }

    public static void onLogin(final PlayerEvent.PlayerLoggedInEvent event)
    {
        if (event.getEntity() instanceof ServerPlayer player)
        {
            final MarriageData data = MarriageData.get(player.server);
            data.refreshPlayerName(player.getUUID(), player.getGameProfile().getName());
            PacketDistributor.sendToPlayer(player, payloadOf(data));
        }
    }
}
