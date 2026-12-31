package dev.xhyrom.graft.client.model;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.block.model.ItemTransforms;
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
import net.minecraft.world.item.ItemDisplayContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Minimal baked OBJ model for NeoForge's {@code neoforge:obj} loader. */
public class ObjModel implements UnbakedModel {
    private final ResourceLocation texture;
    private final List<float[][]> faces;
    private final boolean flipV;
    @Nullable
    private final ResourceLocation parentId;
    private final Map<ItemDisplayContext, ItemTransform> transforms;
    @Nullable
    private BlockModel parent;

    public ObjModel(ResourceLocation texture, List<float[][]> faces) {
        this(texture, faces, false, null, Map.of());
    }

    public ObjModel(ResourceLocation texture, List<float[][]> faces, boolean flipV,
                    @Nullable ResourceLocation parentId, Map<ItemDisplayContext, ItemTransform> transforms) {
        this.texture = texture;
        this.faces = faces;
        this.flipV = flipV;
        this.parentId = parentId;
        this.transforms = transforms;
    }

    public static ObjModel fromQuads(ResourceLocation texture, List<float[][]> faces) {
        return new ObjModel(texture, faces);
    }

    @Override
    public Collection<ResourceLocation> getDependencies() {
        return this.parentId == null ? List.of() : List.of(this.parentId);
    }

    @Override
    public void resolveParents(Function<ResourceLocation, UnbakedModel> resolver) {
        if (this.parentId == null) return;
        UnbakedModel resolved = resolver.apply(this.parentId);
        if (resolved instanceof BlockModel blockModel) {
            this.parent = blockModel;
            blockModel.resolveParents(resolver);
        }
    }

    @Override
    public BakedModel bake(ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state) {
        TextureAtlasSprite sprite = sprites.apply(new Material(TextureAtlas.LOCATION_BLOCKS, this.texture));
        List<BakedQuad> quads = new ArrayList<>(this.faces.size());
        for (float[][] face : this.faces) {
            int[] vertexData = new int[32];
            for (int vertex = 0; vertex < 4; vertex++) {
                float[] data = face[Math.min(vertex, face.length - 1)];
                int base = vertex * 8;
                vertexData[base] = Float.floatToRawIntBits(data[0]);
                vertexData[base + 1] = Float.floatToRawIntBits(data[1]);
                vertexData[base + 2] = Float.floatToRawIntBits(data[2]);
                vertexData[base + 3] = -1;
                vertexData[base + 4] = Float.floatToRawIntBits(sprite.getU(data[3]));
                vertexData[base + 5] = Float.floatToRawIntBits(sprite.getV(this.flipV ? 1.0F - data[4] : data[4]));
            }
            quads.add(new BakedQuad(vertexData, -1, computeDirection(face), sprite, false));
        }
        Map<Direction, List<BakedQuad>> culled = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) culled.put(direction, List.of());
        return new SimpleBakedModel(quads, culled, false, false, false, sprite, this.resolveTransforms(), ItemOverrides.EMPTY);
    }

    private ItemTransforms resolveTransforms() {
        ItemTransforms parentTransforms = this.parent != null ? this.parent.getTransforms() : ItemTransforms.NO_TRANSFORMS;
        Map<ItemDisplayContext, ItemTransform> resolved = new EnumMap<>(ItemDisplayContext.class);
        for (ItemDisplayContext context : ItemDisplayContext.values()) {
            ItemTransform transform = this.transforms.get(context);
            resolved.put(context, transform != null ? transform : parentTransforms.getTransform(context));
        }
        return new ItemTransforms(
                resolved.get(ItemDisplayContext.THIRD_PERSON_LEFT_HAND),
                resolved.get(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND),
                resolved.get(ItemDisplayContext.FIRST_PERSON_LEFT_HAND),
                resolved.get(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND),
                resolved.get(ItemDisplayContext.HEAD),
                resolved.get(ItemDisplayContext.GUI),
                resolved.get(ItemDisplayContext.GROUND),
                resolved.get(ItemDisplayContext.FIXED));
    }

    private static Direction computeDirection(float[][] face) {
        float ax = face[1][0] - face[0][0];
        float ay = face[1][1] - face[0][1];
        float az = face[1][2] - face[0][2];
        float bx = face[2][0] - face[0][0];
        float by = face[2][1] - face[0][1];
        float bz = face[2][2] - face[0][2];
        float nx = ay * bz - az * by;
        float ny = az * bx - ax * bz;
        float nz = ax * by - ay * bx;
        if (nx == 0 && ny == 0 && nz == 0) return Direction.UP;
        float axAbs = Math.abs(nx);
        float ayAbs = Math.abs(ny);
        float azAbs = Math.abs(nz);
        if (ayAbs >= axAbs && ayAbs >= azAbs) return ny >= 0 ? Direction.UP : Direction.DOWN;
        if (axAbs >= azAbs) return nx >= 0 ? Direction.EAST : Direction.WEST;
        return nz >= 0 ? Direction.SOUTH : Direction.NORTH;
    }
}
