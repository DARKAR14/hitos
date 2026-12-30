package dev.hitos.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hitos.Payloads;
import dev.hitos.Waypoint;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public class HitosClient implements ClientModInitializer {
    static List<Waypoint> waypoints = List.of();

    @Override
    public void onInitializeClient() {
        KeyMapping create = key("key.hitos.create", GLFW.GLFW_KEY_B);
        KeyMapping list = key("key.hitos.list", GLFW.GLFW_KEY_M);

        ClientPlayNetworking.registerGlobalReceiver(Payloads.Sync.TYPE, (payload, context) -> {
            waypoints = payload.waypoints();
            if (context.client().screen instanceof WaypointListScreen screen) screen.refresh();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> waypoints = List.of());

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (create.consumeClick()) open(client, true);
            while (list.consumeClick()) open(client, false);
        });

        WorldRenderEvents.LAST.register(WaypointHud::capture);
        HudRenderCallback.EVENT.register(WaypointHud::render);
    }

    private static KeyMapping key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyMapping(name, InputConstants.Type.KEYSYM, code, "key.categories.hitos"));
    }

    private static void open(Minecraft client, boolean create) {
        if (client.player == null || client.screen != null) return;
        if (!ClientPlayNetworking.canSend(Payloads.Save.TYPE)) {
            client.player.displayClientMessage(Component.translatable("hitos.no_server"), true);
            return;
        }
        client.setScreen(create ? new WaypointEditScreen(null, null) : new WaypointListScreen());
    }
}
