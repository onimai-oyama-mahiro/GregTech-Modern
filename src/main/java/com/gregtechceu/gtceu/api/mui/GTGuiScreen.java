package com.gregtechceu.gtceu.api.mui;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.common.mui.GTGuiTheme;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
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
        // MUI draws a wrapped container screen itself instead of calling AbstractContainerScreen.render. That skips
        // ContainerScreenEvent.Render.Background, which JEI uses to draw its overlay backgrounds (including the search
        // field border). Emit the missed event after the MUI panels so JEI can restore those backgrounds before its
        // foreground pass. Plain screens still use the regular ScreenEvent.BackgroundRendered path.
        if (GTCEu.isModLoaded(GTValues.MODID_JEI)) {
            Screen wrappedScreen = getScreenWrapper().wrappedScreen();
            if (wrappedScreen instanceof AbstractContainerScreen<?> containerScreen) {
                NeoForge.EVENT_BUS.post(
                        new ContainerScreenEvent.Render.Background(containerScreen, graphics, mouseX, mouseY));
            } else {
                NeoForge.EVENT_BUS.post(new ScreenEvent.BackgroundRendered(wrappedScreen, graphics));
            }
        }
    }
}
