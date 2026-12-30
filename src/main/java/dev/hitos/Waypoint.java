package dev.hitos;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

import java.util.UUID;

/** Un waypoint. {@code pos} es siempre la posición real: la de la tumba en las marcas de muerte. */
public record Waypoint(UUID id, String name, String dimension, int x, int y, int z,
                       int icon, int color, Kind kind, boolean visible, long created) {

    public enum Kind { NORMAL, DEATH, GRAVE, PUBLIC }

    public static final int MAX_NAME = 32;
    /** El 8 es la calavera de las muertes; el jugador puede elegir todos los demás. */
    public static final String[] ICONS = {
            "circulo", "rombo", "pico", "hacha", "casa", "corazon", "cara_feliz", "espada", "calavera",
            "estrella", "bandera", "cofre", "cama", "arbol", "diamante", "portal", "fuego"
    };
    public static final int DEATH_ICON = 8;

    public BlockPos pos() {
        return new BlockPos(x, y, z);
    }

    public boolean isDeath() {
        return kind == Kind.GRAVE || kind == Kind.DEATH;
    }

    /** Punto sobre el que se apoya el icono: dos bloques por encima de la base. */
    public double iconY() {
        return y + 2.0;
    }

    public Waypoint withVisible(boolean value) {
        return new Waypoint(id, name, dimension, x, y, z, icon, color, kind, value, created);
    }

    public static void write(FriendlyByteBuf buf, Waypoint w) {
        buf.writeUUID(w.id);
        buf.writeUtf(w.name, MAX_NAME);
        buf.writeUtf(w.dimension, 256);
        buf.writeInt(w.x);
        buf.writeInt(w.y);
        buf.writeInt(w.z);
        buf.writeVarInt(w.icon);
        buf.writeInt(w.color);
        buf.writeEnum(w.kind);
        buf.writeBoolean(w.visible);
        buf.writeLong(w.created);
    }

    public static Waypoint read(FriendlyByteBuf buf) {
        return new Waypoint(buf.readUUID(), buf.readUtf(MAX_NAME), buf.readUtf(256),
                buf.readInt(), buf.readInt(), buf.readInt(), buf.readVarInt(), buf.readInt(),
                buf.readEnum(Kind.class), buf.readBoolean(), buf.readLong());
    }
}
