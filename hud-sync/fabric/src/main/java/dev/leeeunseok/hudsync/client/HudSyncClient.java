package dev.leeeunseok.hudsync.client;

import dev.leeeunseok.hudsync.client.hud.VitalsHud;
import dev.leeeunseok.hudsync.client.net.HelloPayload;
import dev.leeeunseok.hudsync.client.net.Protocol;
import dev.leeeunseok.hudsync.client.net.StatePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ServerboundPlayChannelEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.resources.Identifier;

import java.util.List;

public final class HudSyncClient implements ClientModInitializer {
    private static final List<Identifier> REPLACED = List.of(
            VanillaHudElements.HEALTH_BAR, VanillaHudElements.INFO_BAR, VanillaHudElements.EXPERIENCE_LEVEL);

    private final VitalsHud hud = new VitalsHud();
    private boolean helloSent;

    @Override
    public void onInitializeClient() {
        PayloadTypeRegistry.clientboundPlay().register(StatePayload.TYPE, StatePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(HelloPayload.TYPE, HelloPayload.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(StatePayload.TYPE, (payload, context) -> {
            if (payload.state() != null) hud.apply(payload.state());
        });

        // JOIN 시점에는 서버가 받을 채널을 아직 안 알려 줬을 수 있어서 채널 등록 때도 확인한다
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> sendHello());
        ServerboundPlayChannelEvents.REGISTER.register((handler, sender, client, channels) -> client.execute(this::sendHello));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
            helloSent = false;
            hud.reset();
        }));

        for (Identifier id : REPLACED) {
            HudElementRegistry.replaceElement(id, vanilla -> (graphics, delta) -> {
                if (!hud.active()) vanilla.extractRenderState(graphics, delta);
            });
        }
        HudElementRegistry.addLast(Protocol.id("vitals"), (graphics, delta) -> hud.draw(graphics));
    }

    private void sendHello() {
        if (helloSent || !ClientPlayNetworking.canSend(HelloPayload.TYPE)) return;
        ClientPlayNetworking.send(new HelloPayload(Protocol.VERSION));
        helloSent = true;
    }
}
