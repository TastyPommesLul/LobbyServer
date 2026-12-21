package dev.tastypommeslul;

import net.minestom.server.coordinate.Pos;

import java.util.List;
import java.util.Optional;

public record NpcConfig(List<String> ops, Pos spawnPos, List<ServerNpc> serverNpcs) {
    public record ServerNpc(String name, Pos position, String serverName, List<Mod> mods) {}
    public record Mod(String id, String name, String url) {
        public Optional<String> urlOrEmpty() {
            if (url == null || url.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(url);
        }
    }
}
