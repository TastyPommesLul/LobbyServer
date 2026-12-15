package dev.tastypommeslul;

import net.minestom.server.Auth;
import net.minestom.server.MinecraftServer;
import net.minestom.server.event.GlobalEventHandler;
import net.minestom.server.event.player.AsyncPlayerConfigurationEvent;
import net.minestom.server.instance.Instance;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class Main {
    static void main() {
        Properties properties = new Properties();
        try (InputStream in = Files.newInputStream(Path.of("server.properties"))) {
            properties.load(in);
        } catch (IOException e) {
            throw new RuntimeException("Could not read server.properties", e);
        }
        String secret = properties.getProperty("secret");
        if (secret.isBlank()) {
            throw new IllegalArgumentException("secret is missing");
        }
        MinecraftServer server = MinecraftServer.init(new Auth.Velocity(secret));

        Instance instance = MinecraftServer.getInstanceManager().createInstanceContainer();
        GlobalEventHandler globalEventHandler = MinecraftServer.getGlobalEventHandler();
        globalEventHandler.addListener(AsyncPlayerConfigurationEvent.class, event -> {
            event.setSpawningInstance(instance);
            event.getPlayer().sendPluginMessage("BungeeCord", "GetServers");
        });

        server.start("0.0.0.0", Integer.parseInt(properties.getProperty("port")));
    }
}
