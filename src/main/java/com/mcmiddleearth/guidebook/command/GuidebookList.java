/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package com.mcmiddleearth.guidebook.command;

import com.mcmiddleearth.guidebook.GuidebookPlugin;
import com.mcmiddleearth.guidebook.area.Area;
import com.mcmiddleearth.guidebook.text.AreaText;
import com.mcmiddleearth.guidebook.text.GuidebookMessages;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.command.CommandSender;

/**
 * @author Eriol_Eandur
 */
final class GuidebookList {

    private static final int PAGE_LENGTH = 10;

    private GuidebookList() {}

    /**
     * Sends one page of the Areas whose names contain {@code filter}, ignoring case, one line each. Hovering a name
     * shows the Area's Title, Shape and Enabled state, and Disabled names are grey. Each line starts with buttons that
     * run {@code edit}, {@code warp}, {@code select} and {@code delete} for its Area. The page arrows show the
     * neighbouring pages.
     *
     * @param filter the text to search for, or empty to list every Area
     * @param page the page to show, moved into range if there's no such page
     */
    static void send(CommandSender sender, String filter, int page) {
        String search = filter.toLowerCase(Locale.ROOT);
        List<Area> areas = GuidebookPlugin.getPluginInstance().getAreaStore().all().stream()
                .filter(area -> area.name().toLowerCase(Locale.ROOT).contains(search))
                .sorted(Comparator.comparing(Area::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
        if (areas.isEmpty()) {
            GuidebookMessages.sendInfo(
                    sender,
                    filter.isEmpty()
                            ? "There are no Guidebook areas."
                            : "No Guidebook area names contain '" + filter + "'.");
            return;
        }

        int maxPage = (areas.size() + PAGE_LENGTH - 1) / PAGE_LENGTH;
        int shownPage = Math.clamp(page, 1, maxPage);
        GuidebookMessages.startBlock(sender);
        GuidebookMessages.send(
                sender, GuidebookMessages.info("Guidebook areas [page " + shownPage + "/" + maxPage + "]"));
        if (shownPage > 1) {
            GuidebookMessages.send(sender, pageLink("---^ page up ^---", filter, shownPage - 1));
        }
        areas.stream()
                .skip((long) (shownPage - 1) * PAGE_LENGTH)
                .limit(PAGE_LENGTH)
                .forEach(area -> GuidebookMessages.send(sender, areaLine(area)));
        if (shownPage < maxPage) {
            GuidebookMessages.send(sender, pageLink("---v page down v---", filter, shownPage + 1));
        }
    }

    // ✎ W ⬚ 🗑 ... <name>. The buttons come first so they line up down the page, whatever the names' lengths, and
    // the short indent gives long names room before the line wraps. The button tooltips are short, since a tooltip
    // covers the name to its right
    private static Component areaLine(Area area) {
        return GuidebookMessages.infoShortIndented(
                buttons(area), Component.text("  ...  ", NamedTextColor.DARK_GRAY), name(area, nameHover(area)));
    }

    /** The buttons that run {@code edit}, {@code warp}, {@code select} and {@code delete} for the Area. */
    static Component buttons(Area area) {
        String name = area.name();
        return Component.text()
                .append(button("✎", NamedTextColor.WHITE, "edit", name, "Edit"))
                .append(Component.text(" "))
                .append(button("W", NamedTextColor.GREEN, "warp", name, "Warp"))
                .append(Component.text(" "))
                .append(button("⬚", NamedTextColor.AQUA, "select", name, "Set your WorldEdit selection to this area"))
                .append(Component.text(" "))
                .append(button("🗑", NamedTextColor.RED, "delete", name, "Delete"))
                .build();
    }

    /** The Area's name, grey if it's Disabled, showing {@code hover} when hovered. */
    static Component name(Area area, Component hover) {
        return Component.text(area.name(), area.isEnabled() ? NamedTextColor.BLUE : NamedTextColor.GRAY)
                .hoverEvent(HoverEvent.showText(hover));
    }

    // Clicking runs the command straight away; delete asks to confirm by itself
    private static Component button(String icon, TextColor color, String command, String name, String hover) {
        return GuidebookMessages.runsCommand(Component.text(icon, color), "/guidebook " + command + " " + name, hover);
    }

    // The Title as players see it, the Shape with its dimensions, and Enabled or Disabled
    static Component nameHover(Area area) {
        Component title = AreaText.isVisiblyBlank(area.details().title())
                ? Component.text("(no Title)", NamedTextColor.GRAY)
                : AreaText.render(area.details().title());
        return Component.text()
                .append(title)
                .append(Component.newline())
                .append(Component.text(shapeText(area), NamedTextColor.GRAY))
                .append(Component.newline())
                .append(
                        area.isEnabled()
                                ? Component.text("Enabled", NamedTextColor.GREEN)
                                : Component.text("Disabled", NamedTextColor.RED))
                .build();
    }

    // Such as "■ Cuboid, 21 × 30 blocks, from y 60 to 69"
    private static String shapeText(Area area) {
        return area.shape().symbol() + " " + capitalised(area.geometry().describe());
    }

    private static String capitalised(String text) {
        return text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
    }

    private static Component pageLink(String text, String filter, int page) {
        String command = "/guidebook list " + (filter.isEmpty() ? "" : filter + " ") + page;
        return GuidebookMessages.infoIndented(GuidebookMessages.runsCommand(
                Component.text(text, NamedTextColor.BLUE), command, "Click for page " + page + "."));
    }
}
