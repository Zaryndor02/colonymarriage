package fr.monpote.colonymarriage.mixin;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.core.colony.buildings.modules.LivingBuildingModule;
import com.minecolonies.core.colony.managers.ReproductionManager;
import fr.monpote.colonymarriage.MarriageData;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;

/** Les naissances au hasard de MineColonies ne choisissent jamais une fiancée ou une femme de joueur. */
@Mixin(value = ReproductionManager.class, remap = false)
public abstract class ReproductionMixin
{
    @Redirect(method = "trySpawnChild",
      at = @At(value = "INVOKE",
        target = "Lcom/minecolonies/core/colony/buildings/modules/LivingBuildingModule;getAssignedCitizen()Ljava/util/List;"))
    private List<ICitizenData> colonymarriage$skipTakenWomen(final LivingBuildingModule module)
    {
        final List<ICitizenData> list = module.getAssignedCitizen();
        final MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null)
        {
            final MarriageData data = MarriageData.get(server);
            list.removeIf(data::isTaken);
        }
        return list;
    }
}
