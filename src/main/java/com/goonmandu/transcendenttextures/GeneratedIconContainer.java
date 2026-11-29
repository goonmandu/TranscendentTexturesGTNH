package com.goonmandu.transcendenttextures;

import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;

import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;

/** Retains GregTech's original overlays and falls back when the base is absent. */
public final class GeneratedIconContainer implements IIconContainer {

    private final IIconContainer original;
    private final boolean item;
    private GeneratedSprite generated;
    private boolean overlayUsedAsMask;
    private IIcon explicitBlockOverlay;

    public GeneratedIconContainer(IIconContainer original, boolean item) {
        this.original = original;
        this.item = item;
    }

    public void setGenerated(GeneratedSprite sprite) {
        setGenerated(sprite, false);
    }

    public void setGenerated(GeneratedSprite sprite, boolean usedOverlayMask) {
        generated = sprite;
        overlayUsedAsMask = sprite != null && usedOverlayMask;
    }

    /** Explicit block overlay registered independently of GTNH's fallback pairing. */
    public void setBlockOverlay(IIcon icon) {
        explicitBlockOverlay = icon;
    }

    public boolean matchesCustomBase(IIcon icon) {
        return item && generated != null && generated == icon;
    }

    @Override
    public IIcon getIcon() {
        return generated == null ? original.getIcon() : generated;
    }

    @Override
    public IIcon getOverlayIcon() {
        IIcon overlay = original.getOverlayIcon();
        if (generated == null) {
            return overlay;
        }
        // Base and overlay masks are handled like item icons. An overlay used
        // as the shape mask must not be drawn a second time.
        if (overlayUsedAsMask || overlay == Textures.GlobalIcons.RENDERING_ERROR.getOverlayIcon()) {
            return Textures.InvisibleIcon.INVISIBLE_ICON;
        }
        if (!item && explicitBlockOverlay != null) {
            return explicitBlockOverlay;
        }
        return overlay;
    }

    @Override
    public ResourceLocation getTextureFile() {
        return original.getTextureFile();
    }

    @Override
    public int getIconPasses() {
        return original.getIconPasses();
    }

    @Override
    public int getRenderIconPass() {
        return original.getRenderIconPass();
    }

    @Override
    public boolean canRenderInPass(int pass) {
        return original.canRenderInPass(pass);
    }

    @Override
    public short[] getIconColor(int pass) {
        return original.getIconColor(pass);
    }

    @Override
    public boolean isUsingColorModulation(int pass) {
        return generated == null && original.isUsingColorModulation(pass);
    }
}
