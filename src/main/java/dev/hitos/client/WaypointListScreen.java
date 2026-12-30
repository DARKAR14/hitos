package dev.hitos.client;

import dev.hitos.Payloads;
import dev.hitos.Waypoint;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Menú con todos los waypoints: mostrar/ocultar, editar y eliminar. */
class WaypointListScreen extends Screen {
    private static final int W = 320;
    private static final int ROW = 28;

    private int left;
    private int top;
    private int panelHeight;
    private int rows;
    private int scroll;
    private UUID confirmDelete;

    WaypointListScreen() {
        super(Component.translatable("hitos.title"));
    }

    @Override
    protected void init() {
        rows = Math.max(1, Math.min(7, (height - 80) / ROW));
        panelHeight = rows * ROW + 58;
        left = (width - W) / 2;
        top = (height - panelHeight) / 2;
        refresh();
    }

    /** Reconstruye los botones; también lo llama la red cuando cambia la lista. */
    void refresh() {
        clearWidgets();
        List<Waypoint> list = sorted();
        scroll = Math.max(0, Math.min(scroll, list.size() - rows));

        for (int i = 0; i < rows && scroll + i < list.size(); i++) {
            Waypoint w = list.get(scroll + i);
            int y = top + 26 + i * ROW + 4;
            if (w.kind() == Waypoint.Kind.PUBLIC && !minecraft.player.hasPermissions(2)) continue;
            button(w.visible() ? "hitos.hide" : "hitos.show", left + W - 177, y, 48,
                    () -> ClientPlayNetworking.send(new Payloads.Save(w.withVisible(!w.visible()))));
            button("hitos.edit_short", left + W - 127, y, 40,
                    () -> minecraft.setScreen(new WaypointEditScreen(this, w)));
            teleportButton(w, left + W - 85, y);
            // Segundo clic para confirmar.
            button(w.id().equals(confirmDelete) ? "hitos.confirm" : "hitos.delete", left + W - 56, y, 48, () -> {
                if (w.id().equals(confirmDelete)) {
                    ClientPlayNetworking.send(new Payloads.Delete(w.id()));
                    confirmDelete = null;
                } else {
                    confirmDelete = w.id();
                    refresh();
                }
            });
        }

        addRenderableWidget(Button.builder(Component.translatable("hitos.new"),
                        b -> minecraft.setScreen(new WaypointEditScreen(this, null)))
                .bounds(left + 8, top + panelHeight - 26, 148, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(left + W - 156, top + panelHeight - 26, 148, 20).build());
    }

    /** Usa /tp, así que el servidor exige los mismos permisos que al escribirlo. */
    private void teleportButton(Waypoint w, int x, int y) {
        boolean allowed = minecraft.player.hasPermissions(2);
        Button button = Button.builder(Component.translatable("hitos.tp"), b -> teleport(w))
                .bounds(x, y, 27, 18)
                .tooltip(Tooltip.create(Component.translatable(allowed ? "hitos.tp.hint" : "hitos.tp.no_permission")))
                .build();
        button.active = allowed;
        addRenderableWidget(button);
    }

    private void teleport(Waypoint w) {
        // En una tumba se aparece encima del bloque, no dentro.
        int y = w.isDeath() ? w.y() + 1 : w.y();
        if (w.dimension().equals(minecraft.level.dimension().location().toString())) {
            y = Math.max(y, minecraft.level.getMinBuildHeight() + 1); // muertes en el vacío
        }
        minecraft.player.connection.sendCommand("execute in " + w.dimension() + " run tp @s "
                + (w.x() + 0.5) + " " + y + " " + (w.z() + 0.5));
        onClose();
    }

    private void button(String key, int x, int y, int width, Runnable action) {
        addRenderableWidget(Button.builder(Component.translatable(key), b -> action.run())
                .bounds(x, y, width, 18).build());
    }

    /** Primero la dimensión actual; dentro de cada grupo, los más recientes. */
    private List<Waypoint> sorted() {
        String here = minecraft.level.dimension().location().toString();
        return HitosClient.waypoints.stream()
                .sorted(Comparator.<Waypoint, Boolean>comparing(w -> !w.dimension().equals(here))
                        .thenComparing(Comparator.comparingLong(Waypoint::created).reversed()))
                .toList();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.renderBackground(g, mouseX, mouseY, delta);
        Ui.panel(g, left, top, W, panelHeight);
        g.drawString(font, title, left + 12, top + 8, Ui.TEXT);

        List<Waypoint> list = sorted();
        String count = String.valueOf(list.size());
        g.drawString(font, count, left + W - 12 - font.width(count), top + 8, Ui.MUTED);
        if (list.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("hitos.empty"), width / 2, top + 40, Ui.MUTED);
            return;
        }

        String here = minecraft.level.dimension().location().toString();
        for (int i = 0; i < rows && scroll + i < list.size(); i++) {
            Waypoint w = list.get(scroll + i);
            int y = top + 26 + i * ROW;
            boolean hover = mouseX >= left + 6 && mouseX < left + W - 6 && mouseY >= y && mouseY < y + ROW - 2;
            g.fill(left + 6, y, left + W - 6, y + ROW - 2, hover ? Ui.ROW_HOVER : Ui.ROW);
            g.fill(left + 6, y, left + 8, y + ROW - 2, w.color());
            Ui.icon(g, w.icon(), w.color(), left + 13, y + 5);

            String scope = w.kind() == Waypoint.Kind.PUBLIC
                    ? Component.translatable("hitos.public").getString() + " · " : "";
            String detail = scope + w.x() + ", " + w.y() + ", " + w.z();
            if (w.dimension().equals(here)) {
                detail += "  " + Math.round(Math.sqrt(minecraft.player.distanceToSqr(w.x() + 0.5, w.y(), w.z() + 0.5))) + " m";
            } else {
                detail += "  " + w.dimension().substring(w.dimension().indexOf(':') + 1);
            }
            int room = w.kind() == Waypoint.Kind.PUBLIC && !minecraft.player.hasPermissions(2)
                    ? W - 50 : W - 216;
            g.drawString(font, font.plainSubstrByWidth(Ui.name(w), room), left + 35, y + 4, w.visible() ? Ui.TEXT : Ui.MUTED);
            // Las coordenadas van algo más pequeñas para que quepan junto a los botones.
            g.pose().pushPose();
            g.pose().translate(left + 35, y + 16, 0);
            float scale = Math.min(1f, room / (float) font.width(detail));
            g.pose().scale(scale, scale, 1f);
            g.drawString(font, detail, 0, 0, Ui.MUTED);
            g.pose().popPose();
        }

        if (list.size() > rows) {
            int track = rows * ROW - 2;
            int thumb = Math.max(10, track * rows / list.size());
            int offset = (track - thumb) * scroll / (list.size() - rows);
            g.fill(left + W - 4, top + 26 + offset, left + W - 2, top + 26 + offset + thumb, Ui.ACCENT);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scroll -= (int) Math.signum(vertical);
        refresh();
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
