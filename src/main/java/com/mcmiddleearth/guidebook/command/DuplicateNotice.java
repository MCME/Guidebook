package com.mcmiddleearth.guidebook.command;

import com.mcmiddleearth.guidebook.area.Area;
import com.mcmiddleearth.guidebook.area.AreaStore;
import com.mcmiddleearth.guidebook.area.DuplicateName;
import com.mcmiddleearth.guidebook.text.GuidebookMessages;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.Plugin;

/**
 * Tells staff who join while any Area is a duplicate (see {@link DuplicateName}), so they compare it with the Area it
 * clashed with and delete or rename one. Nothing else is stored, so the notice lasts until no duplicate is left.
 */
public final class DuplicateNotice implements Listener {

    // From plugin.yml: staff are the ones who can fix it
    private static final String STAFF = "guidebook.staff";

    private final AreaStore store;
    private final Plugin plugin;

    public DuplicateNotice(AreaStore store, Plugin plugin) {
        this.store = store;
        this.plugin = plugin;
    }

    @EventHandler
    public void playerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!player.hasPermission(STAFF) || store.clashes().isEmpty()) {
            return;
        }
        // A tick later, so it isn't lost among the messages every join brings
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> tell(player), 1);
    }

    private void tell(Player player) {
        List<Component> lines = lines(store.clashes());
        if (player.isOnline() && !lines.isEmpty()) {
            GuidebookMessages.startBlock(player);
            lines.forEach(line -> GuidebookMessages.send(player, line));
        }
    }

    /**
     * The notice, each part opening with a line saying staff must act: the clashes whose original Area is left, listed
     * under one opening line with a blank line between them, then each duplicate whose original is gone, on its own.
     * Every Area has the buttons {@code /guidebook list} gives it, and one to rename it. Empty if there are no clashes.
     */
    public static List<Component> lines(List<AreaStore.Clash> clashes) {
        List<Component> lines = new ArrayList<>();
        List<AreaStore.Clash> withOriginal =
                clashes.stream().filter(clash -> clash.original().isPresent()).toList();
        if (!withOriginal.isEmpty()) {
            lines.add(GuidebookMessages.actionNeeded(
                    "These Areas had the same name, so Guidebook renamed the copies. Compare them, then delete or"
                            + " rename one."));
        }
        for (AreaStore.Clash clash : withOriginal) {
            // A blank line between clashes, so each reads as a group of its own
            if (clash != withOriginal.getFirst()) {
                lines.add(Component.empty());
            }
            List<Area> group = new ArrayList<>();
            group.add(clash.original().orElseThrow());
            group.addAll(clash.duplicates());
            boolean oneWorld = group.stream().map(Area::worldName).distinct().count() == 1;
            group.forEach(area -> lines.add(areaLine(area, !oneWorld)));
        }
        clashes.stream()
                .filter(clash -> clash.original().isEmpty())
                .flatMap(clash -> clash.duplicates().stream())
                .forEach(duplicate -> {
                    String name = duplicate.name();
                    String originalName = DuplicateName.originalName(name).orElseThrow();
                    // Says what the server can see, not why: the original may have been deleted or renamed. The new
                    // name is known, so the button renames straight away
                    lines.add(GuidebookMessages.actionNeeded(
                            "No Area is called ",
                            GuidebookMessages.stressed(originalName),
                            " any more, so ",
                            GuidebookMessages.stressed(name),
                            " can have that name. ",
                            GuidebookMessages.runsCommand(
                                    Component.text("[Rename to " + originalName + "]", NamedTextColor.GREEN),
                                    "/guidebook rename " + name + " " + originalName,
                                    "Rename " + name + " to " + originalName)));
                    lines.add(areaLine(duplicate, false));
                });
        return lines;
    }

    /**
     * The Area's buttons, then its name, which the eye goes to, so nothing follows it. The world comes before the name,
     * as in the Area file's path, so names in one world line up, and only when the Areas shown together are in more
     * than one world. The name's tooltip says the world either way.
     */
    private static Component areaLine(Area area, boolean showWorld) {
        // On every line, so the names line up, and renaming the original fixes a clash too. Suggested rather than run,
        // since staff still have to type the new name
        Component rename = GuidebookMessages.suggestsCommand(
                Component.text("R", NamedTextColor.YELLOW), "/guidebook rename " + area.name() + " ", "Rename");
        Component hover = GuidebookList.nameHover(area)
                .append(Component.newline())
                .append(Component.text("World: " + area.worldName(), NamedTextColor.GRAY));
        // Indented a little and marked, so the line reads as part of the opening line above it
        return Component.text()
                .append(Component.text(" › ", NamedTextColor.DARK_GRAY))
                .append(GuidebookList.buttons(area))
                .append(Component.text(" "))
                .append(rename)
                .append(Component.text("  "))
                .append(
                        showWorld
                                ? Component.text(area.worldName() + "/", NamedTextColor.DARK_GRAY)
                                : Component.empty())
                .append(GuidebookList.name(area, hover))
                .build();
    }
}
