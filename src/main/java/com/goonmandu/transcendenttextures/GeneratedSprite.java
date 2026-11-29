package com.goonmandu.transcendenttextures;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.data.AnimationFrame;
import net.minecraft.client.resources.data.AnimationMetadataSection;
import net.minecraft.util.ResourceLocation;

/** Generates atlas pixels from the supplied color image and GT's original mask. */
public final class GeneratedSprite extends TextureAtlasSprite {

    private final ResourceLocation colors;
    private final ResourceLocation mask;
    private final boolean molten;
    private final boolean shading;
    private final int frameTime;
    private final boolean preserveMaskResolution;

    public GeneratedSprite(String name, ResourceLocation colors, ResourceLocation mask, boolean molten, boolean shading,
        int frameTime) {
        this(name, colors, mask, molten, shading, frameTime, false);
    }

    public GeneratedSprite(String name, ResourceLocation colors, ResourceLocation mask, boolean molten, boolean shading,
        int frameTime, boolean preserveMaskResolution) {
        super(name);
        this.colors = colors;
        this.mask = mask;
        this.molten = molten;
        this.shading = shading;
        this.frameTime = frameTime;
        this.preserveMaskResolution = preserveMaskResolution;
    }

    @Override
    public boolean hasCustomLoader(IResourceManager manager, ResourceLocation location) {
        return true;
    }

    @Override
    public boolean load(IResourceManager manager, ResourceLocation location) {
        try {
            BufferedImage palette = read(manager, colors);
            BufferedImage source = mask == null ? palette : read(manager, mask);

            int paletteSize = palette.getWidth();
            if (paletteSize <= 0 || palette.getHeight() % paletteSize != 0) {
                throw new IOException("Color PNG must contain square frames: " + colors);
            }

            int maskSize = source.getWidth();
            if (maskSize <= 0 || source.getHeight() % maskSize != 0) {
                throw new IOException("Original mask must contain square frames: " + mask);
            }

            int size = preserveMaskResolution && mask != null ? maskSize : paletteSize;

            int paletteFrames = palette.getHeight() / paletteSize;
            int maskFrames = source.getHeight() / maskSize;

            AnimationMetadataSection colorMetadata = readMetadata(manager, colors);
            AnimationMetadataSection maskMetadata = mask == null ? null : readMetadata(manager, mask);

            // Expand the molten mask into its original ping-pong cycle.
            // For 20 frames: 0, 1, ..., 19, 18, ..., 1.
            int maskPeriod = molten && maskFrames > 1 ? 2 * (maskFrames - 1) : maskFrames;

            int count = molten ? Math.max(paletteFrames, maskPeriod) : (paletteFrames > 1 ? paletteFrames : maskFrames);

            BufferedImage sheet = new BufferedImage(size, size * count, BufferedImage.TYPE_INT_ARGB);

            for (int frame = 0; frame < count; frame++) {
                int colorFrame = frame % paletteFrames;
                int maskFrameIndex;

                if (molten && maskFrames > 1) {
                    int position = frame % maskPeriod;

                    maskFrameIndex = position < maskFrames ? position : maskPeriod - position;
                } else {
                    maskFrameIndex = frame % maskFrames;
                }

                BufferedImage maskFrame = source.getSubimage(0, maskFrameIndex * maskSize, maskSize, maskSize);

                maskFrame = resize(maskFrame, size);

                BufferedImage colorFrameImage = palette
                    .getSubimage(0, colorFrame * paletteSize, paletteSize, paletteSize);

                // Nearest-neighbor scaling preserves pixel-art edges.
                colorFrameImage = resize(colorFrameImage, size);

                for (int y = 0; y < size; y++) {
                    for (int x = 0; x < size; x++) {
                        int base = colorFrameImage.getRGB(x, y);
                        int shape = maskFrame.getRGB(x, y);

                        int alpha = ((base >>> 24) & 255) * ((shape >>> 24) & 255) / 255;

                        int rgb = base & 0xFFFFFF;

                        if (shading) {
                            int r = (shape >>> 16) & 255;
                            int g = (shape >>> 8) & 255;
                            int b = shape & 255;

                            double luma = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0;

                            double brightness = 1.0 + 0.8 * (luma - 0.5);

                            int red = clamp(((rgb >>> 16) & 255) * brightness);

                            int green = clamp(((rgb >>> 8) & 255) * brightness);

                            int blue = clamp((rgb & 255) * brightness);

                            rgb = (red << 16) | (green << 8) | blue;
                        }

                        sheet.setRGB(x, frame * size + y, (alpha << 24) | rgb);
                    }
                }
            }

            AnimationMetadataSection metadata = null;

            if (count > 1) {
                AnimationMetadataSection selected = paletteFrames > 1 ? colorMetadata : maskMetadata;

                List<AnimationFrame> frames = new ArrayList<AnimationFrame>();

                int duration = selected != null ? selected.getFrameTime() : frameTime;

                if (molten) {
                    // The molten mask's ping-pong sequence is already
                    // baked into the sheet. Play frames sequentially.
                    for (int i = 0; i < count; i++) {
                        frames.add(new AnimationFrame(i));
                    }
                } else {
                    // Preserve the original animation metadata for
                    // items, blocks, and animated nanite textures.
                    if (selected != null) {
                        for (int i = 0; i < selected.getFrameCount(); i++) {
                            int index = selected.getFrameIndex(i);

                            if (index < 0 || index >= count) {
                                throw new IOException("Animation frame out of range: " + index);
                            }

                            frames.add(new AnimationFrame(index, selected.getFrameTimeSingle(i)));
                        }
                    }

                    if (frames.isEmpty()) {
                        for (int i = 0; i < count; i++) {
                            frames.add(new AnimationFrame(i));
                        }
                    }
                }

                metadata = new AnimationMetadataSection(frames, size, size, duration);
            }

            loadSprite(new BufferedImage[] { sheet }, metadata, false);

            return false;
        } catch (IOException exception) {
            throw new RuntimeException("Cannot generate texture " + getIconName(), exception);
        }
    }

    private static AnimationMetadataSection readMetadata(IResourceManager manager, ResourceLocation path)
        throws IOException {
        return (AnimationMetadataSection) manager.getResource(path)
            .getMetadata("animation");
    }

    private static BufferedImage read(IResourceManager manager, ResourceLocation path) throws IOException {
        IResource resource = manager.getResource(path);
        try (InputStream stream = resource.getInputStream()) {
            BufferedImage image = ImageIO.read(stream);
            if (image == null) {
                throw new IOException("Unsupported image: " + path);
            }
            return image;
        }
    }

    private static BufferedImage resize(BufferedImage image, int size) {
        if (image.getWidth() == size) {
            return image;
        }
        BufferedImage result = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = result.createGraphics();
        graphics
            .setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        graphics.drawImage(image, 0, 0, size, size, null);
        graphics.dispose();
        return result;
    }

    private static int clamp(double value) {
        return Math.max(0, Math.min(255, (int) Math.round(value)));
    }
}
