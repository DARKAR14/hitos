package dev.hitos.client;

import dev.hitos.Waypoint;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Proyecta cada waypoint a la pantalla y lo dibuja en el HUD. Mide lo mismo a cualquier
 * distancia, se ve a través de los bloques y no depende de la distancia de renderizado.
 */
final class WaypointHud {
    /** El icono de 8x8 se dibuja a tamaño real y crece un poco al mirarlo. */
    private static final float SIZE = 1f;
    private static final float AIMED_GROWTH = 1.25f;
    private static final int AIM_RADIUS = 8;
    /** Opacidad: 100 % hasta NEAR metros, baja hasta MIN_ALPHA a partir de FAR. */
    private static final double NEAR = 16;
    private static final double FAR = 512;
    private static final float MIN_ALPHA = 0.2f;

    private static final Matrix4f VIEW_PROJECTION = new Matrix4f();
    private static Vec3 camera;

    private WaypointHud() {}

    /** Posición en pantalla: (x, y) es el centro del icono. */
    private record Marker(Waypoint waypoint, float x, float y, float alpha, double meters) {}

    static void capture(WorldRenderContext context) {
        VIEW_PROJECTION.set(context.projectionMatrix()).mul(context.positionMatrix());
        camera = context.camera().getPosition();
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.player == null || client.options.hideGui || camera == null) return;
        // Con el inventario o cualquier menú abierto no se dibuja nada; el chat sí los deja ver.
        if (client.screen != null && !(client.screen instanceof ChatScreen)) return;

        String dimension = client.level.dimension().location().toString();
        int width = g.guiWidth();
        int height = g.guiHeight();
        float size = SIZE;
        Vec3 eyes = client.player.getEyePosition();

        List<Marker> markers = new ArrayList<>();
        Marker aimed = null;
        double best = AIM_RADIUS * AIM_RADIUS;

        for (Waypoint w : HitosClient.waypoints) {
            if (!w.visible() || !w.dimension().equals(dimension)) continue;

            Vector4f point = new Vector4f(
                    (float) (w.x() + 0.5 - camera.x),
                    (float) (w.iconY() - camera.y),
                    (float) (w.z() + 0.5 - camera.z), 1f);
            VIEW_PROJECTION.transform(point);
            if (point.w <= 0.05f) continue; // detrás de la cámara

            float x = (point.x / point.w * 0.5f + 0.5f) * width;
            // El icono se apoya sobre el punto para que no se hunda en el suelo al alejarse.
            float y = (0.5f - point.y / point.w * 0.5f) * height - 4 * size;
            if (x < -16 || y < -16 || x > width + 16 || y > height + 16) continue;

            double meters = Math.sqrt(eyes.distanceToSqr(w.x() + 0.5, w.y() + 0.5, w.z() + 0.5));
            float fade = (float) Math.max(0, Math.min(1, (meters - NEAR) / (FAR - NEAR)));
            Marker marker = new Marker(w, x, y, 1f - fade * (1f - MIN_ALPHA), meters);
            markers.add(marker);

            double dx = x - width / 2.0;
            double dy = y - height / 2.0;
            if (dx * dx + dy * dy <= best) {
                best = dx * dx + dy * dy;
                aimed = marker;
            }
        }

        for (Marker marker : markers) {
            if (marker != aimed) icon(g, marker, size);
        }
        if (aimed != null) {
            icon(g, aimed, size * AIMED_GROWTH);
            label(g, client, aimed, size);
        }
    }

    private static void icon(GuiGraphics g, Marker marker, float size) {
        g.pose().pushPose();
        g.pose().translate(marker.x(), marker.y(), 0);
        g.pose().scale(size, size, 1f);
        Ui.icon(g, marker.waypoint().icon(), marker.waypoint().color(), -4, -4, marker.alpha());
        g.pose().popPose();
    }

    /** Nombre y distancia, solo para el waypoint que se está mirando. */
    private static void label(GuiGraphics g, Minecraft client, Marker marker, float size) {
        Waypoint w = marker.waypoint();
        String name = Ui.name(w);
        String distance = Math.round(marker.meters()) + " m";
        int half = Math.max(client.font.width(name), client.font.width(distance)) / 2 + 5;
        float textSize = 0.75f;

        g.pose().pushPose();
        g.pose().translate(marker.x(), marker.y() + 4 * size * AIMED_GROWTH + 3, 10);
        g.pose().scale(textSize, textSize, 1f);
        g.fill(-half, 0, half, 23, fade(0xC0101420, marker.alpha()));
        g.fill(-half, 0, half, 1, fade(w.color(), marker.alpha()));
        g.drawCenteredString(client.font, name, 0, 4, fade(Ui.TEXT, marker.alpha()));
        g.drawCenteredString(client.font, distance, 0, 14, fade(Ui.MUTED, marker.alpha()));
        g.pose().popPose();
    }

    private static int fade(int argb, float alpha) {
        return (Math.round((argb >>> 24) * alpha) << 24) | (argb & 0xFFFFFF);
    }
}
