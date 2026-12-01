package com.mcmiddleearth.guidebook.text;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mcmiddleearth.guidebook.area.LoadProblem;
import com.mcmiddleearth.guidebook.area.ReloadSummary;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

class ReloadReportTest {

    private static final LoadProblem NO_WORLD = new LoadProblem(
            "world/a.yml",
            "names no world",
            "This file names no world.",
            Optional.of("correct the file, then /guidebook reload."));
    private static final LoadProblem NOT_WRITTEN = new LoadProblem(
            "world/b.yml", "converted, but couldn't be written back", "Its Legacy markup …", Optional.empty());
    private static final LoadProblem WAITING = new LoadProblem(
            "world/c.yml.unconverted", "fix by hand", "An earlier load set it aside.", Optional.empty());

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    private static List<String> plain(List<Component> lines) {
        return lines.stream().map(ReloadReportTest::plain).toList();
    }

    @Test
    void whenEveryAreaFileLoadedItCountsThemAndHowManyAreDisabled() {
        ReloadSummary summary = new ReloadSummary(65, 65, 6, List.of(), List.of(), List.of());

        assertEquals(List.of("[Guidebook] Reloaded 65 Area files · 6 Disabled"), plain(ReloadReport.forChat(summary)));
    }

    @Test
    void whenSomeFailedItCountsThoseLoadedThenGivesOneLinePerProblemAndFileWaiting() {
        ReloadSummary summary = new ReloadSummary(65, 64, 0, List.of(NO_WORLD), List.of(NOT_WRITTEN), List.of(WAITING));

        assertEquals(
                List.of(
                        "[Guidebook] Reloaded 64/65 Area files",
                        " > world/a.yml: names no world [?]",
                        " > world/b.yml: converted, but couldn't be written back [?]",
                        " > world/c.yml.unconverted: fix by hand [?]"),
                plain(ReloadReport.forChat(summary)));
    }

    @Test
    void hoveringAProblemShowsTheFileWhatBecameOfItWhyAndHowToFixIt() {
        ReloadSummary summary = new ReloadSummary(2, 1, 0, List.of(NO_WORLD), List.of(NOT_WRITTEN), List.of());

        List<Component> lines = ReloadReport.forChat(summary);

        Component tooltip = (Component) lines.get(1).hoverEvent().value();
        assertEquals(
                "world/a.yml\nNot loaded\nThis file names no world.\nTo fix: correct the file, then /guidebook reload.",
                plain(tooltip));
        assertEquals(NamedTextColor.RED, tooltip.children().get(2).color());
        assertEquals(HoverEvent.Action.SHOW_TEXT, lines.get(2).hoverEvent().action());
        assertEquals("world/b.yml\nLoaded, with a warning\nIts Legacy markup …", plain((Component)
                lines.get(2).hoverEvent().value()));
    }

    @Test
    void overFiveProblemsItShowsTheFirstFiveAndPointsAtTheServerLog() {
        List<LoadProblem> failures = List.of(NO_WORLD, NO_WORLD, NO_WORLD, NO_WORLD, NO_WORLD, NO_WORLD);
        ReloadSummary summary = new ReloadSummary(7, 0, 0, failures, List.of(NOT_WRITTEN), List.of());

        List<String> lines = plain(ReloadReport.forChat(summary));

        assertEquals(7, lines.size());
        assertEquals(" and 2 more: see the server log", lines.getLast());
    }

    @Test
    void theStartupLogPointsAtTheProblemsLoggedAboveInsteadOfRepeatingThem() {
        ReloadSummary summary = new ReloadSummary(65, 64, 6, List.of(NO_WORLD), List.of(), List.of());

        assertEquals(
                List.of("Loaded 64/65 Area files · 6 Disabled. The problems are logged above."),
                ReloadReport.forLog(summary));
    }
}
