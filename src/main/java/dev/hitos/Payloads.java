package dev.hitos;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class Payloads {
    private Payloads() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> typeOf(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Hitos.ID, path));
    }

    /** Servidor -> cliente: la lista completa del jugador. */
    public record Sync(List<Waypoint> waypoints) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = typeOf("sync_v2");
        public static final StreamCodec<FriendlyByteBuf, Sync> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.waypoints.size());
                    p.waypoints.forEach(w -> Waypoint.write(buf, w));
                },
                buf -> {
                    int size = buf.readVarInt();
                    List<Waypoint> list = new ArrayList<>();
                    for (int i = 0; i < size; i++) list.add(Waypoint.read(buf));
                    return new Sync(list);
                });

        @Override
        public Type<Sync> type() { return TYPE; }
    }

    /** Cliente -> servidor: crear o editar. */
    public record Save(Waypoint waypoint) implements CustomPacketPayload {
        public static final Type<Save> TYPE = typeOf("save_v2");
        public static final StreamCodec<FriendlyByteBuf, Save> CODEC = StreamCodec.of(
                (buf, p) -> Waypoint.write(buf, p.waypoint),
                buf -> new Save(Waypoint.read(buf)));

        @Override
        public Type<Save> type() { return TYPE; }
    }

    /** Cliente -> servidor: eliminar. */
    public record Delete(UUID id) implements CustomPacketPayload {
        public static final Type<Delete> TYPE = typeOf("delete_v2");
        public static final StreamCodec<FriendlyByteBuf, Delete> CODEC = StreamCodec.of(
                (buf, p) -> buf.writeUUID(p.id),
                buf -> new Delete(buf.readUUID()));

        @Override
        public Type<Delete> type() { return TYPE; }
    }
}
