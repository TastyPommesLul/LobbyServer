package dev.tastypommeslul;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.command.builder.suggestion.SuggestionEntry;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class NpcCommand extends Command {
    public NpcCommand() {
        super("npc");

        setCondition((sender, _) -> {
            if (sender.hasTag(Lobby.OP)) {
                return sender.getTag(Lobby.OP) && sender instanceof Player;
            }
            return false;
        });

        addSubcommand(new CreateSubCommand());
        addSubcommand(new RemoveSubCommand());
        addSubcommand(new AddModSubCommand());
        addSubcommand(new SetSpawnSubCommand());
    }

    public static class CreateSubCommand extends Command {
        public CreateSubCommand() {
            super("create");

            var npcNameArg = ArgumentType.String("name");
            var posArg = ArgumentType.RelativeVec3("pos");
            var yawArg = ArgumentType.Float("yaw")
                    .setDefaultValue(sender -> sender instanceof Player p ? p.getPosition().yaw() : 0f);
            var pitchArg = ArgumentType.Float("pitch")
                    .setDefaultValue(sender -> sender instanceof Player p ? p.getPosition().pitch() : 0f);
            var serverNameArg = ArgumentType.String("server_name");


            addSyntax((sender, context) -> {
                final String name = context.get(npcNameArg);
                Pos pos = context.get(posArg).fromSender(sender)
                        .asPos(context.get(yawArg), context.get(pitchArg));
                final String serverName = context.get(serverNameArg);
                Lobby.load();
                if (Lobby.npcConfig.serverNpcs().stream().noneMatch(e -> e.name().equalsIgnoreCase(name))) {
                    Lobby.npcConfig.serverNpcs().add(new NpcConfig.ServerNpc(name, new Pos(Math.floor(pos.x()) + 0.5, pos.y(),
                            Math.floor(pos.z()) + 0.5, pos.yaw(), pos.pitch()), serverName, List.of()));
                } else {
                    sender.sendMessage(Lobby.mm().deserialize("<red><bold>A Server with the Name <name> has already been added!",
                            Placeholder.unparsed("name", name)));
                }
                Lobby.save();
            }, npcNameArg, serverNameArg, posArg, yawArg, pitchArg);
        }
    }

    public static class RemoveSubCommand extends Command {
        public RemoveSubCommand() {
            super("remove");

            var nameArg = ArgumentType.String("server_name");

            nameArg.setSuggestionCallback((_, _, suggestion) ->
                    Lobby.npcConfig.serverNpcs().forEach(e -> suggestion.addEntry(new SuggestionEntry(e.serverName()))));

            addSyntax((sender, context) -> {
                final String name = context.get(nameArg);

                final Optional<NpcConfig.ServerNpc> first = Lobby.npcConfig.serverNpcs().stream().filter(e -> e.serverName().equalsIgnoreCase(name)).findFirst();
                first.ifPresentOrElse(e -> {
                    Lobby.load();
                    Lobby.npcConfig.serverNpcs().remove(e);
                    Lobby.save();
                }, () -> sender.sendMessage(Lobby.mm().deserialize("<red><bold>There is no Server with the Name <name>!", Placeholder.unparsed("name", name))));
            }, nameArg);
        }
    }

    public static class AddModSubCommand extends Command {
        public AddModSubCommand() {
            super("add-mod");

            var serverNameArg = ArgumentType.String("server_name");

            var idArg = ArgumentType.String("id");
            var nameArg = ArgumentType.String("name");
            var urlArg = ArgumentType.String("url")
                    .setDefaultValue(() -> "");

            addSyntax((sender, context) -> {
                final String serverName = context.get(serverNameArg);
                final String id = context.get(idArg);
                final String name = context.get(nameArg);
                final String url = context.get(urlArg);

                Optional<NpcConfig.ServerNpc> first = Lobby.npcConfig.serverNpcs().stream().filter(e -> e.serverName().equalsIgnoreCase(serverName)).findFirst();
                if (first.isPresent()) {
                    int idx = Lobby.npcConfig.serverNpcs().indexOf(first.get());
                    NpcConfig.ServerNpc npc = Lobby.npcConfig.serverNpcs().get(idx);
                    List<NpcConfig.Mod> mods = new ArrayList<>(npc.mods());
                    mods.removeIf(m -> m.id().equalsIgnoreCase(id));
                    mods.add(new NpcConfig.Mod(id, name, url.isBlank() ? null : url));
                    Lobby.load();
                    Lobby.npcConfig.serverNpcs().set(idx, new NpcConfig.ServerNpc(npc.name(), npc.position(), npc.serverName(), mods));
                    Lobby.save();
                } else {
                    sender.sendMessage(Lobby.mm().deserialize("Couldn't modify mod list of server <server>, because it doesnt exist", Placeholder.unparsed("server", serverName)));
                }
            }, serverNameArg, idArg, nameArg, urlArg);
        }
    }

    public static class SetSpawnSubCommand extends Command {
        public SetSpawnSubCommand() {
            super("setspawn");

            var posArg = ArgumentType.RelativeVec3("pos");
            var yawArg = ArgumentType.Float("yaw")
                    .setDefaultValue(sender -> sender instanceof Player p ? p.getPosition().yaw() : 0f);
            var pitchArg = ArgumentType.Float("pitch")
                    .setDefaultValue(sender -> sender instanceof Player p ? p.getPosition().pitch() : 0f);

            addSyntax((sender, context) -> {
                Pos raw = context.get(posArg).fromSender(sender)
                        .asPos(context.get(yawArg), context.get(pitchArg));
                Pos pos = new Pos(Math.floor(raw.x()) + 0.5, raw.y(),
                        Math.floor(raw.z()) + 0.5, raw.yaw(), raw.pitch());

                Lobby.setSpawn(pos);
                sender.sendMessage(Lobby.mm().deserialize("<green>Spawn set to <pos>.",
                        Placeholder.unparsed("pos", pos.blockX() + ", " + pos.blockY() + ", " + pos.blockZ())));
            }, posArg, yawArg, pitchArg);
        }
    }
}
