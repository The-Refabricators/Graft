package dev.xhyrom.graft.client.model;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.ItemDisplayContext;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Small Wavefront OBJ reader used by the {@code neoforge:obj} model loader. */
public final class ObjParser {
    private static final Logger LOGGER = LoggerFactory.getLogger("graft");

    private ObjParser() {}

    public static ObjModel parse(ResourceLocation modelId, ResourceLocation modelPath, Map<String, ResourceLocation> modelTextures, ResourceLocation fallbackTexture) {
        return parse(modelId, modelPath, modelTextures, fallbackTexture, false, null, Map.of());
    }

    public static ObjModel parse(ResourceLocation modelId, ResourceLocation modelPath, Map<String, ResourceLocation> modelTextures, ResourceLocation fallbackTexture,
                                 boolean flipV, @Nullable ResourceLocation parentId, Map<ItemDisplayContext, ItemTransform> transforms) {
        List<Vector3f> positions = new ArrayList<>();
        List<float[]> uvs = new ArrayList<>();
        List<int[][]> rawFaces = new ArrayList<>();
        String mtllib = null;
        ResourceLocation texture = fallbackTexture;
        try {
            List<String> lines = readLines(modelPath);
            for (String raw : lines) {
                String line = raw.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] parts = line.split("\\s+");
                switch (parts[0]) {
                    case "v" -> positions.add(new Vector3f(parseFloat(parts, 1), parseFloat(parts, 2), parseFloat(parts, 3)));
                    case "vt" -> uvs.add(new float[]{parseFloat(parts, 1), parts.length > 2 ? parseFloat(parts, 2) : 0F});
                    case "mtllib" -> mtllib = parts[1];
                    case "f" -> rawFaces.add(parseFace(parts));
                    case "usemtl" -> {}
                    default -> {}
                }
            }
            if (mtllib != null) texture = readMaterialTexture(modelPath, mtllib, modelId.getNamespace(), modelTextures, texture);
        } catch (Exception e) {
            LOGGER.warn("Failed to parse OBJ model {} ({})", modelId, modelPath, e);
        }

        List<float[][]> outFaces = new ArrayList<>();
        for (int[][] face : rawFaces) {
            for (int i = 1; i + 1 < face.length; i++) {
                float[][] triangle = triangulate(face[0], face[i], face[i + 1], positions, uvs);
                if (triangle != null) outFaces.add(triangle);
            }
        }
        return new ObjModel(texture, outFaces, flipV, parentId, transforms);
    }

    private static final int NO_UV = Integer.MIN_VALUE;

    private static int[][] parseFace(String[] parts) {
        int[][] face = new int[parts.length - 1][];
        for (int i = 1; i < parts.length; i++) {
            String[] indices = parts[i].split("/");
            int vertex = Integer.parseInt(indices[0]);
            int uv = indices.length > 1 && !indices[1].isEmpty() ? Integer.parseInt(indices[1]) : NO_UV;
            face[i - 1] = new int[]{vertex, uv};
        }
        return face;
    }

    private static float[][] triangulate(int[] first, int[] second, int[] third, List<Vector3f> positions, List<float[]> uvs) {
        int[][] triangle = {first, second, third};
        float[][] result = new float[3][];
        for (int i = 0; i < 3; i++) {
            int vertexIndex = resolveIndex(triangle[i][0], positions.size());
            int uvIndex = triangle[i][1] == NO_UV ? -1 : resolveIndex(triangle[i][1], uvs.size());
            if (vertexIndex < 0 || vertexIndex >= positions.size()) return null;
            Vector3f position = positions.get(vertexIndex);
            float u = uvIndex >= 0 && uvIndex < uvs.size() ? uvs.get(uvIndex)[0] : 0F;
            float v = uvIndex >= 0 && uvIndex < uvs.size() ? uvs.get(uvIndex)[1] : 0F;
            result[i] = new float[]{position.x() * 16F, position.y() * 16F, position.z() * 16F, u, v};
        }
        return result;
    }

    private static int resolveIndex(int index, int size) {
        if (index > 0) return index - 1;
        if (index < 0) return size + index;
        return -1;
    }

    private static ResourceLocation readMaterialTexture(ResourceLocation modelPath, String mtllib, String namespace,
                                                        Map<String, ResourceLocation> modelTextures, ResourceLocation fallback) throws Exception {
        int slash = modelPath.getPath().lastIndexOf('/');
        String directory = slash >= 0 ? modelPath.getPath().substring(0, slash + 1) : "";
        ResourceLocation materialPath = ResourceLocation.fromNamespaceAndPath(modelPath.getNamespace(), directory + mtllib);
        for (String raw : readLines(materialPath)) {
            String line = raw.trim();
            if (!line.startsWith("map_Kd ")) continue;
            return resolveTexture(line.substring("map_Kd ".length()).trim(), namespace, modelTextures, fallback);
        }
        return fallback;
    }

    static ResourceLocation resolveTexture(String token, String namespace, Map<String, ResourceLocation> modelTextures, ResourceLocation fallback) {
        if (token.startsWith("#")) {
            ResourceLocation mapped = modelTextures.get(token.substring(1));
            return mapped != null ? mapped : fallback;
        }
        ResourceLocation parsed = token.contains(":") ? ResourceLocation.tryParse(token) : ResourceLocation.tryBuild(namespace, token);
        return parsed != null ? parsed : fallback;
    }

    private static float parseFloat(String[] parts, int index) {
        return Float.parseFloat(parts[index]);
    }

    private static List<String> readLines(ResourceLocation path) throws Exception {
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(path);
        if (resource.isEmpty()) throw new FileNotFoundException(path.toString());
        List<String> lines = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) lines.add(line);
        }
        return lines;
    }
}
