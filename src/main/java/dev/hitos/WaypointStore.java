package dev.hitos;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Guarda los waypoints de cada jugador en {@code <mundo>/hitos/<uuid>.json}. */
final class WaypointStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Map<String, List<Waypoint>> cache = new HashMap<>();
    private final Path dir;

    WaypointStore(MinecraftServer server) {
        dir = server.getWorldPath(LevelResource.ROOT).resolve(Hitos.ID);
    }

    /** Lista modificable; llamar a {@link #save} después de cambiarla. */
    List<Waypoint> get(UUID player) {
        return get(player.toString());
    }

    List<Waypoint> get(String player) {
        return cache.computeIfAbsent(player, this::load);
    }

    private List<Waypoint> load(String player) {
        Path file = dir.resolve(player + ".json");
        if (!Files.exists(file)) return new ArrayList<>();
        try {
            List<Waypoint> list = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8),
                    new TypeToken<ArrayList<Waypoint>>() {}.getType());
            return list == null ? new ArrayList<>() : list;
        } catch (IOException | RuntimeException e) {
            Hitos.LOGGER.error("No se pudo leer {}; se guarda una copia .roto", file, e);
            try {
                Files.copy(file, dir.resolve(player + ".json.roto"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException copy) {
                Hitos.LOGGER.error("Tampoco se pudo copiar {}", file, copy);
            }
            return new ArrayList<>();
        }
    }

    void save(UUID player) {
        save(player.toString());
    }

    void save(String player) {
        try {
            Files.createDirectories(dir);
            Path temp = dir.resolve(player + ".tmp");
            Files.writeString(temp, GSON.toJson(get(player)), StandardCharsets.UTF_8);
            Files.move(temp, dir.resolve(player + ".json"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            Hitos.LOGGER.error("No se pudieron guardar los waypoints de {}", player, e);
        }
    }
}
