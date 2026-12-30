package dev.hitos.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.hitos.Hitos;
import dev.hitos.Waypoint;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Colores y piezas de dibujo compartidas por las pantallas y el HUD. */
final class Ui {
    static final int PANEL = 0xF0161A24;
    static final int BORDER = 0xFF3A4258;
    static final int ROW = 0xFF202636;
    static final int ROW_HOVER = 0xFF2C344A;
    static final int ACCENT = 0xFF6FD6C4;
    static final int TEXT = 0xFFF2F4F8;
    static final int MUTED = 0xFF9AA3B8;

    private Ui() {}

    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        // Esquinas recortadas de 2 px para suavizar el rectángulo.
        g.fill(x + 2, y - 1, x + w - 2, y + h + 1, BORDER);
        g.fill(x - 1, y + 2, x + w + 1, y + h - 2, BORDER);
        g.fill(x, y, x + w, y + h, PANEL);
        g.fill(x + 8, y + 20, x + w - 8, y + 21, ACCENT);
    }

    /** Icono para los menús: el dibujo de 8x8 ampliado al doble. */
    static void icon(GuiGraphics g, int icon, int color, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(2f, 2f, 1f);
        icon(g, icon, color, 0, 0, 1f);
        g.pose().popPose();
    }

    /** Icono de 8x8 con un contorno oscuro de 1 px para que se distinga del fondo. */
    static void icon(GuiGraphics g, int icon, int color, int x, int y, float alpha) {
        ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(Hitos.ID,
                "textures/icon/" + Waypoint.ICONS[Math.floorMod(icon, Waypoint.ICONS.length)] + ".png");
        RenderSystem.enableBlend();
        g.setColor(0.08f, 0.08f, 0.11f, alpha);
        g.blit(texture, x - 1, y, 0, 0, 8, 8, 8, 8);
        g.blit(texture, x + 1, y, 0, 0, 8, 8, 8, 8);
        g.blit(texture, x, y - 1, 0, 0, 8, 8, 8, 8);
        g.blit(texture, x, y + 1, 0, 0, 8, 8, 8, 8);
        g.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, alpha);
        g.blit(texture, x, y, 0, 0, 8, 8, 8, 8);
        g.setColor(1f, 1f, 1f, 1f);
    }

    static String name(Waypoint w) {
        if (!w.name().isEmpty()) return w.name();
        String key = switch (w.kind()) {
            case GRAVE -> "hitos.grave";
            case DEATH -> "hitos.death";
            case NORMAL, PUBLIC -> "hitos.unnamed";
        };
        return Component.translatable(key).getString();
    }
}
