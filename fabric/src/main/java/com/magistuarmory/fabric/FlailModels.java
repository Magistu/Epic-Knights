package com.magistuarmory.fabric;

import com.magistuarmory.client.chain.ChainPhysicsApi;
import com.magistuarmory.client.chain.FlailModel;
import com.magistuarmory.client.chain.FlailModelType;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.ModelLoadingRegistry;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;
import java.util.List;
import java.util.function.Function;

public final class FlailModels implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModelLoadingRegistry.INSTANCE.registerVariantProvider(resources -> (id, context) -> {
            if (!"inventory".equals(id.getVariant())) return null;
            FlailModelType type = ChainPhysicsApi.modelType(new ResourceLocation(id.getNamespace(), id.getPath()));
            if (type == null) return null;

            // Load the underlying JSON by path to avoid resolving this inventory variant again.
            ResourceLocation path = new ResourceLocation(id.getNamespace(), "item/" + id.getPath());
            UnbakedModel source = context.loadModel(path);
            return source instanceof BlockModel block ? new Variant(path, block, type) : null;
        });
    }

    private record Variant(ResourceLocation path, BlockModel source, FlailModelType type) implements UnbakedModel {
        @Override public Collection<ResourceLocation> getDependencies() { return source.getDependencies(); }
        @Override public void resolveParents(Function<ResourceLocation, UnbakedModel> resolver) {
            source.resolveParents(resolver);
        }

        @Override
        public BakedModel bake(ModelBaker baker, Function<Material, TextureAtlasSprite> sprites,
                               ModelState state, ResourceLocation id) {
            BakedModel original = baker.bake(path, state);
            if (original == null || original.isCustomRenderer()) return original;
            ItemOverrides overrides = new ItemOverrides(baker, source, List.of()) {
                @Override
                public BakedModel resolve(BakedModel model, ItemStack stack, ClientLevel level,
                                          LivingEntity owner, int seed) {
                    BakedModel resolved = original.getOverrides().resolve(original, stack, level, owner, seed);
                    if (owner == null || resolved != original) return resolved;
                    return new HeldModel(original, type, owner);
                }
            };
            return new ForwardingBakedModel() {
                { wrapped = original; }
                @Override public ItemOverrides getOverrides() { return overrides; }
            };
        }
    }

    // Only this per-render wrapper holds the owner and animated geometry, never the baked cache.
    private static final class HeldModel extends ForwardingBakedModel {
        private final ItemTransforms transforms;

        HeldModel(BakedModel original, FlailModelType type, LivingEntity owner) {
            wrapped = original;
            ItemTransforms base = original.getTransforms();
            transforms = new ItemTransforms(base) {
                @Override
                public ItemTransform getTransform(ItemDisplayContext context) {
                    wrapped = original;
                    ItemTransform transform = base.getTransform(context);
                    if (!context.firstPerson() && context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                            && context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) return transform;

                    return new ItemTransform(transform.rotation, transform.translation, transform.scale) {
                        @Override
                        public void apply(boolean leftHand, PoseStack pose) {
                            transform.apply(leftHand, pose);
                            wrapped = new FlailModel(original, type, owner).animate(context, pose);
                        }
                    };
                }
            };
        }

        @Override public ItemTransforms getTransforms() { return transforms; }
    }
}
