package com.magistuarmory.client.chain;

import com.magistuarmory.EpicKnights;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ChainPhysicsApi {
    private static final Map<ResourceLocation, FlailModelType> MODELS = new ConcurrentHashMap<>();

    static {
        for (String material : List.of("iron", "silver", "bronze", "steel", "gold", "tin",
                "copper", "diamond", "netherite", "stone", "wood")) {
            registerItemModel(new ResourceLocation(EpicKnights.ID, material + "_chainmorgenstern"),
                    FlailModelType.SINGLE_CHAIN);
        }
    }

    private ChainPhysicsApi() {}

    /** Register an item ID during client initialization, before the first model bake. */
    public static void registerItemModel(ResourceLocation itemId, FlailModelType type) {
        MODELS.put(itemId, type);
    }

    public static FlailModelType modelType(ResourceLocation itemId) {
        return MODELS.get(itemId);
    }

    public static Map<ResourceLocation, FlailModelType> registeredItemModels() {
        return Map.copyOf(MODELS);
    }
}
