package fr.monpote.colonymarriage.mixin;

import com.ldtteam.blockui.controls.Text;
import com.minecolonies.api.colony.ICitizenDataView;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.core.client.gui.citizen.FamilyWindowCitizen;
import fr.monpote.colonymarriage.ClientCouples;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Onglet Family Tree : affiche le joueur comme partenaire de sa fiancée ou de sa femme. */
@Mixin(value = FamilyWindowCitizen.class, remap = false)
public abstract class FamilyWindowMixin
{
    @Inject(method = "onOpened", at = @At("TAIL"))
    private void colonymarriage$showPlayerPartner(final CallbackInfo ci)
    {
        final FamilyWindowCitizen window = (FamilyWindowCitizen) (Object) this;
        final WindowAccessor access = (WindowAccessor) (Object) this;
        final ICitizenDataView citizen = access.colonymarriage$citizen();
        final IColonyView colony = access.colonymarriage$colony();

        final ClientCouples.Entry entry = ClientCouples.find(colony.getDimension(), colony.getID(), citizen.getId());
        if (entry == null)
        {
            return;
        }

        final Text partner = window.findPaneOfTypeByID("partner", Text.class);
        if (partner != null)
        {
            partner.setText(Component.translatable(
              entry.married() ? "colonymarriage.family.married" : "colonymarriage.family.engaged", entry.player()));
        }
    }
}
