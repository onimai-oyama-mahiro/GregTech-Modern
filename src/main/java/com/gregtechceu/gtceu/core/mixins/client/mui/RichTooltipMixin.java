package com.gregtechceu.gtceu.core.mixins.client.mui;

import brachy.modularui.api.drawable.IRichTextBuilder;
import brachy.modularui.screen.RichTooltip;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = RichTooltip.class, remap = false)
public abstract class RichTooltipMixin {

    /**
     * ModularUI 3.3.1 adds a {@code Spacer} after an item's name and then appends all remaining tooltip lines.
     * Its new TooltipLines parser treats the spacer as part of the first line, merging the item name with the
     * first tooltip line (for example a material's chemical formula). Insert a real line feed instead.
     */
    @Redirect(method = "addFromItem",
              at = @At(value = "INVOKE",
                       target = "Lbrachy/modularui/screen/RichTooltip;spaceLine()Lbrachy/modularui/api/drawable/IRichTextBuilder;"))
    private IRichTextBuilder<?> gtceu$newLineAfterItemName(RichTooltip tooltip) {
        return tooltip.newLine();
    }
}
