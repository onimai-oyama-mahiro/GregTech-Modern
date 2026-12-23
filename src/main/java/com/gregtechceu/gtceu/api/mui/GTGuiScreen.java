package com.gregtechceu.gtceu.api.mui;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.common.mui.GTGuiTheme;

import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

import brachy.modularui.screen.ModularPanel;
import brachy.modularui.screen.ModularScreen;
import org.jetbrains.annotations.NotNull;

import static com.gregtechceu.gtceu.GTCEu.MOD_ID;

@OnlyIn(Dist.CLIENT)
public class GTGuiScreen extends ModularScreen {

    public GTGuiScreen(@NotNull ModularPanel<?> mainPanel) {
        this(mainPanel, GTGuiTheme.STANDARD);
    }

    public GTGuiScreen(@NotNull ModularPanel<?> mainPanel, GTGuiTheme theme) {
        this(MOD_ID, mainPanel, theme);
    }

    public GTGuiScreen(@NotNull String owner, @NotNull ModularPanel<?> mainPanel, GTGuiTheme theme) {
        this(owner, mainPanel, theme.getId());
    }

    public GTGuiScreen(String owner, ModularPanel<?> mainPanel, String themeId) {
        super(owner, mainPanel);
        useTheme(themeId);
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        // JEI draws its overlay backgrounds (including the search-field border) during the background-rendered event.
        // ModularUI posts that event before drawing its panels, which can hide those backgrounds behind the screen.
        // Re-post it after the ModularUI panels so JEI can restore its border before drawing the foreground contents.
        if (GTCEu.isModLoaded(GTValues.MODID_JEI)) {
            NeoForge.EVENT_BUS.post(new ScreenEvent.BackgroundRendered(getScreenWrapper().wrappedScreen(), graphics));
        }
    }
}
