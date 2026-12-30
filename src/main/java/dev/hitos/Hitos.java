package dev.hitos;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.UUID;

public class Hitos implements ModInitializer {
    public static final String ID = "hitos";
    public static final Logger LOGGER = LoggerFactory.getLogger(ID);

    private static final String PUBLIC = "public";
    private static final int MAX_WAYPOINTS = 500;
    /** Ticks que se espera tras la muerte para que Gravestones termine de colocar la tumba. */
    private static final int[] SEARCH_TICKS = {3, 20, 60};
    private static final int SEARCH_XZ = 6;
    private static final int SEARCH_Y = 8;

    private record Pending(UUID player, ResourceKey<Level> dimension, BlockPos pos, int died, int attempt) {}

    private static final List<Pending> PENDING = new ArrayList<>();
    private static final Set<UUID> WAITING = new HashSet<>();
    private static WaypointStore store;

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playS2C().register(Payloads.Sync.TYPE, Payloads.Sync.CODEC);
        PayloadTypeRegistry.playC2S().register(Payloads.Save.TYPE, Payloads.Save.CODEC);
        PayloadTypeRegistry.playC2S().register(Payloads.Delete.TYPE, Payloads.Delete.CODEC);

        if (FabricLoader.getInstance().isModLoaded("gravestones")) GravestonesHook.register();

        ServerLifecycleEvents.SERVER_STARTING.register(server -> store = new WaypointStore(server));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            store = null;
            PENDING.clear();
            WAITING.clear();
            GravestonesHook.clear();
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            WAITING.add(handler.getPlayer().getUUID());
            sync(handler.getPlayer());
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                WAITING.remove(handler.getPlayer().getUUID()));

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof ServerPlayer player) || store == null) return;
            GlobalPos grave = GravestonesHook.take(player.getUUID());
            if (grave != null) {
                addDeath(player.server, player.getUUID(), grave.dimension(), grave.pos(), true);
                return;
            }
            // Sin aviso de la API: se busca el bloque durante unos segundos.
            PENDING.add(new Pending(player.getUUID(), player.level().dimension(), player.blockPosition(),
                    player.server.getTickCount(), 0));
        });
        ServerTickEvents.END_SERVER_TICK.register(Hitos::processPending);

        ServerPlayNetworking.registerGlobalReceiver(Payloads.Save.TYPE,
                (payload, context) -> save(context.player(), payload.waypoint()));
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Delete.TYPE, (payload, context) -> {
            if (store.get(PUBLIC).stream().anyMatch(w -> w.id().equals(payload.id()))) {
                if (!context.player().hasPermissions(2)) return;
                store.get(PUBLIC).removeIf(w -> w.id().equals(payload.id()));
                publish(context.player().server);
                return;
            }
            UUID id = context.player().getUUID();
            if (store.get(id).removeIf(w -> w.id().equals(payload.id()))) {
                store.save(id);
                sync(context.player());
            }
        });

        // Solo hay marcas de tumba si se encontró un bloque de Gravestones, así que sin el mod no hace nada.
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!WAITING.isEmpty() && server.getTickCount() % 20 == 0) {
                for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
                    if (WAITING.contains(viewer.getUUID())) sync(viewer);
                }
            }
            if (store != null && server.getTickCount() % 20 == 0) removeGoneGraves(server);
        });
    }

    private static void processPending(MinecraftServer server) {
        if (store == null || PENDING.isEmpty()) return;
        int now = server.getTickCount();
        List<Pending> retry = new ArrayList<>();
        Iterator<Pending> it = PENDING.iterator();
        while (it.hasNext()) {
            Pending p = it.next();
            if (now < p.died() + SEARCH_TICKS[p.attempt()]) continue;
            it.remove();
            ServerLevel level = server.getLevel(p.dimension());
            BlockPos grave = level == null ? null : findGrave(level, p.pos(), p.player());
            if (grave != null) {
                addDeath(server, p.player(), p.dimension(), grave, true);
            } else if (p.attempt() + 1 < SEARCH_TICKS.length) {
                retry.add(new Pending(p.player(), p.dimension(), p.pos(), p.died(), p.attempt() + 1));
            } else {
                LOGGER.info("No se encontró ninguna tumba cerca de {}; marca de muerte sin tumba", p.pos().toShortString());
                addDeath(server, p.player(), p.dimension(), p.pos(), false);
            }
        }
        PENDING.addAll(retry);
    }

    private static void addDeath(MinecraftServer server, UUID id, ResourceKey<Level> dimension,
                                 BlockPos pos, boolean grave) {
        String dim = dimension.location().toString();
        List<Waypoint> list = store.get(id);
        // Una tumba nueva en el mismo bloque sustituye a la marca anterior.
        if (grave) {
            list.removeIf(w -> w.kind() == Waypoint.Kind.GRAVE && w.dimension().equals(dim) && w.pos().equals(pos));
            LOGGER.info("Marca enlazada a la tumba en {}", pos.toShortString());
        }
        list.add(new Waypoint(UUID.randomUUID(), "", dim, pos.getX(), pos.getY(), pos.getZ(),
                Waypoint.DEATH_ICON, grave ? 0xFFE8E8F0 : 0xFFFF5555,
                grave ? Waypoint.Kind.GRAVE : Waypoint.Kind.DEATH, true, System.currentTimeMillis()));
        store.save(id);
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        if (player != null) sync(player);
    }

    private static boolean isGrave(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) == null) return false;
        ResourceLocation block = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
        String namespace = block.getNamespace();
        String path = block.getPath();
        // En Gravestones hay lápidas decorativas: solo cuenta la que guarda objetos.
        if (namespace.equals("gravestones")) return path.equals("gravestone_technical");
        // Otros mods de tumbas.
        return namespace.contains("grave") || path.contains("gravestone") || path.contains("tombstone")
                || path.equals("grave");
    }

    /** La tumba sin marcar más cercana al lugar de la muerte, o null. */
    private static BlockPos findGrave(ServerLevel level, BlockPos death, UUID player) {
        String dim = level.dimension().location().toString();
        // Al morir en el vacío la tumba queda dentro de los límites del mundo.
        int y = Math.max(level.getMinBuildHeight(), Math.min(level.getMaxBuildHeight() - 1, death.getY()));
        BlockPos origin = new BlockPos(death.getX(), y, death.getZ());
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-SEARCH_XZ, -SEARCH_Y, -SEARCH_XZ),
                origin.offset(SEARCH_XZ, SEARCH_Y, SEARCH_XZ))) {
            if (!level.isLoaded(pos) || !isGrave(level, pos)) continue;
            double distance = pos.distSqr(origin);
            if (distance >= bestDistance) continue;
            BlockPos found = pos.immutable();
            boolean taken = store.get(player).stream().anyMatch(w ->
                    w.kind() == Waypoint.Kind.GRAVE && w.dimension().equals(dim) && w.pos().equals(found));
            if (taken) continue;
            best = found;
            bestDistance = distance;
        }
        return best;
    }

    private static void save(ServerPlayer player, Waypoint incoming) {
        boolean shared = incoming.kind() == Waypoint.Kind.PUBLIC;
        if (shared && !player.hasPermissions(2)) return;
        UUID id = player.getUUID();
        List<Waypoint> list = shared ? store.get(PUBLIC) : store.get(id);
        if (!shared && store.get(PUBLIC).stream().anyMatch(w -> w.id().equals(incoming.id()))) return;
        int index = -1;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id().equals(incoming.id())) index = i;
        }
        if (index < 0 && list.size() >= MAX_WAYPOINTS) return;
        if (ResourceLocation.tryParse(incoming.dimension()) == null) return;

        String name = incoming.name().strip();
        int icon = Math.floorMod(incoming.icon(), Waypoint.ICONS.length);
        int color = incoming.color() | 0xFF000000;

        if (index < 0) {
            if (incoming.kind() != Waypoint.Kind.NORMAL && !shared) return;
            list.add(new Waypoint(shared ? UUID.randomUUID() : incoming.id(), name, incoming.dimension(), incoming.x(), incoming.y(), incoming.z(),
                    icon, color, shared ? Waypoint.Kind.PUBLIC : Waypoint.Kind.NORMAL, incoming.visible(), System.currentTimeMillis()));
        } else {
            Waypoint old = list.get(index);
            // Las marcas de muerte conservan su posición original.
            boolean locked = old.isDeath();
            list.set(index, new Waypoint(old.id(), name,
                    locked ? old.dimension() : incoming.dimension(),
                    locked ? old.x() : incoming.x(),
                    locked ? old.y() : incoming.y(),
                    locked ? old.z() : incoming.z(),
                    icon, color, old.kind(), incoming.visible(), old.created()));
        }
        if (shared) publish(player.server);
        else {
            store.save(id);
            sync(player);
        }
    }

    private static void publish(MinecraftServer server) {
        store.save(PUBLIC);
        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) sync(viewer);
    }

    /** Borra las marcas cuya tumba ya no está. En chunks sin cargar se conservan. */
    private static void removeGoneGraves(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            UUID id = player.getUUID();
            boolean changed = store.get(id).removeIf(w -> {
                if (w.kind() != Waypoint.Kind.GRAVE) return false;
                ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION,
                        ResourceLocation.parse(w.dimension())));
                if (level == null || !level.isLoaded(w.pos())) return false;
                return !isGrave(level, w.pos());
            });
            if (changed) {
                store.save(id);
                sync(player);
            }
        }
    }

    private static void sync(ServerPlayer player) {
        if (ServerPlayNetworking.canSend(player, Payloads.Sync.TYPE)) {
            List<Waypoint> visible = new ArrayList<>(store.get(player.getUUID()));
            visible.addAll(store.get(PUBLIC));
            ServerPlayNetworking.send(player, new Payloads.Sync(visible));
            WAITING.remove(player.getUUID());
        }
    }
}
