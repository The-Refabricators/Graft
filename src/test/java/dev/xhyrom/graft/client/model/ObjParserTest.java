package dev.xhyrom.graft.client.model;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ObjParserTest {
    @Test
    void resolvesHashPrefixedModelTextureKey() {
        ResourceLocation fallback = ResourceLocation.withDefaultNamespace("block/oak_planks");
        ResourceLocation brazier = ResourceLocation.fromNamespaceAndPath("create", "block/blaze_heater_brazier");

        assertEquals(brazier, ObjParser.resolveTexture("#0", "createaddition",
                Map.of("0", brazier), fallback));
    }

    @Test
    void resolvesNamespacedAndRelativeMaterialTextures() {
        ResourceLocation fallback = ResourceLocation.withDefaultNamespace("block/oak_planks");

        assertEquals(ResourceLocation.fromNamespaceAndPath("create", "block/brass"),
                ObjParser.resolveTexture("create:block/brass", "createaddition", Map.of(), fallback));
        assertEquals(ResourceLocation.fromNamespaceAndPath("createaddition", "block/side"),
                ObjParser.resolveTexture("block/side", "createaddition", Map.of(), fallback));
    }

    @Test
    void fallsBackForUnknownHashKeyOrInvalidPath() {
        ResourceLocation fallback = ResourceLocation.withDefaultNamespace("block/oak_planks");

        assertEquals(fallback, ObjParser.resolveTexture("#missing", "createaddition", Map.of(), fallback));
        assertEquals(fallback, ObjParser.resolveTexture("#0", "createaddition", Map.of(), fallback));
    }
}
