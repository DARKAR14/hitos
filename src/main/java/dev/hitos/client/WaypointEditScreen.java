package dev.hitos.client;

import dev.hitos.Payloads;
import dev.hitos.Waypoint;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.UUID;

/** Crear ({@code original == null}) o editar un waypoint. */
class WaypointEditScreen extends Screen {
    private static final int W = 320;
    private static final int H = 232;
    private static final int DEFAULT_COLOR = 0xFF6FD6C4;

    private final Screen parent;
    private final Waypoint original;
    private final EditBox[] coords = new EditBox[3];
    private EditBox nameBox;
    private int left;
    private int top;

    // Estado del formulario: sobrevive a un cambio de tamaño de ventana.
    private boolean shared;
    private String name;
    private final String[] values = new String[3];
    private int icon;
    private final ColorPicker picker;
    private EditBox hexBox;
    /** Evita que actualizar el campo HEX vuelva a cambiar el color. */
    private boolean syncing;

    WaypointEditScreen(Screen parent, Waypoint original) {
        super(Component.translatable(original == null ? "hitos.new" : "hitos.edit"));
        this.parent = parent;
        this.original = original;
        this.name = original == null ? "" : original.name();
        this.icon = original == null ? 0 : original.icon();
        this.picker = new ColorPicker(original == null ? DEFAULT_COLOR : original.color());
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        boolean locked = original != null && original.isDeath();

        if (original == null && minecraft.player.hasPermissions(2)) {
            addRenderableWidget(Button.builder(scopeLabel(), b -> {
                shared = !shared;
                b.setMessage(scopeLabel());
            }).bounds(left + 234, top + 182, 74, 20).build());
        }

        if (values[0] == null) {
            BlockPos pos = original != null ? original.pos() : minecraft.player.blockPosition();
            values[0] = String.valueOf(pos.getX());
            values[1] = String.valueOf(pos.getY());
            values[2] = String.valueOf(pos.getZ());
        }

        nameBox = new EditBox(font, left + 12, top + 34, W - 24, 16, Component.translatable("hitos.name"));
        nameBox.setMaxLength(Waypoint.MAX_NAME);
        nameBox.setValue(name);
        nameBox.setResponder(value -> name = value);
        addRenderableWidget(nameBox);
        setInitialFocus(nameBox);

        for (int i = 0; i < 3; i++) {
            int axis = i;
            EditBox box = new EditBox(font, left + 22 + i * 74, top + 66, 56, 14, Component.literal("XYZ".substring(i, i + 1)));
            box.setMaxLength(9);
            box.setFilter(s -> s.matches("-?\\d*"));
            box.setValue(values[i]);
            box.setResponder(value -> values[axis] = value);
            box.setEditable(!locked);
            box.active = !locked;
            coords[i] = addRenderableWidget(box);
        }

        picker.place(left + 12, top + 121, W - 24);
        hexBox = new EditBox(font, left + 40, top + 185, 130, 14, Component.literal("HEX"));
        hexBox.setMaxLength(7);
        hexBox.setFilter(s -> s.matches("#?[0-9a-fA-F]{0,6}"));
        hexBox.setValue(hex());
        hexBox.setResponder(value -> {
            String digits = value.startsWith("#") ? value.substring(1) : value;
            if (!syncing && digits.length() == 6) picker.set(Integer.parseInt(digits, 16));
        });
        addRenderableWidget(hexBox);
        addRenderableWidget(Button.builder(Component.translatable("hitos.copy"),
                        b -> minecraft.keyboardHandler.setClipboard(hex()))
                .bounds(left + 176, top + 182, 52, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("hitos.save"), b -> save())
                .bounds(left + 12, top + H - 26, 104, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(left + W - 116, top + H - 26, 104, 20).build());
    }

    private Component scopeLabel() {
        return Component.translatable(shared ? "hitos.public" : "hitos.private");
    }

    private int iconX(int i) {
        return left + 17 + i * 18;
    }

    /** Icono de cada casilla: todos menos la calavera. */
    private static int iconAt(int slot) {
        return slot < Waypoint.DEATH_ICON ? slot : slot + 1;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.renderBackground(g, mouseX, mouseY, delta);
        Ui.panel(g, left, top, W, H);
        g.drawString(font, title, left + 12, top + 8, Ui.TEXT);
        g.drawString(font, Component.translatable("hitos.name"), left + 12, top + 24, Ui.MUTED);
        g.drawString(font, Component.translatable("hitos.position"), left + 12, top + 55, Ui.MUTED);
        for (int i = 0; i < 3; i++) {
            g.drawString(font, "XYZ".substring(i, i + 1), left + 12 + i * 74, top + 69, Ui.MUTED);
        }

        g.drawString(font, Component.translatable("hitos.icon"), left + 12, top + 85, Ui.MUTED);
        int hovered = -1;
        for (int i = 0; i < Waypoint.ICONS.length - 1; i++) {
            int x = iconX(i);
            int id = iconAt(i);
            boolean selected = id == icon;
            boolean hover = inside(mouseX, mouseY, x - 1, top + 96, 18);
            if (selected) g.fill(x - 2, top + 95, x + 18, top + 115, Ui.ACCENT);
            g.fill(x - 1, top + 96, x + 17, top + 114, selected || hover ? Ui.ROW_HOVER : Ui.ROW);
            Ui.icon(g, id, selected ? picker.color() : Ui.TEXT, x, top + 97);
            if (hover) hovered = id;
        }
        if (hovered >= 0) {
            g.renderTooltip(font, Component.translatable("hitos.icon." + Waypoint.ICONS[hovered]), mouseX, mouseY);
        }

        picker.render(g);
        g.drawString(font, "HEX", left + 14, top + 188, Ui.MUTED);
    }

    private String hex() {
        return String.format("#%06x", picker.color() & 0xFFFFFF);
    }

    private void syncHex() {
        syncing = true;
        hexBox.setValue(hex());
        syncing = false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 0 && picker.drag(mouseX, mouseY)) {
            syncHex();
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        picker.release();
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private static boolean inside(double mx, double my, int x, int y, int size) {
        return mx >= x && mx < x + size && my >= y && my < y + size;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (int i = 0; i < Waypoint.ICONS.length - 1; i++) {
                if (inside(mouseX, mouseY, iconX(i) - 1, top + 96, 18)) {
                    icon = iconAt(i);
                    return true;
                }
            }
            if (picker.press(mouseX, mouseY)) {
                setFocused(null);
                syncHex();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == 257 || key == 335) { // Enter
            save();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    private void save() {
        int[] pos = new int[3];
        for (int i = 0; i < 3; i++) {
            try {
                pos[i] = Integer.parseInt(values[i]);
            } catch (NumberFormatException e) {
                setFocused(coords[i]);
                return;
            }
        }
        ClientPlayNetworking.send(new Payloads.Save(new Waypoint(
                original == null ? UUID.randomUUID() : original.id(),
                name.strip(),
                original == null ? minecraft.level.dimension().location().toString() : original.dimension(),
                pos[0], pos[1], pos[2], icon, picker.color(),
                original != null ? original.kind() : (shared ? Waypoint.Kind.PUBLIC : Waypoint.Kind.NORMAL),
                original == null || original.visible(),
                original == null ? 0L : original.created())));
        onClose();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
