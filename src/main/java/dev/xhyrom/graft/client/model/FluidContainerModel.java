/*
 * Copyright (c) Forge Development LLC and contributors
 * Copyright (c) NeoForged and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

package dev.xhyrom.graft.client.model;

import com.mojang.math.Transformation;
import dev.xhyrom.graft.client.extension.IClientFluidTypeExtensions;
import dev.xhyrom.graft.fluid.FluidStack;
import dev.xhyrom.graft.fluid.FluidUtil;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.block.model.ItemModelGenerator;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * An item with its fluid drawn through a mask. The parent model gives the item texture ({@code layer0}),
 * the mask ({@code fluid}), the optional cover ({@code cover}) and the transforms. The fluid has tint index 1,
 * the cover tint index 2.
 */
public class FluidContainerModel implements UnbakedModel {
    public static final ResourceLocation BUCKET = ResourceLocation.fromNamespaceAndPath("graft", "item/bucket_drip");

    private static final int FLUID_TINT = 1;
    private static final int COVER_TINT = 2;
    // Slightly thicker than the item itself, so that the fluid and cover are always in front of it.
    private static final float FLUID_FRONT = 7.499F;
    private static final float FLUID_BACK = 8.501F;
    private static final float COVER_FRONT = 7.497F;
    private static final float COVER_BACK = 8.503F;

    private final ResourceLocation parentId;
    private final Fluid fluid;
    private final boolean flipGas;
    private final boolean coverIsMask;
    private BlockModel parent;

    public FluidContainerModel(ResourceLocation parentId, Fluid fluid) {
        this(parentId, fluid, false, true);
    }

    public FluidContainerModel(ResourceLocation parentId, Fluid fluid, boolean flipGas, boolean coverIsMask) {
        this.parentId = parentId;
        this.fluid = fluid;
        this.flipGas = flipGas;
        this.coverIsMask = coverIsMask;
    }

    @Override
    public Collection<ResourceLocation> getDependencies() {
        return List.of(this.parentId);
    }

    @Override
    public void resolveParents(Function<ResourceLocation, UnbakedModel> resolver) {
        UnbakedModel resolved = resolver.apply(this.parentId);
        if (!(resolved instanceof BlockModel blockModel)) {
            throw new IllegalStateException("Fluid container model parent " + this.parentId + " is not a block model");
        }
        this.parent = blockModel;
        blockModel.resolveParents(resolver);
    }

    @Override
    public BakedModel bake(ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state) {
        BlockModel parent = Objects.requireNonNull(this.parent, "Parent model not resolved");
        ContainedFluidOverrides overrides = new ContainedFluidOverrides(this, parent, baker, sprites, state);
        return this.bakeFluid(this.fluid, baker, sprites, state, overrides);
    }

    private BakedModel bakeFluid(Fluid fluid, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, @Nullable ItemOverrides overrides) {
        BlockModel parent = Objects.requireNonNull(this.parent, "Parent model not resolved");
        ModelState bakeState = state;
        if (this.flipGas && fluid != Fluids.EMPTY && fluid.getFluidType().isLighterThanAir()) {
            bakeState = new RotatedModelState(state.getRotation().compose(
                    new Transformation(null, new Quaternionf(0F, 0F, 1F, 0F), null, null)), state.isUvLocked());
        }

        BakedModel item = new ItemModelGenerator().generateBlockModel(sprites, parent).bake(baker, parent, sprites, bakeState, false);
        List<BakedQuad> quads = new ArrayList<>(item.getQuads(null, null, RandomSource.create()));

        TextureAtlasSprite fluidSprite = null;
        if (fluid != Fluids.EMPTY) {
            ResourceLocation still = IClientFluidTypeExtensions.of(fluid).getStillTexture();
            if (still != null) fluidSprite = sprites.apply(new Material(TextureAtlas.LOCATION_BLOCKS, still));
        }

        final ModelState effectiveState = bakeState;
        final TextureAtlasSprite effectiveFluid = fluidSprite;
        TextureAtlasSprite particle = parent.hasTexture("particle") ? sprites.apply(parent.getMaterial("particle")) : null;
        if (particle == null) particle = effectiveFluid;
        if (particle == null) particle = item.getParticleIcon();

        if (effectiveFluid != null && parent.hasTexture("fluid")) {
            TextureAtlasSprite mask = sprites.apply(parent.getMaterial("fluid"));
            for (BlockElement element : createMaskElements(mask.contents(), FLUID_TINT, FLUID_FRONT, FLUID_BACK)) {
                element.faces.forEach((side, face) ->
                        quads.add(new FaceBakery().bakeQuad(element.from, element.to, face, effectiveFluid, side, effectiveState, element.rotation, element.shade)));
            }
        }

        if (parent.hasTexture("cover")) {
            TextureAtlasSprite coverMask = sprites.apply(parent.getMaterial("cover"));
            TextureAtlasSprite coverTexture = this.coverIsMask
                    ? (parent.hasTexture("layer0") ? sprites.apply(parent.getMaterial("layer0")) : item.getParticleIcon())
                    : coverMask;
            for (BlockElement element : createMaskElements(coverMask.contents(), COVER_TINT, COVER_FRONT, COVER_BACK)) {
                final TextureAtlasSprite effectiveCover = coverTexture;
                element.faces.forEach((side, face) ->
                        quads.add(new FaceBakery().bakeQuad(element.from, element.to, face, effectiveCover, side, effectiveState, element.rotation, element.shade)));
            }
        }

        Map<Direction, List<BakedQuad>> culledQuads = new EnumMap<>(Direction.class);
        for (Direction side : Direction.values()) culledQuads.put(side, List.of());
        return new SimpleBakedModel(quads, culledQuads, false, false, false, particle, parent.getTransforms(),
                overrides == null ? ItemOverrides.EMPTY : overrides);
    }

    private record RotatedModelState(Transformation rotation, boolean uvLocked) implements ModelState {
        @Override
        public Transformation getRotation() {
            return this.rotation;
        }

        @Override
        public boolean isUvLocked() {
            return this.uvLocked;
        }
    }

    /** Covers the opaque pixels of the mask with as few boxes as a simple scan finds. */
    private static List<BlockElement> createMaskElements(SpriteContents mask, int tintIndex, float front, float back) {
        int width = mask.width();
        int height = mask.height();
        BitSet opaque = new BitSet(width * height);
        mask.getUniqueFrames().forEach(frame -> {
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    if (!mask.isTransparent(frame, x, y)) opaque.set(x + y * width);
                }
            }
        });

        Map<Direction, BlockElementFace> faces = new EnumMap<>(Direction.class);
        for (Direction side : Direction.values()) {
            faces.put(side, new BlockElementFace(null, tintIndex, "mask", new BlockFaceUV(null, 0)));
        }
        Map<Direction, BlockElementFace> immutableFaces = Map.copyOf(faces);
        List<BlockElement> elements = new ArrayList<>();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (!opaque.get(x + y * width)) continue;
                int xEnd = x + 1;
                while (xEnd < width && opaque.get(xEnd + y * width)) xEnd++;
                int yEnd = y + 1;
                while (yEnd < height && opaque.nextClearBit(x + yEnd * width) >= xEnd + yEnd * width) yEnd++;
                for (int row = y; row < yEnd; row++) opaque.clear(x + row * width, xEnd + row * width);

                elements.add(new BlockElement(
                        new Vector3f(16F * x / width, 16F - 16F * yEnd / height, front),
                        new Vector3f(16F * xEnd / width, 16F - 16F * y / height, back),
                        immutableFaces, null, true));
            }
        }
        return elements;
    }

    /** Rebakes the model for the fluid contained in the stack, like NeoForge's dynamic fluid container model. */
    private static final class ContainedFluidOverrides extends ItemOverrides {
        private final FluidContainerModel model;
        private final ModelBaker baker;
        private final Function<Material, TextureAtlasSprite> sprites;
        private final ModelState state;
        private final Map<Fluid, BakedModel> cache = new HashMap<>();

        private ContainedFluidOverrides(FluidContainerModel model, BlockModel parent, ModelBaker baker,
                                        Function<Material, TextureAtlasSprite> sprites, ModelState state) {
            super(baker, parent, List.of());
            this.model = model;
            this.baker = baker;
            this.sprites = sprites;
            this.state = state;
        }

        @Override
        public BakedModel resolve(BakedModel originalModel, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
            Fluid contained = FluidUtil.getFluidContained(stack).map(FluidStack::getFluid).orElse(Fluids.EMPTY);
            if (contained == this.model.fluid) return originalModel;
            return this.cache.computeIfAbsent(contained,
                    fluid -> this.model.bakeFluid(fluid, this.baker, this.sprites, this.state, this));
        }
    }
}
