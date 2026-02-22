/*
 * Copyright (c) 2025.
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */

package net.somewhatcity.boiler.core.commands;

import com.google.gson.JsonObject;
import de.pianoman911.mapengine.api.util.MapTraceResult;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.somewhatcity.boiler.api.CreateArgument;
import net.somewhatcity.boiler.api.CreateCommandArguments;
import net.somewhatcity.boiler.api.IBoilerSource;
import net.somewhatcity.boiler.api.display.IBoilerDisplay;
import net.somewhatcity.boiler.core.BoilerPlugin;
import net.somewhatcity.boiler.core.Util;
import org.bukkit.Location;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static net.somewhatcity.boiler.core.BoilerPlugin.MAP_ENGINE;

public class BoilerBukkitCommand implements CommandExecutor, TabCompleter {

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "help" -> handleHelp(sender);
            case "info" -> handleInfo(sender);
            case "updateinterval" -> handleUpdateInterval(sender, args);
            case "client" -> handleClient(sender, args);
            case "display" -> handleDisplay(sender, args);
            default -> sendUsage(sender);
        }
        return true;
    }

    // ──────────────────────── help ────────────────────────
    private void handleHelp(CommandSender sender) {
        Util.sendMsg(sender, "Visit the docs %s", "<u><click:open_url:'https://somewhatcity.gitbook.io/boiler-plugin/'>here</click></u>");
    }

    // ──────────────────────── info ────────────────────────
    private void handleInfo(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            Util.sendErrMsg(sender, "This command can only be used by players");
            return;
        }
        List<IBoilerDisplay> displays = new ArrayList<>();
        BoilerPlugin.getPlugin().displayManager().displays().forEach(display -> {
            if (display.viewers().contains(player)) {
                displays.add(display);
            }
        });
        String displayList = Arrays.toString(displays.stream().map(IBoilerDisplay::id).toArray());
        Util.sendMsg(player, "You are receiver of %s displays:\n%s".formatted(displays.size(), displayList));
    }

    // ──────────────────── updateInterval ──────────────────
    private void handleUpdateInterval(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            Util.sendErrMsg(sender, "This command can only be used by players");
            return;
        }
        if (args.length < 2) {
            Util.sendErrMsg(sender, "Usage: /boiler updateInterval <ms>");
            return;
        }
        try {
            int interval = Integer.parseInt(args[1]);
            BoilerPlugin.getPlugin().intervalManager().setInterval(player, interval);
            Util.sendMsg(player, "Set update interval to %sms", interval);
        } catch (NumberFormatException e) {
            Util.sendErrMsg(sender, "Invalid number: %s", args[1]);
        }
    }

    // ──────────────────────── client ──────────────────────
    private void handleClient(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            Util.sendErrMsg(sender, "This command can only be used by players");
            return;
        }
        if (args.length < 2 || !args[1].equalsIgnoreCase("credentials")) {
            Util.sendErrMsg(sender, "Usage: /boiler client credentials");
            return;
        }
        String username = "bsc_" + player.getName().replace("_", "").toLowerCase(Locale.ROOT);
        String password = UUID.randomUUID().toString().replace("-", "").substring(0, 10);

        BoilerPlugin.getPlugin().mediaMtxAuthServer().registerUser(username, password);

        Util.sendMsg(player, "Your credentials for streaming to the server:");
        Util.sendMsg(player, "Username: %s", username);
        Util.sendMsg(player, "Password: %s", password);
    }

    // ──────────────────────── display ─────────────────────
    private void handleDisplay(CommandSender sender, String[] args) {
        if (args.length < 2) {
            Util.sendErrMsg(sender, "Usage: /boiler display <create|remove|list|identify|source|settings|action|speaker|info>");
            return;
        }

        String sub = args[1].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "create" -> handleDisplayCreate(sender, args);
            case "remove" -> handleDisplayRemove(sender, args);
            case "list" -> handleDisplayList(sender);
            case "identify" -> handleDisplayIdentify(sender);
            case "source" -> handleDisplaySource(sender, args);
            case "settings" -> handleDisplaySettings(sender, args);
            case "action" -> handleDisplayAction(sender, args);
            case "speaker" -> handleDisplaySpeaker(sender, args);
            case "info" -> handleDisplayInfo(sender, args);
            default -> Util.sendErrMsg(sender, "Unknown display subcommand: %s", sub);
        }
    }

    // ───────────────── display create ─────────────────────
    private void handleDisplayCreate(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            Util.sendErrMsg(sender, "This command can only be used by players");
            return;
        }
        if (!player.hasPermission("boiler.command.create")) {
            Util.sendErrMsg(sender, "No permission");
            return;
        }
        // /boiler display create <x1> <y1> <z1> <x2> <y2> <z2>
        if (args.length < 8) {
            Util.sendErrMsg(sender, "Usage: /boiler display create <x1> <y1> <z1> <x2> <y2> <z2>");
            return;
        }
        try {
            int x1 = parseCoord(args[2], player.getLocation().getBlockX());
            int y1 = parseCoord(args[3], player.getLocation().getBlockY());
            int z1 = parseCoord(args[4], player.getLocation().getBlockZ());
            int x2 = parseCoord(args[5], player.getLocation().getBlockX());
            int y2 = parseCoord(args[6], player.getLocation().getBlockY());
            int z2 = parseCoord(args[7], player.getLocation().getBlockZ());

            BlockFace face = player.getTargetBlockFace(10);
            Location a = new Location(player.getWorld(), x1, y1, z1).getBlock().getRelative(face).getLocation();
            Location b = new Location(player.getWorld(), x2, y2, z2).getBlock().getRelative(face).getLocation();

            IBoilerDisplay display = BoilerPlugin.getPlugin().displayManager().createDisplay(a, b, face);
            if (display == null) {
                Util.sendErrMsg(player, "Could not create display");
            } else {
                Util.sendMsg(player, "Created new display with id %s", display.id());
            }
        } catch (NumberFormatException e) {
            Util.sendErrMsg(sender, "Invalid coordinate format");
        }
    }

    // ───────────────── display remove ─────────────────────
    private void handleDisplayRemove(CommandSender sender, String[] args) {
        if (args.length < 3) {
            Util.sendErrMsg(sender, "Usage: /boiler display remove <id>");
            return;
        }
        IBoilerDisplay display = resolveDisplay(sender, args[2]);
        if (display == null) return;

        BoilerPlugin.getPlugin().displayManager().removeDisplay(display);
        Util.sendMsg(sender, "Removed display with id %s", display.id());
    }

    // ───────────────── display list ───────────────────────
    private void handleDisplayList(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            Util.sendErrMsg(sender, "This command can only be used by players");
            return;
        }
        StringBuilder sb = new StringBuilder();
        BoilerPlugin.getPlugin().displayManager().displays().forEach(display -> {
            String tpCommand = "/tp @s %s %s %s".formatted(display.cornerA().x(), display.cornerA().y(), display.cornerA().z());
            String tooltip = "<blue><b>source:</b> <white>%s".formatted(display.sourceName());
            sb.append("<click:run_command:'%s'><hover:show_text:'%s'><b>[%s]</b></hover></click> ".formatted(tpCommand, tooltip, display.id()));
        });

        if (sb.isEmpty()) {
            Util.sendMsg(player, "There are no boiler displays");
        } else {
            Util.sendMsg(player, "All boiler displays:");
            player.sendMessage(MiniMessage.miniMessage().deserialize(sb.toString()));
        }
    }

    // ─────────────── display identify ─────────────────────
    private void handleDisplayIdentify(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            Util.sendErrMsg(sender, "This command can only be used by players");
            return;
        }
        MapTraceResult result = MAP_ENGINE.traceDisplayInView(player, 10);
        if (result == null) {
            Util.sendErrMsg(player, "No display in view");
            return;
        }
        IBoilerDisplay display = BoilerPlugin.getPlugin().displayManager().display(result.display());
        if (display == null) {
            Util.sendErrMsg(player, "No boiler display (could be from another plugin)");
            return;
        }
        Util.sendMsg(player, "Found display with id %s", display.id());
    }

    // ─────────────── display source ───────────────────────
    private void handleDisplaySource(CommandSender sender, String[] args) {
        if (!sender.hasPermission("boiler.command.source")) {
            Util.sendErrMsg(sender, "No permission");
            return;
        }
        // /boiler display source <id> <sourceName> [args...]
        if (args.length < 4) {
            Util.sendErrMsg(sender, "Usage: /boiler display source <id> <sourceName> [args...]");
            return;
        }
        IBoilerDisplay display = resolveDisplay(sender, args[2]);
        if (display == null) return;

        String sourceName = args[3];
        Class<? extends IBoilerSource> sourceClass = BoilerPlugin.getPlugin().sourceManager().source(sourceName);
        if (sourceClass == null) {
            Util.sendErrMsg(sender, "Unknown source: %s", sourceName);
            return;
        }

        JsonObject data = new JsonObject();
        // Parse source-specific arguments from annotation
        if (sourceClass.getAnnotation(CreateCommandArguments.class) != null) {
            CreateArgument[] createArgs = sourceClass.getAnnotation(CreateCommandArguments.class).arguments();

            // Validate: check all required arguments are provided
            int requiredArgs = createArgs.length;
            int providedArgs = args.length - 4;
            if (providedArgs < requiredArgs) {
                StringBuilder usage = new StringBuilder("Usage: /boiler display source <id> " + sourceName);
                for (CreateArgument ca : createArgs) {
                    usage.append(" <").append(ca.name()).append(">");
                }
                Util.sendErrMsg(sender, usage.toString());
                return;
            }

            int argIndex = 4;
            for (CreateArgument ca : createArgs) {
                if (argIndex >= args.length) break;
                // For GREEDY_STRING, join remaining args
                if (ca.type() == net.somewhatcity.boiler.api.util.CommandArgumentType.GREEDY_STRING) {
                    String greedy = String.join(" ", Arrays.copyOfRange(args, argIndex, args.length));
                    data.addProperty(ca.name(), greedy);
                    break;
                }
                String raw = args[argIndex];
                switch (ca.type()) {
                    case BOOLEAN -> data.addProperty(ca.name(), Boolean.parseBoolean(raw));
                    case INTEGER -> {
                        try {
                            data.addProperty(ca.name(), Integer.parseInt(raw));
                        } catch (NumberFormatException e) {
                            Util.sendErrMsg(sender, "Invalid integer for '%s': %s", ca.name(), raw);
                            return;
                        }
                    }
                    case DOUBLE -> {
                        try {
                            data.addProperty(ca.name(), Double.parseDouble(raw));
                        } catch (NumberFormatException e) {
                            Util.sendErrMsg(sender, "Invalid number for '%s': %s", ca.name(), raw);
                            return;
                        }
                    }
                    default -> data.addProperty(ca.name(), raw);
                }
                argIndex++;
            }
        }

        display.source(sourceName, data);
        Util.sendMsg(sender, "Setting source for display %s to %s", display.id(), sourceName);
    }

    // ────────────── display settings ──────────────────────
    private void handleDisplaySettings(CommandSender sender, String[] args) {
        if (!sender.hasPermission("boiler.command.settings")) {
            Util.sendErrMsg(sender, "No permission");
            return;
        }
        // /boiler display settings <id> <setting> <value> [value2]
        if (args.length < 5) {
            Util.sendErrMsg(sender, "Usage: /boiler display settings <id> <setting> <value>");
            return;
        }
        IBoilerDisplay display = resolveDisplay(sender, args[2]);
        if (display == null) return;

        String setting = args[3].toLowerCase(Locale.ROOT);
        switch (setting) {
            case "dither", "buffer", "bundle" -> {
                boolean value = Boolean.parseBoolean(args[4]);
                display.settings().addProperty(setting, value);
                display.save();
                Util.sendMsg(sender, "Set %s to %s for display %s", setting, value, display.id());
            }
            case "renderperiod" -> {
                try {
                    int value = Integer.parseInt(args[4]);
                    display.settings().addProperty("renderPeriod", value);
                    display.save();
                    Util.sendMsg(sender, "Set %s to %s for display %s", "renderPeriod", value, display.id());
                } catch (NumberFormatException e) {
                    Util.sendErrMsg(sender, "Invalid number: %s", args[4]);
                }
            }
            case "viewdistance" -> {
                try {
                    int value = Integer.parseInt(args[4]);
                    display.settings().addProperty("viewDistance", value);
                    display.save();
                    Util.sendMsg(sender, "Set %s to %s for display %s", "viewDistance", value, display.id());
                } catch (NumberFormatException e) {
                    Util.sendErrMsg(sender, "Invalid number: %s", args[4]);
                }
            }
            case "sounddistance" -> {
                try {
                    int value = Integer.parseInt(args[4]);
                    display.settings().addProperty("soundDistance", value);
                    display.save();
                    Util.sendMsg(sender, "Set %s to %s for display %s", "soundDistance", value, display.id());
                } catch (NumberFormatException e) {
                    Util.sendErrMsg(sender, "Invalid number: %s", args[4]);
                }
            }
            case "glowing" -> {
                boolean value = Boolean.parseBoolean(args[4]);
                display.settings().addProperty("glowing", value);
                display.save();
                display.respawn();
                Util.sendMsg(sender, "Set %s to %s for display %s", "glowing", value, display.id());
            }
            case "itemrotation" -> {
                try {
                    int value = Integer.parseInt(args[4]);
                    display.settings().addProperty("itemRotation", value);
                    display.save();
                    display.respawn();
                    Util.sendMsg(sender, "Set %s to %s for display %s", "itemRotation", value, display.id());
                } catch (NumberFormatException e) {
                    Util.sendErrMsg(sender, "Invalid number: %s", args[4]);
                }
            }
            case "visualdirection" -> {
                String value = args[4].toUpperCase(Locale.ROOT);
                Set<String> valid = Set.of("UP", "DOWN", "NORTH", "EAST", "SOUTH", "WEST");
                if (!valid.contains(value)) {
                    Util.sendErrMsg(sender, "Invalid direction: %s (expected UP, DOWN, NORTH, EAST, SOUTH, WEST)", value);
                    return;
                }
                display.settings().addProperty("visualDirection", value);
                display.save();
                display.respawn();
                Util.sendMsg(sender, "Set %s to %s for display %s", "visualDirection", value, display.id());
            }
            case "rotation" -> {
                if (args.length < 6) {
                    Util.sendErrMsg(sender, "Usage: /boiler display settings <id> rotation <yaw> <pitch>");
                    return;
                }
                try {
                    float yaw = Float.parseFloat(args[4]);
                    float pitch = Float.parseFloat(args[5]);
                    JsonObject rotation = new JsonObject();
                    rotation.addProperty("yaw", yaw);
                    rotation.addProperty("pitch", pitch);
                    display.settings().add("rotation", rotation);
                    display.save();
                    display.respawn();
                    Util.sendMsg(sender, "Set %s to %s,%s for display %s", "rotation", yaw, pitch, display.id());
                } catch (NumberFormatException e) {
                    Util.sendErrMsg(sender, "Invalid number format for rotation");
                }
            }
            default -> Util.sendErrMsg(sender, "Unknown setting: %s", setting);
        }
    }

    // ────────────── display action ────────────────────────
    private void handleDisplayAction(CommandSender sender, String[] args) {
        if (!sender.hasPermission("boiler.command.action")) {
            Util.sendErrMsg(sender, "No permission");
            return;
        }
        // /boiler display action <id> <click|input|key> <args...>
        if (args.length < 4) {
            Util.sendErrMsg(sender, "Usage: /boiler display action <id> <click|input|key> <args...>");
            return;
        }
        IBoilerDisplay display = resolveDisplay(sender, args[2]);
        if (display == null) return;

        String action = args[3].toLowerCase(Locale.ROOT);
        switch (action) {
            case "click" -> {
                if (args.length < 6) {
                    Util.sendErrMsg(sender, "Usage: /boiler display action <id> click <x> <y> [rightClick]");
                    return;
                }
                try {
                    int x = Integer.parseInt(args[4]);
                    int y = Integer.parseInt(args[5]);
                    boolean rightClick = args.length >= 7 && Boolean.parseBoolean(args[6]);
                    display.onClick(sender, x, y, rightClick);
                    Util.sendMsg(sender, "Executing click on display %s", display.id());
                } catch (NumberFormatException e) {
                    Util.sendErrMsg(sender, "Invalid number");
                }
            }
            case "input" -> {
                if (args.length < 5) {
                    Util.sendErrMsg(sender, "Usage: /boiler display action <id> input <string>");
                    return;
                }
                String input = String.join(" ", Arrays.copyOfRange(args, 4, args.length));
                display.onInput(sender, input);
                Util.sendMsg(sender, "Executing input on display %s", display.id());
            }
            case "key" -> {
                if (args.length < 5) {
                    Util.sendErrMsg(sender, "Usage: /boiler display action <id> key <key>");
                    return;
                }
                String key = String.join(" ", Arrays.copyOfRange(args, 4, args.length));
                display.onKey(sender, key);
                Util.sendMsg(sender, "Executing key on display %s", display.id());
            }
            default -> Util.sendErrMsg(sender, "Unknown action: %s (expected click, input, key)", action);
        }
    }

    // ────────────── display speaker ───────────────────────
    private void handleDisplaySpeaker(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            Util.sendErrMsg(sender, "This command can only be used by players");
            return;
        }
        // /boiler display speaker <id> <add|clear> [x y z]
        if (args.length < 4) {
            Util.sendErrMsg(sender, "Usage: /boiler display speaker <id> <add|clear>");
            return;
        }
        IBoilerDisplay display = resolveDisplay(sender, args[2]);
        if (display == null) return;

        String sub = args[3].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "add" -> {
                if (args.length < 7) {
                    Util.sendErrMsg(sender, "Usage: /boiler display speaker <id> add <x> <y> <z>");
                    return;
                }
                try {
                    int x = parseCoord(args[4], player.getLocation().getBlockX());
                    int y = parseCoord(args[5], player.getLocation().getBlockY());
                    int z = parseCoord(args[6], player.getLocation().getBlockZ());
                    Location loc = new Location(player.getWorld(), x, y, z);
                    display.addSpeaker(loc);
                    display.save();
                    Util.sendMsg(sender, "Added speaker to display %s", display.id());
                } catch (NumberFormatException e) {
                    Util.sendErrMsg(sender, "Invalid coordinate format");
                }
            }
            case "clear" -> {
                display.clearSpeakers();
                display.save();
                Util.sendMsg(sender, "Cleared speakers for display %s", display.id());
            }
            default -> Util.sendErrMsg(sender, "Unknown speaker subcommand: %s", sub);
        }
    }

    // ─────────────── display info ─────────────────────────
    private void handleDisplayInfo(CommandSender sender, String[] args) {
        if (args.length < 3) {
            Util.sendErrMsg(sender, "Usage: /boiler display info <id>");
            return;
        }
        IBoilerDisplay display = resolveDisplay(sender, args[2]);
        if (display == null) return;

        String viewers = Arrays.toString(display.viewers().stream().map(Player::getName).toArray());
        Util.sendMsg(sender, "Viewers: %s".formatted(viewers));
    }

    // ═══════════════════ TAB COMPLETION ═══════════════════

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1) {
            return filter(args[0], "help", "info", "updateInterval", "client", "display");
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "updateinterval" -> {
                if (args.length == 2) return List.of("<ms>");
            }
            case "client" -> {
                if (args.length == 2) return filter(args[1], "credentials");
            }
            case "display" -> {
                return completeDisplay(sender, args);
            }
        }
        return List.of();
    }

    private List<String> completeDisplay(CommandSender sender, String[] args) {
        // args[0]=display args[1]=subcommand ...
        if (args.length == 2) {
            return filter(args[1], "create", "remove", "list", "identify", "source", "settings", "action", "speaker", "info");
        }

        String sub = args[1].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "create" -> {
                // coords
                if (args.length >= 3 && args.length <= 8) return List.of("<" + coordLabel(args.length - 3) + ">");
            }
            case "remove", "info" -> {
                if (args.length == 3) return displayIds(args[2]);
            }
            case "source" -> {
                if (args.length == 3) return displayIds(args[2]);
                if (args.length == 4) {
                    return filter(args[3], BoilerPlugin.getPlugin().sourceManager().commandVisibleSourceNames().toArray(String[]::new));
                }
                // Show source-specific argument hints
                if (args.length >= 5) {
                    String srcName = args[3];
                    Class<? extends IBoilerSource> srcClass = BoilerPlugin.getPlugin().sourceManager().source(srcName);
                    if (srcClass != null && srcClass.getAnnotation(CreateCommandArguments.class) != null) {
                        CreateArgument[] cArgs = srcClass.getAnnotation(CreateCommandArguments.class).arguments();
                        int argIdx = args.length - 5; // which source arg we're on
                        if (argIdx < cArgs.length) {
                            CreateArgument ca = cArgs[argIdx];
                            if (ca.type() == net.somewhatcity.boiler.api.util.CommandArgumentType.BOOLEAN) {
                                return filter(args[args.length - 1], "true", "false");
                            }
                            return List.of("<" + ca.name() + ">");
                        }
                    }
                }
            }
            case "settings" -> {
                if (args.length == 3) return displayIds(args[2]);
                if (args.length == 4) {
                    return filter(args[3], "dither", "buffer", "renderPeriod", "bundle", "viewDistance", "soundDistance", "glowing", "itemRotation", "visualDirection", "rotation");
                }
                if (args.length == 5) {
                    String setting = args[3].toLowerCase(Locale.ROOT);
                    return switch (setting) {
                        case "dither", "buffer", "bundle", "glowing" -> filter(args[4], "true", "false");
                        case "visualdirection" -> filter(args[4], "UP", "DOWN", "NORTH", "EAST", "SOUTH", "WEST");
                        case "renderperiod", "viewdistance", "sounddistance", "itemrotation" -> List.of("<value>");
                        case "rotation" -> List.of("<yaw>");
                        default -> List.of();
                    };
                }
                if (args.length == 6 && args[3].equalsIgnoreCase("rotation")) {
                    return List.of("<pitch>");
                }
            }
            case "action" -> {
                if (args.length == 3) return displayIds(args[2]);
                if (args.length == 4) return filter(args[3], "click", "input", "key");
                String action = args[3].toLowerCase(Locale.ROOT);
                if (action.equals("click")) {
                    return switch (args.length) {
                        case 5 -> List.of("<x>");
                        case 6 -> List.of("<y>");
                        case 7 -> filter(args[6], "true", "false");
                        default -> List.of();
                    };
                }
            }
            case "speaker" -> {
                if (args.length == 3) return displayIds(args[2]);
                if (args.length == 4) return filter(args[3], "add", "clear");
                if (args[3].equalsIgnoreCase("add")) {
                    return switch (args.length) {
                        case 5 -> List.of("<x>");
                        case 6 -> List.of("<y>");
                        case 7 -> List.of("<z>");
                        default -> List.of();
                    };
                }
            }
        }
        return List.of();
    }

    // ═════════════════ HELPER METHODS ═════════════════════

    private IBoilerDisplay resolveDisplay(CommandSender sender, String idStr) {
        try {
            int id = Integer.parseInt(idStr);
            IBoilerDisplay display = BoilerPlugin.getPlugin().displayManager().display(id);
            if (display == null) {
                Util.sendErrMsg(sender, "Unknown display: %s", idStr);
            }
            return display;
        } catch (NumberFormatException e) {
            Util.sendErrMsg(sender, "Invalid display id: %s", idStr);
            return null;
        }
    }

    private List<String> displayIds(String prefix) {
        return BoilerPlugin.getPlugin().displayManager().displays().stream()
                .map(IBoilerDisplay::id)
                .map(String::valueOf)
                .filter(s -> s.startsWith(prefix))
                .collect(Collectors.toList());
    }

    private List<String> filter(String input, String... options) {
        String lower = input.toLowerCase(Locale.ROOT);
        return Stream.of(options)
                .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(lower))
                .collect(Collectors.toList());
    }

    private String coordLabel(int index) {
        return switch (index) {
            case 0 -> "x1";
            case 1 -> "y1";
            case 2 -> "z1";
            case 3 -> "x2";
            case 4 -> "y2";
            case 5 -> "z2";
            default -> "?";
        };
    }

    /**
     * Parse a coordinate that supports relative (~) notation.
     */
    private int parseCoord(String input, int playerCoord) {
        if (input.startsWith("~")) {
            if (input.length() == 1) return playerCoord;
            return playerCoord + Integer.parseInt(input.substring(1));
        }
        return Integer.parseInt(input);
    }

    private void sendUsage(CommandSender sender) {
        Util.sendMsg(sender, "Usage: /boiler <help|info|updateInterval|client|display>");
    }
}
