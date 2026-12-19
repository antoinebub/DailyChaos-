package fr.dailychaos.client;

import fr.dailychaos.WheelPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

public final class DailyChaosClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(WheelPayload.TYPE, (payload, context) ->
            context.client().execute(() -> context.client().setScreenAndShow(
                new WheelScreen(payload.prizes().split("\\|"), payload.selected(), payload.durationTicks())
            )
        );
    }
}
