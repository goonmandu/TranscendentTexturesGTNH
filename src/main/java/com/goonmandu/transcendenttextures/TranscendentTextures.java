package com.goonmandu.transcendenttextures;

import net.minecraftforge.common.MinecraftForge;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import gregtech.api.enums.MaterialIconRegistry;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TextureSet;

@Mod(
    modid = "transcendenttextures",
    name = "Transcendent Textures GTNH",
    version = "1.0.0",
    dependencies = "required-after:gregtech",
    acceptableRemoteVersions = "*")
public final class TranscendentTextures {

    private GeneratedIconContainer[] icons;
    private short[] originalRgb;

    @Mod.EventHandler
    public void pre_init(FMLPreInitializationEvent event) {
        if (!FMLCommonHandler.instance()
            .getSide()
            .isClient()) {
            return;
        }
        Materials material = Materials.TranscendentMetal;
        TextureSet original = material.mIconSet;
        originalRgb = material.mRGBa.clone();
        // Block renderers use the material RGB multiplier independently of the
        // icon container. White prevents the black/gray material tint from
        // darkening the generated gradient, while original overlays remain.
        material.mRGBa[0] = 255;
        material.mRGBa[1] = 255;
        material.mRGBa[2] = 255;
        // Use a fresh material-only icon set; retain the original containers underneath.
        TextureSet custom = original.withCustomTextures("transcendentmetal");
        MaterialIconRegistry.IconType[] types = MaterialIconRegistry.IconType.VALUES;
        icons = new GeneratedIconContainer[types.length];
        for (MaterialIconRegistry.IconType type : types) {
            if ("/void".equals(type.suffix)) {
                continue;
            }
            int index = type.ordinal();
            boolean item = type.texture == MaterialIconRegistry.TextureType.ITEM;
            icons[index] = new GeneratedIconContainer(original.mTextures[index], item);
            custom.mTextures[index] = icons[index];
        }
        material.mIconSet = custom;
        MinecraftForge.EVENT_BUS.register(new GeneratedTextureHandler(material, original.mSetName, icons));
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (icons != null) {
            Materials.TranscendentMetal.renderer = new DynamicTintTranscendentRenderer(icons, originalRgb);
        }
    }
}
