package dev.tastypommeslul;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.minestom.server.Auth;
import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.metadata.villager.VillagerMeta;
import net.minestom.server.event.GlobalEventHandler;
import net.minestom.server.event.player.AsyncPlayerConfigurationEvent;
import net.minestom.server.event.player.PlayerEntityInteractEvent;
import net.minestom.server.event.player.PlayerSpawnEvent;
import net.minestom.server.event.server.ServerListPingEvent;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;
import net.minestom.server.network.NetworkBuffer;
import net.minestom.server.ping.Status;
import net.minestom.server.tag.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Properties;

public class Lobby {
    public static final Logger LOGGER = LoggerFactory.getLogger("Lobby");
    private static final Path CONFIG_FILE = Paths.get("config", "servers.json");
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
            .create();
    private static final MiniMessage mm = MiniMessage.miniMessage();
    public static Tag<Boolean> OP = Tag.Boolean("op");
    public static Tag<String> BACKEND = Tag.String("backend");
    public static NpcConfig npcConfig = new NpcConfig(List.of(), List.of());
    static void main() {
        Instant start = Instant.now();
        Properties properties = new Properties();
        Path serverPropertiesPath = Path.of("server.properties");
        if (!new File("server.properties").exists()) {
            try {
                Files.createFile(serverPropertiesPath);
            } catch (IOException e) {
                throw new RuntimeException("Couldn't create server.properties");
            }
        }
        try (InputStream in = Files.newInputStream(serverPropertiesPath)) {
            properties.load(in);
        } catch (IOException e) {
            throw new RuntimeException("Couldn't read server.properties", e);
        }
        String secret = properties.getProperty("secret");
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("Missing 'secret' in server.properties (set it to your Velocity forwarding secret)");
        }
        MinecraftServer server = MinecraftServer.init(new Auth.Velocity(secret));
        MinecraftServer.setBrandName("Tasty Lobby");
        load();

        Instance instance = MinecraftServer.getInstanceManager().createInstanceContainer();
        instance.setGenerator(unit -> {
            unit.modifier().fillHeight(0, 1, Block.BEDROCK);
            unit.modifier().fillHeight(1, 3, Block.DIRT);
            unit.modifier().fillHeight(3, 4, Block.GRASS_BLOCK);
        });
        GlobalEventHandler globalEventHandler = MinecraftServer.getGlobalEventHandler();

        MinecraftServer.getCommandManager().register(new NpcCommand());
        init(globalEventHandler, instance);

        LOGGER.info("Starting server on port {}", properties.getProperty("port"));
        server.start("0.0.0.0", Integer.parseInt(properties.getProperty("port")));
        LOGGER.info("took {}ms to start", Duration.between(start, Instant.now()).toMillis());
        initNpcs(instance, globalEventHandler);
    }

    public static void init(GlobalEventHandler globalEventHandler, Instance instance) {
        globalEventHandler.addListener(AsyncPlayerConfigurationEvent.class, event -> {
            event.setSpawningInstance(instance);
            Player player = event.getPlayer();
            player.setRespawnPoint(new Pos(0.5, 4, 0.5));
            player.setTag(OP, npcConfig.ops().stream().anyMatch(e -> e.equalsIgnoreCase(player.getUsername())));
        });

        globalEventHandler.addListener(PlayerSpawnEvent.class, event -> {
            byte[] data = ByteBuffer.allocate(5)
                    .put((byte) 0)
                    .putInt(424242)
                    .array();



            event.getPlayer().sendPluginMessage("xaeroworldmap:main", data);
            event.getPlayer().sendPluginMessage("xaerominimap:main", data);
            LOGGER.info("Player {} joined the game!", event.getPlayer().getUsername());
        });

        globalEventHandler.addListener(ServerListPingEvent.class, event -> event.setStatus(Status.builder()
                .description(Component.text("You shouldn't be able to join through this!", NamedTextColor.RED, TextDecoration.BOLD))
                .build()
        ));
    }

    @SuppressWarnings("deprecation")
    public static void initNpcs(Instance instance, GlobalEventHandler globalEventHandler) {
        for (NpcConfig.ServerNpc npc : npcConfig.serverNpcs()) {
            Entity entity = new Entity(EntityType.VILLAGER);
            VillagerMeta meta = (VillagerMeta) entity.getEntityMeta();
            entity.setTag(BACKEND, npc.serverName());
            meta.setCustomName(mm().deserialize(npc.name()));
            meta.setCustomNameVisible(true);
            entity.setInstance(instance, npc.position());
        }

        globalEventHandler.addListener(PlayerEntityInteractEvent.class, event -> {
            Entity target = event.getTarget();
            Player player = event.getPlayer();

            if (target.hasTag(BACKEND)) {
                player.sendPluginMessage("bungeecord:main", NetworkBuffer.makeArray(buf -> {
                    buf.write(NetworkBuffer.STRING_IO_UTF8, "Connect");
                    buf.write(NetworkBuffer.STRING_IO_UTF8, target.getTag(BACKEND));
                }));
            }
        });
    }

    public static Gson gson() {
        return GSON;
    }
    public static Path configFile() {
        return CONFIG_FILE;
    }
    public static void load() {
        try {
            if (Files.notExists(CONFIG_FILE)) {
                save();
                return;
            }
            try (Reader r = Files.newBufferedReader(CONFIG_FILE)) {
                npcConfig = GSON.fromJson(r, NpcConfig.class);
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load config: {}", e.getMessage());
        }
    }

    public static void save() {
        try {
            Files.createDirectories(CONFIG_FILE.getParent());
            try (Writer w = Files.newBufferedWriter(CONFIG_FILE)) {
                GSON.toJson(npcConfig, w);
            }
        } catch (Exception e) {
            LOGGER.error("Failed to save config: {}", e.getMessage());
        }
    }

    public static MiniMessage mm() {
        return mm;
    }
}
