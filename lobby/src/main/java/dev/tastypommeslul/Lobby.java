package dev.tastypommeslul;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.minestom.server.Auth;
import net.minestom.server.MinecraftServer;
import net.minestom.server.command.builder.Command;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.PlayerHand;
import net.minestom.server.entity.metadata.villager.VillagerMeta;
import net.minestom.server.event.GlobalEventHandler;
import net.minestom.server.event.player.AsyncPlayerConfigurationEvent;
import net.minestom.server.event.player.PlayerEntityInteractEvent;
import net.minestom.server.event.player.PlayerPluginMessageEvent;
import net.minestom.server.event.player.PlayerSpawnEvent;
import net.minestom.server.event.server.ServerListPingEvent;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.anvil.AnvilLoader;
import net.minestom.server.instance.block.Block;
import net.minestom.server.network.NetworkBuffer;
import net.minestom.server.ping.Status;
import net.minestom.server.tag.Tag;
import net.minestom.server.timer.TaskSchedule;
import net.minestom.server.world.DimensionType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

public class Lobby {
    static {
        System.setProperty("minestom.shutdown-on-signal", "false");
    }

    public static final Logger LOGGER = LoggerFactory.getLogger("Lobby");

    private static final Path CONFIG_FILE = Paths.get("config", "servers.json");
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
            .create();

    private static final MiniMessage mm = MiniMessage.miniMessage();

    public static Tag<Boolean> OP = Tag.Boolean("op");
    public static Tag<String> BACKEND = Tag.String("backend");
    public static final Tag<Set<String>> MODS = Tag.Transient("mods");               // ids the mod reported
    public static final Tag<Long> JOINED_AT = Tag.Transient("joined_at");

    private static final long TIMEOUT_MS = 5_000;

    public static NpcConfig npcConfig = new NpcConfig(List.of(), null, List.of());

    public static Pos spawnPos;

    public static final String CHANNEL = "modcheck:mods";
    public static final String DOWNLOAD_URL = "https://github.com/TastyPommesLul/LobbyServer";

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

        Instance instance;
        File world = new File("world");
        spawnPos = npcConfig.spawnPos();
        if (world.exists() && world.isDirectory()) {
            instance = MinecraftServer.getInstanceManager().createInstanceContainer(new AnvilLoader(world.toPath(), DimensionType.OVERWORLD.key()));
            if (spawnPos == null) {
                spawnPos = findSurfaceSpawn(instance);
                LOGGER.warn("No spawn_pos configured, using computed spawn {}. Run /npc setspawn to pin one.", spawnPos);
            }
            LOGGER.info("Found world folder, using world");
        } else {
            instance = MinecraftServer.getInstanceManager().createInstanceContainer();
            instance.setGenerator(unit -> {
                unit.modifier().fillHeight(0, 1, Block.BEDROCK);
                unit.modifier().fillHeight(1, 3, Block.DIRT);
                unit.modifier().fillHeight(3, 4, Block.GRASS_BLOCK);
            });
            spawnPos = new Pos(0.5, 4, 0.5);
            LOGGER.warn("Found no world to use, using default flat world.");
        }
        GlobalEventHandler globalEventHandler = MinecraftServer.getGlobalEventHandler();

        Command stop = new Command("stop");
        stop.setCondition((sender, _) -> sender == MinecraftServer.getCommandManager().getConsoleSender());
        stop.setDefaultExecutor((_, _) -> new Thread(() -> System.exit(0)).start());
        MinecraftServer.getCommandManager().register(stop);
        MinecraftServer.getCommandManager().register(new LobbyCommands());

        MinecraftServer.getCommandManager().register(new NpcCommand());
        init(globalEventHandler, instance);

        LOGGER.info("Starting server on port {}", properties.getProperty("port"));
        server.start("0.0.0.0", Integer.parseInt(properties.getProperty("port")));
        ConsoleReader.start();
        LOGGER.info("took {}ms to start", Duration.between(start, Instant.now()).toMillis());
        initNpcs(instance, globalEventHandler);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            Component reason = MiniMessage.miniMessage().deserialize("<red>Lobby Server is restarting! <newline><green>Try rejoining in about 5 seconds!");
            String reasonJson = GsonComponentSerializer.gson().serialize(reason);
            for (Player player : new ArrayList<>(MinecraftServer.getConnectionManager().getOnlinePlayers())) {
                player.sendPluginMessage("bungeecord:main", NetworkBuffer.makeArray(buf -> {
                    buf.write(NetworkBuffer.STRING_IO_UTF8, "KickPlayerRaw");
                    buf.write(NetworkBuffer.STRING_IO_UTF8, player.getUsername());
                    buf.write(NetworkBuffer.STRING_IO_UTF8, reasonJson);
                }));
            }

            try { Thread.sleep(100); } catch (InterruptedException _) {}

            Lobby.save();
            if (!MinecraftServer.isStopping()) MinecraftServer.stopCleanly();
        }, "shutdown-cleanup"));
    }

    private static Pos findSurfaceSpawn(Instance instance) {
        instance.loadChunk(0, 0).join();

        DimensionType dim = MinecraftServer.getDimensionTypeRegistry().get(instance.getDimensionType());
        if (dim == null) {
            LOGGER.warn("Couldn't resolve the dimension type, using Y=64 fallback spawn.");
            return new Pos(0.5, 64, 0.5);
        }
        for (int y = dim.maxY() - 1; y >= dim.minY(); y--) {
            Block block = instance.getBlock(0, y, 0);
            if (block.solid()) {
                return new Pos(0.5, y + 1, 0.5);
            }
        }

        LOGGER.warn("No solid block found at 0,0 - using Y=64 fallback spawn.");
        return new Pos(0.5, 64, 0.5);
    }

    public static void setSpawn(Pos pos) {
        spawnPos = pos;
        npcConfig = new NpcConfig(npcConfig.ops(), pos, npcConfig.serverNpcs());
        save();
    }

    public static void init(GlobalEventHandler globalEventHandler, Instance instance) {
        globalEventHandler.addListener(AsyncPlayerConfigurationEvent.class, event -> {
            event.setSpawningInstance(instance);
            Player player = event.getPlayer();
            player.setRespawnPoint(spawnPos);
            player.setTag(OP, npcConfig.ops().stream().anyMatch(e -> e.equalsIgnoreCase(player.getUsername())));
        });

        globalEventHandler.addListener(PlayerSpawnEvent.class, event -> {
            byte[] data = ByteBuffer.allocate(5)
                    .put((byte) 0)
                    .putInt(424242)
                    .array();

            Player player = event.getPlayer();
            player.setTag(JOINED_AT, System.currentTimeMillis());
            player.sendPluginMessage(CHANNEL, NetworkBuffer.makeArray(NetworkBuffer.VAR_INT, 0));

            MinecraftServer.getSchedulerManager().scheduleTask(() -> {
                if (player.isOnline() && !player.hasTag(MODS)) player.sendMessage(Lobby::installPrompt);
            }, TaskSchedule.millis(TIMEOUT_MS), TaskSchedule.stop());

            event.getPlayer().sendPluginMessage("xaeroworldmap:main", data);
            event.getPlayer().sendPluginMessage("xaerominimap:main", data);
            LOGGER.info("Player {} joined the game!", event.getPlayer().getUsername());
        });

        globalEventHandler.addListener(ServerListPingEvent.class, event -> event.setStatus(Status.builder()
                .description(Component.text("You shouldn't be able to join through this!", NamedTextColor.RED, TextDecoration.BOLD))
                .build()
        ));



        globalEventHandler.addListener(PlayerPluginMessageEvent.class, event -> {
            if (!event.getIdentifier().equals(CHANNEL)) return;
            try {
                Set<String> ids = getModsFromBytes(event.getMessage());
                event.getPlayer().setTag(MODS, ids);
                LOGGER.info("{} reported {} mods", event.getPlayer().getUsername(), ids.size());
            } catch (IllegalArgumentException e) {
                LOGGER.error("{}", e.getMessage());
            }
        });
    }

    public static Set<String> getModsFromBytes(byte[] bytes) throws IllegalArgumentException {
        NetworkBuffer buf = NetworkBuffer.wrap(bytes, 0, bytes.length);
        int count = buf.read(NetworkBuffer.VAR_INT);
        if (count < 0 || count > 2048) throw new IllegalArgumentException("Player has <0 or >2048 mods installed!");
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < count; i++) ids.add(buf.read(NetworkBuffer.STRING));
        return ids;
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
            if (event.getHand() != PlayerHand.MAIN) return;
            Entity target = event.getTarget();
            Player player = event.getPlayer();
            if (!target.hasTag(BACKEND)) return;

            String backend = target.getTag(BACKEND);
            List<NpcConfig.Mod> required = npcConfig.serverNpcs().stream()
                    .filter(npc -> npc.serverName().equals(backend))
                    .findFirst()
                    .map(NpcConfig.ServerNpc::mods)
                    .orElse(List.of());

            Set<String> installed = player.getTag(MODS);

            if (!required.isEmpty()) {
                if (installed == null) {
                    Long joined = player.getTag(JOINED_AT);
                    boolean waiting = joined != null && System.currentTimeMillis() - joined < TIMEOUT_MS;
                    player.sendMessage(waiting
                            ? mm.deserialize("<yellow>Still checking your mods, try again in a moment.")
                            : installPrompt());
                    return;
                }

                List<NpcConfig.Mod> missing = required.stream()
                        .filter(mod -> !installed.contains(mod.id()))
                        .toList();
                if (!missing.isEmpty()) {
                    Component message = mm.deserialize("<gold><bold>You're missing required mods to join <server>:",
                            Placeholder.unparsed("server", backend));
                    for (NpcConfig.Mod mod : missing) {
                        Component line = Component.text(mod.name(), NamedTextColor.YELLOW);
                        if (mod.urlOrEmpty().isPresent()) {
                            line = line.clickEvent(ClickEvent.openUrl(mod.url())).hoverEvent(Component.text(mod.url(), NamedTextColor.YELLOW));
                        }
                        message = message.appendNewline().append(Component.text("- ", NamedTextColor.GRAY)).append(line);
                    }
                    player.sendMessage(message);
                    return;
                }
            }

            player.sendPluginMessage("bungeecord:main", NetworkBuffer.makeArray(buf -> {
                buf.write(NetworkBuffer.STRING_IO_UTF8, "Connect");
                buf.write(NetworkBuffer.STRING_IO_UTF8, backend);
            }));
        });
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

    public static Component installPrompt() {
        return mm().deserialize("<yellow>Install the companion mod, so we can automatically check your mods against the servers. ")
                .append(mm().deserialize("<green>[DOWNLOAD]")
                        .clickEvent(ClickEvent.openUrl(DOWNLOAD_URL)));
    }
}
