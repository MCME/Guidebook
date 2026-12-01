package com.mcmiddleearth.guidebook.text;

import com.mcmiddleearth.guidebook.area.LoadProblem;
import com.mcmiddleearth.guidebook.area.ReloadSummary;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

/**
 * Tells staff what a reload of every Area loaded: how many of the Area files and how many are Disabled, then one short
 * line per problem and per file waiting to be fixed by hand. Each line's colour says which it is, and a {@code [?]} at
 * its end invites a hover, which shows what went wrong and how to fix it.
 */
public final class ReloadReport {

    // More would push the count out of sight in chat; the server log has them all
    private static final int PROBLEMS_SHOWN = 5;

    /** How a line looks, and what its tooltip says became of the file. */
    private record Kind(TextColor color, String status) {}

    private static final Kind FAILURE = new Kind(NamedTextColor.RED, "Not loaded");
    private static final Kind WARNING = new Kind(NamedTextColor.GOLD, "Loaded, with a warning");
    private static final Kind WAITING = new Kind(NamedTextColor.GRAY, "Waiting to be fixed by hand");

    private ReloadReport() {}

    /** The reply to {@code /guidebook reload}. */
    public static List<Component> forChat(ReloadSummary summary) {
        List<Component> problems = new ArrayList<>();
        summary.failures().forEach(problem -> problems.add(line(problem, FAILURE)));
        summary.warnings().forEach(problem -> problems.add(line(problem, WARNING)));

        List<Component> lines = new ArrayList<>();
        lines.add(GuidebookMessages.info(count(summary, "Reloaded", "reload")));
        lines.addAll(problems.subList(0, Math.min(problems.size(), PROBLEMS_SHOWN)));
        if (problems.size() > PROBLEMS_SHOWN) {
            lines.add(Component.text(
                    " and " + (problems.size() - PROBLEMS_SHOWN) + " more: see the server log", NamedTextColor.GRAY));
        }
        summary.unconverted().forEach(problem -> lines.add(line(problem, WAITING)));
        return lines;
    }

    /** What startup logs, pointing at the problems instead of repeating them, since each is logged as it's found. */
    public static List<String> forLog(ReloadSummary summary) {
        boolean problems = !summary.failures().isEmpty() || !summary.warnings().isEmpty();
        List<String> lines = new ArrayList<>();
        lines.add(count(summary, "Loaded", "load") + (problems ? ". The problems are logged above." : "."));
        summary.unconverted().forEach(problem -> lines.add(problem.logLine()));
        return lines;
    }

    private static String count(ReloadSummary summary, String done, String toDo) {
        if (summary.areaFileCount() == 0) {
            return "There are no Guidebook areas to " + toDo;
        }
        String files = summary.areaFileCount() + " Area file" + (summary.areaFileCount() == 1 ? "" : "s");
        String loaded = summary.loadedAll() ? files : summary.loadedCount() + "/" + files;
        String disabled = summary.disabledCount() == 0 ? "" : " · " + summary.disabledCount() + " Disabled";
        return done + " " + loaded + disabled;
    }

    // The whole line shows the tooltip, so the [?] needn't be hit exactly
    private static Component line(LoadProblem problem, Kind kind) {
        return Component.text()
                .append(Component.text(" > " + problem.file() + ": " + problem.reason() + " ", kind.color()))
                .append(Component.text("[?]", NamedTextColor.WHITE))
                .hoverEvent(HoverEvent.showText(tooltip(problem, kind)))
                .build();
    }

    // One part per line; Minecraft wraps a long one by itself
    private static Component tooltip(LoadProblem problem, Kind kind) {
        TextComponent.Builder tooltip = Component.text()
                .append(Component.text(problem.file(), NamedTextColor.WHITE))
                .append(Component.newline())
                .append(Component.text(kind.status(), kind.color()))
                .append(Component.newline())
                .append(Component.text(problem.why(), NamedTextColor.GRAY));
        problem.fix()
                .ifPresent(fix -> tooltip.append(Component.newline())
                        .append(Component.text("To fix: " + fix, NamedTextColor.GREEN)));
        return tooltip.build();
    }
}
