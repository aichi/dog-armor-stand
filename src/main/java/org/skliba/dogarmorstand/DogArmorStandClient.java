package org.skliba.dogarmorstand;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;

public final class DogArmorStandClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockEntityRendererRegistry.register(
                DogArmorStandMod.DOG_ARMOR_STAND_BLOCK_ENTITY,
                DogArmorStandArmorRenderer::new);
    }
}
