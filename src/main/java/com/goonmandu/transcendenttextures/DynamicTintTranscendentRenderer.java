package com.goonmandu.transcendenttextures;

import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;

import gregtech.api.enums.Materials;
import gregtech.common.render.items.TranscendentMetalRenderer;

/** Preserves GT's spinning rendering but skips material tint for custom base PNGs. */
public final class DynamicTintTranscendentRenderer extends TranscendentMetalRenderer {

    private final GeneratedIconContainer[] icons;
    private final short[] originalRgb;

    public DynamicTintTranscendentRenderer(GeneratedIconContainer[] icons, short[] originalRgb) {
        this.icons = icons.clone();
        this.originalRgb = originalRgb.clone();
    }

    @Override
    protected void renderRegularItem(ItemRenderType type, ItemStack stack, IIcon icon, boolean shouldModulateColor) {
        boolean custom = false;
        for (GeneratedIconContainer container : icons) {
            if (container != null && container.matchesCustomBase(icon)) {
                custom = true;
                break;
            }
        }
        // Material RGB is white for block rendering. Temporarily restore the
        // original RGB only when a legacy item base needs its normal tint.
        boolean restoreLegacyTint = !custom && shouldModulateColor;
        short[] rgba = Materials.TranscendentMetal.mRGBa;
        if (restoreLegacyTint) {
            System.arraycopy(originalRgb, 0, rgba, 0, Math.min(originalRgb.length, rgba.length));
        }
        try {
            super.renderRegularItem(type, stack, icon, shouldModulateColor && !custom);
        } finally {
            if (restoreLegacyTint) {
                rgba[0] = 255;
                rgba[1] = 255;
                rgba[2] = 255;
            }
        }
    }
}
