package fr.monpote.colonymarriage;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /mariage : voir sa partenaire. /mariage rompre : redevenir libre. */
public final class MarriageCommand
{
    private MarriageCommand()
    {
    }

    public static void register(final RegisterCommandsEvent event)
    {
        event.getDispatcher().register(Commands.literal("mariage")
          .executes(context -> run(context, false))
          .then(Commands.literal("rompre").executes(context -> run(context, true))));
    }

    private static int run(final CommandContext<CommandSourceStack> context, final boolean breakUp)
      throws CommandSyntaxException
    {
        final ServerPlayer player = context.getSource().getPlayerOrException();
        final MarriageData marriages = MarriageData.get(player.server);
        final MarriageData.Couple couple = marriages.coupleOf(player.getUUID());

        final String key;
        if (couple == null)
        {
            key = "colonymarriage.single";
        }
        else if (breakUp)
        {
            marriages.remove(player.getUUID());
            key = "colonymarriage.broke_up";
        }
        else
        {
            key = couple.married() ? "colonymarriage.already_married" : "colonymarriage.already_engaged";
        }

        player.sendSystemMessage(Component.translatable(key, couple == null ? "" : couple.name()));
        return 1;
    }
}
