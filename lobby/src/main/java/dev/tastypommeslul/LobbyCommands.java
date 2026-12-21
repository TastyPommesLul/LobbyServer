package dev.tastypommeslul;

import net.minestom.server.MinecraftServer;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.command.builder.suggestion.SuggestionEntry;
import net.minestom.server.entity.Player;

public class LobbyCommands extends Command {
    public LobbyCommands() {
        super("lobby");

        addSubcommand(new OpCommand());
    }

    public static class OpCommand extends Command {
        public OpCommand() {
            super("op");

            setCondition((sender, _) -> (sender.hasTag(Lobby.OP) && sender.getTag(Lobby.OP)) || sender == MinecraftServer.getCommandManager().getConsoleSender());

            var playerArg = ArgumentType.String("player")
                    .setSuggestionCallback((_, _, suggestion) ->
                            MinecraftServer.getConnectionManager().getOnlinePlayers().forEach(e ->
                                    suggestion.addEntry(new SuggestionEntry(e.getUsername()))));

            addSyntax((_, context) -> {
                Player player = MinecraftServer.getConnectionManager().getOnlinePlayerByUsername(context.get(playerArg));

                if (player != null) {
                    Lobby.npcConfig.ops().add(player.getUsername());
                    player.setTag(Lobby.OP, true);
                }
            }, playerArg);

        }
    }
}
