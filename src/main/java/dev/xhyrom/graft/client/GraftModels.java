package dev.xhyrom.graft.client;

import dev.xhyrom.graft.client.model.FluidContainerModel;
import dev.xhyrom.graft.client.model.ObjModel;
import dev.xhyrom.graft.client.model.ObjParser;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/** Fabric model loading hooks replacing the NeoForge model loader types used by Industrial Foregoing. */
public final class GraftModels {
    private static final Logger LOGGER = LoggerFactory.getLogger("graft");
    private static final String FLUID_CONTAINER_LOADER = "neoforge:fluid_container";
    private static final String OBJ_LOADER = "neoforge:obj";

    private GraftModels() {}

    public static void register() {
        ModelLoadingPlugin.register(context -> context.resolveModel().register(resolveContext -> {
            ResourceLocation id = resolveContext.id();
            JsonObject json = readModelJson(id);
            if (json == null) return null;
            JsonElement loader = json.get("loader");
            if (loader == null || !loader.isJsonPrimitive()) return null;
            if (OBJ_LOADER.equals(loader.getAsString())) {
                return resolveObj(id, json);
            }
            if (!FLUID_CONTAINER_LOADER.equals(loader.getAsString())) {
                return null;
            }
            ResourceLocation parent = json.has("parent")
                    ? ResourceLocation.parse(json.get("parent").getAsString())
                    : ResourceLocation.withDefaultNamespace("item/generated");
            Fluid fluid = Fluids.EMPTY;
            if (json.has("fluid")) {
                ResourceLocation fluidId = ResourceLocation.parse(json.get("fluid").getAsString());
                Fluid found = BuiltInRegistries.FLUID.get(fluidId);
                if (found == null) {
                    LOGGER.warn("Fluid container model {} references unknown fluid {}", id, fluidId);
                } else {
                    fluid = found;
                }
            }
            boolean flipGas = json.has("flip_gas") && json.get("flip_gas").isJsonPrimitive() && json.get("flip_gas").getAsBoolean();
            boolean coverIsMask = !json.has("cover_is_mask") || !json.get("cover_is_mask").isJsonPrimitive() || json.get("cover_is_mask").getAsBoolean();
            return new FluidContainerModel(parent, fluid, flipGas, coverIsMask);
        }));
    }

    private static UnbakedModel resolveObj(ResourceLocation modelId, JsonObject json) {
        if (!json.has("model")) return null;
        ResourceLocation modelPath = ResourceLocation.parse(json.get("model").getAsString());
        ResourceLocation fallbackTexture = ResourceLocation.withDefaultNamespace("block/oak_planks");
        java.util.Map<String, ResourceLocation> modelTextures = new java.util.HashMap<>();
        if (json.has("textures") && json.get("textures").isJsonObject()) {
            for (java.util.Map.Entry<String, JsonElement> entry : json.getAsJsonObject("textures").entrySet()) {
                JsonElement value = entry.getValue();
                if (!value.isJsonPrimitive()) continue;
                String tex = value.getAsString();
                ResourceLocation texture = tex.contains(":") ? ResourceLocation.tryParse(tex) : ResourceLocation.tryBuild(modelId.getNamespace(), tex);
                if (texture == null) continue;
                modelTextures.put(entry.getKey(), texture);
                if (modelTextures.size() == 1) fallbackTexture = texture;
            }
        }
        boolean flipV = json.has("flip_v") && json.get("flip_v").isJsonPrimitive() && json.get("flip_v").getAsBoolean();
        ResourceLocation parentId = json.has("parent") && json.get("parent").isJsonPrimitive()
                ? ResourceLocation.tryParse(json.get("parent").getAsString()) : null;
        return ObjParser.parse(modelId, modelPath, modelTextures, fallbackTexture, flipV, parentId, parseDisplay(json));
    }

    private static Map<ItemDisplayContext, ItemTransform> parseDisplay(JsonObject json) {
        Map<ItemDisplayContext, ItemTransform> transforms = new EnumMap<>(ItemDisplayContext.class);
        if (!json.has("display") || !json.get("display").isJsonObject()) return transforms;
        JsonObject display = json.getAsJsonObject("display");
        for (Map.Entry<String, JsonElement> entry : display.entrySet()) {
            ItemDisplayContext context = switch (entry.getKey()) {
                case "thirdperson_lefthand" -> ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
                case "thirdperson_righthand" -> ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
                case "firstperson_lefthand" -> ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
                case "firstperson_righthand" -> ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
                case "head" -> ItemDisplayContext.HEAD;
                case "gui" -> ItemDisplayContext.GUI;
                case "ground" -> ItemDisplayContext.GROUND;
                case "fixed" -> ItemDisplayContext.FIXED;
                default -> null;
            };
            if (context == null || !entry.getValue().isJsonObject()) continue;
            JsonObject transform = entry.getValue().getAsJsonObject();
            transforms.put(context, new ItemTransform(
                    vector(transform, "rotation", 0F, 0F, 0F),
                    vector(transform, "translation", 0F, 0F, 0F),
                    vector(transform, "scale", 1F, 1F, 1F)));
        }
        return transforms;
    }

    private static Vector3f vector(JsonObject object, String name, float defaultX, float defaultY, float defaultZ) {
        if (!object.has(name) || !object.get(name).isJsonArray()) return new Vector3f(defaultX, defaultY, defaultZ);
        JsonArray array = object.getAsJsonArray(name);
        float x = element(array, 0, defaultX);
        float y = element(array, 1, defaultY);
        float z = element(array, 2, defaultZ);
        return new Vector3f(x, y, z);
    }

    private static float element(JsonArray array, int index, float fallback) {
        return array.size() > index && array.get(index).isJsonPrimitive() ? array.get(index).getAsFloat() : fallback;
    }

    private static JsonObject readModelJson(ResourceLocation id) {
        ResourceLocation path = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "models/" + id.getPath() + ".json");
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(path);
        if (resource.isEmpty()) return null;
        try (InputStreamReader reader = new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)) {
            JsonElement element = JsonParser.parseReader(reader);
            return element.isJsonObject() ? element.getAsJsonObject() : null;
        } catch (Exception e) {
            LOGGER.warn("Failed to read model json {}", path, e);
            return null;
        }
    }
}
