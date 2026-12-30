package dev.hitos;

import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Recibe de la API de Gravestones la posición exacta de cada tumba. Usa reflexión para
 * no necesitar Gravestones al compilar.
 */
final class GravestonesHook {
    private static final Map<UUID, GlobalPos> PLACED = new HashMap<>();

    private GravestonesHook() {}

    static void register() {
        try {
            Class<?> events = Class.forName("net.pneumono.gravestones.api.event.GravestonePlacementEvents");
            for (Method method : events.getMethods()) {
                if (!method.getName().equals("registerAfterPlace") || method.getParameterCount() != 2) continue;
                Class<?> type = method.getParameterTypes()[1];
                Object listener = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, m, args) -> {
                    switch (m.getName()) {
                        case "equals": return proxy == args[0];
                        case "hashCode": return System.identityHashCode(proxy);
                        case "toString": return "Hitos AfterPlace";
                        default:
                            // (server, player, deathPos, placementPos)
                            if (args != null && args.length == 4
                                    && args[1] instanceof Player player && args[3] instanceof GlobalPos pos) {
                                PLACED.put(player.getUUID(), pos);
                            }
                            return null;
                    }
                });
                method.invoke(null, ResourceLocation.fromNamespaceAndPath(Hitos.ID, "death_waypoint"), listener);
                Hitos.LOGGER.info("Conectado con la API de Gravestones");
                return;
            }
            Hitos.LOGGER.warn("Gravestones sin registerAfterPlace; se buscará el bloque de la tumba");
        } catch (ReflectiveOperationException | RuntimeException e) {
            Hitos.LOGGER.warn("API de Gravestones no disponible; se buscará el bloque de la tumba ({})", e.toString());
        }
    }

    /** La tumba avisada para este jugador, o null. Se consume al leerla. */
    static GlobalPos take(UUID player) {
        return PLACED.remove(player);
    }

    static void clear() {
        PLACED.clear();
    }
}
