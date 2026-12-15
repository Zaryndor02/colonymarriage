package fr.monpote.colonymarriage.mixin;

import com.minecolonies.api.colony.ICitizenDataView;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.core.client.gui.citizen.AbstractWindowCitizen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Donne accès au colon et à la colonie de la fenêtre d'un colon. */
@Mixin(value = AbstractWindowCitizen.class, remap = false)
public interface WindowAccessor
{
    @Accessor("citizen")
    ICitizenDataView colonymarriage$citizen();

    @Accessor("colony")
    IColonyView colonymarriage$colony();
}
