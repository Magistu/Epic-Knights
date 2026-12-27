package com.magistuarmory.client.chain.forge;

import com.magistuarmory.EpicKnights;
import com.magistuarmory.client.chain.ChainPhysicsApi;
import com.magistuarmory.client.chain.FlailModel;
import com.magistuarmory.client.chain.FlailModelType;
import com.magistuarmory.config.ModConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import me.shedaniel.autoconfig.AutoConfig;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = EpicKnights.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ChainPhysicsRenderer {
    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        ModList.get().getModContainerById(EpicKnights.ID).orElseThrow().registerExtensionPoint(
                ConfigScreenHandler.ConfigScreenFactory.class, () -> new ConfigScreenHandler.ConfigScreenFactory(
                        (mc, parent) -> AutoConfig.getConfigScreen(ModConfig.class, parent).get()));
    }

    @SubscribeEvent
    public static void bake(ModelEvent.ModifyBakingResult event) {
        ChainPhysicsApi.registeredItemModels().forEach((id, type) ->
                event.getModels().computeIfPresent(new ModelResourceLocation(id, "inventory"),
                        (key, model) -> new SwingModel(model, type)));
    }

    private static final class SwingModel extends BakedModelWrapper<BakedModel> {
        private final ItemOverrides overrides;

        SwingModel(BakedModel original, FlailModelType type) {
            super(original);
            overrides = new ItemOverrides() {
                @Override
                public BakedModel resolve(BakedModel model, ItemStack stack, ClientLevel level,
                                          LivingEntity owner, int seed) {
                    BakedModel resolved = original.getOverrides().resolve(original, stack, level, owner, seed);
                    if (owner == null || resolved != original) return resolved;
                    return new BakedModelWrapper<BakedModel>(original) {
                        @Override
                        public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean left) {
                            BakedModel held = original.applyTransform(context, pose, left);
                            return new FlailModel(held, type, owner).animate(context, pose);
                        }
                    };
                }
            };
        }

        @Override public ItemOverrides getOverrides() { return overrides; }
    }
}
