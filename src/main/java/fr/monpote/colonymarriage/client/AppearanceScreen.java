package fr.monpote.colonymarriage.client;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import fr.monpote.colonymarriage.Appearance;
import fr.monpote.colonymarriage.ClientCouples;
import fr.monpote.colonymarriage.MarriageNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.function.DoubleConsumer;

/** Menu d'apparence de la femme du joueur. L'aperçu bouge en direct, l'envoi au serveur se fait à la fermeture. */
public class AppearanceScreen extends Screen
{
    private final AbstractEntityCitizen citizen;
    private final ClientCouples.Entry base;
    private Appearance current;
    private final Appearance opened;

    private ValueSlider heightSlider;
    private ValueSlider widthSlider;
    private ValueSlider bustSlider;

    public AppearanceScreen(final AbstractEntityCitizen citizen, final ClientCouples.Entry entry)
    {
        super(Component.translatable("colonymarriage.screen.title", citizen.getName()));
        this.citizen = citizen;
        this.base = entry;
        this.current = entry.appearance();
        this.opened = entry.appearance();
    }

    @Override
    protected void init()
    {
        final int x = width / 2 + 10;
        final int w = 150;
        int y = height / 2 - 55;

        heightSlider = addRenderableWidget(new ValueSlider(x, y, w, "colonymarriage.screen.height",
          Appearance.MIN_HEIGHT, Appearance.MAX_HEIGHT, current.height(),
          v -> update(new Appearance((float) v, current.width(), current.bust()))));
        y += 24;
        widthSlider = addRenderableWidget(new ValueSlider(x, y, w, "colonymarriage.screen.width",
          Appearance.MIN_WIDTH, Appearance.MAX_WIDTH, current.width(),
          v -> update(new Appearance(current.height(), (float) v, current.bust()))));
        y += 24;
        bustSlider = addRenderableWidget(new ValueSlider(x, y, w, "colonymarriage.screen.bust",
          0.0, Appearance.MAX_BUST, current.bust(),
          v -> update(new Appearance(current.height(), current.width(), (float) v))));
        y += 34;

        addRenderableWidget(Button.builder(Component.translatable("colonymarriage.screen.reset"), button -> {
            update(Appearance.DEFAULT);
            heightSlider.set(Appearance.DEFAULT.height());
            widthSlider.set(Appearance.DEFAULT.width());
            bustSlider.set(Appearance.DEFAULT.bust());
        }).bounds(x, y, w, 20).build());
        y += 24;
        addRenderableWidget(Button.builder(Component.translatable("colonymarriage.screen.done"), button -> onClose())
          .bounds(x, y, w, 20).build());
    }

    private void update(final Appearance appearance)
    {
        current = appearance.clamped();
        ClientCouples.setLocal(new ClientCouples.Entry(base.dimension(), base.colony(), base.citizen(),
          base.player(), base.married(), current));
    }

    @Override
    public void render(final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTick)
    {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 85, 0xFFFFFF);
        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics,
          width / 2 - 160, height / 2 - 70, width / 2 - 10, height / 2 + 80, 60, 0.0625f, mouseX, mouseY, citizen);
    }

    /** Fermer l'écran (Échap ou Terminé) envoie les réglages. */
    @Override
    public void removed()
    {
        if (!current.equals(opened))
        {
            PacketDistributor.sendToServer(new MarriageNetwork.AppearancePayload(current.height(), current.width(), current.bust()));
        }
    }

    private static final class ValueSlider extends AbstractSliderButton
    {
        private final String key;
        private final double min;
        private final double max;
        private final DoubleConsumer onChange;

        ValueSlider(final int x, final int y, final int w, final String key, final double min, final double max,
          final double value, final DoubleConsumer onChange)
        {
            super(x, y, w, 20, CommonComponents.EMPTY, (value - min) / (max - min));
            this.key = key;
            this.min = min;
            this.max = max;
            this.onChange = onChange;
            updateMessage();
        }

        private double current()
        {
            return min + value * (max - min);
        }

        void set(final double newValue)
        {
            value = (newValue - min) / (max - min);
            updateMessage();
        }

        @Override
        protected void updateMessage()
        {
            setMessage(Component.translatable(key, Math.round(current() * 100)));
        }

        @Override
        protected void applyValue()
        {
            onChange.accept(current());
        }
    }
}
