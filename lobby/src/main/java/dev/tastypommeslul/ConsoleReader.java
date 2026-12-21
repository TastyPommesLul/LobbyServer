package dev.tastypommeslul;

import net.minestom.server.MinecraftServer;
import net.minestom.server.command.CommandManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class ConsoleReader {
    private ConsoleReader() {}

    public static void start() {
        Lobby.LOGGER.info("Console reader started");
        Thread thread = new Thread(ConsoleReader::run, "console-reader");
        thread.setDaemon(true);
        thread.start();
    }

    private static void run() {
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        try {
            String line;
            while (MinecraftServer.isStarted() && (line = reader.readLine()) != null) {
                final String command = line.strip().startsWith("/") ? line.strip().substring(1) : line.strip();
                if (command.isEmpty()) continue;
                MinecraftServer.getSchedulerManager().scheduleNextTick(() -> {
                    if (!MinecraftServer.isStarted()) return;
                    CommandManager commands = MinecraftServer.getCommandManager();
                    var result = commands.execute(commands.getConsoleSender(), command);
                    switch (result.getType()) {
                        case UNKNOWN -> Lobby.LOGGER.warn("Unknown command: {}", command);
                        case INVALID_SYNTAX -> Lobby.LOGGER.warn("Invalid syntax: {}", command);
                        case CANCELLED -> Lobby.LOGGER.warn("Command not allowed for the console (condition/exception): {}", command);
                        case SUCCESS -> {}
                    }
                });
            }
        } catch (IOException e) {
            Lobby.LOGGER.error("Exception handling console input", e);
        }
    }
}
