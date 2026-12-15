package dev.tastypommeslul.modcheck.client;

import dev.tastypommeslul.modcheck.ModListPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.loader.api.FabricLoader;

import java.util.List;

public class ModCheckClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        PayloadTypeRegistry.clientboundPlay().register(ModListPayload.TYPE, ModListPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ModListPayload.TYPE, ModListPayload.CODEC);

        ClientPlayNetworking.registerGlobalReceiver(ModListPayload.TYPE, ((_, _) -> {
            List<String> modIds = FabricLoader.getInstance().getAllMods()
                    .stream().map(mod -> mod.getMetadata().getId()).toList();

            ClientPlayNetworking.send(new ModListPayload(modIds));
        }));
    }
}
