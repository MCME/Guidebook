package com.mcmiddleearth.guidebook.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcmiddleearth.guidebook.area.Area;
import com.mcmiddleearth.guidebook.area.AreaGeometry;
import com.mcmiddleearth.guidebook.area.AreaStore;
import com.mcmiddleearth.guidebook.area.TestAreas;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

class DuplicateNoticeTest {

    private static final Area MINAS = sphere("Minas", "world");
    private static final Area DUPLICATE = sphere("minas-duplicate", "world_nether");
    private static final Area LONE_DUPLICATE = sphere("edoras-duplicate", "world");

    private static Area sphere(String name, String worldName) {
        return TestAreas.area(name, worldName, new AreaGeometry.Sphere(0, 64, 0, 5));
    }

    private static List<String> plain(List<Component> lines) {
        return lines.stream()
                .map(PlainTextComponentSerializer.plainText()::serialize)
                .toList();
    }

    /** Every click in the line, in the order they appear. */
    private static List<ClickEvent> clicks(Component line) {
        List<ClickEvent> clicks = new ArrayList<>();
        if (line.clickEvent() != null) {
            clicks.add(line.clickEvent());
        }
        line.children().forEach(child -> clicks.addAll(clicks(child)));
        return clicks;
    }

    // Blue info text is easy to skim past, so the notice stands out as something staff must act on
    @Test
    void eachOpeningLineIsMarkedForStaffInBoldGold() {
        List<Component> lines = DuplicateNotice.lines(List.of(
                new AreaStore.Clash(Optional.of(MINAS), List.of(DUPLICATE)),
                new AreaStore.Clash(Optional.empty(), List.of(LONE_DUPLICATE))));

        for (Component opening : List.of(lines.get(0), lines.get(3))) {
            Component tag = opening.children().get(1);
            assertEquals("[Staff]", PlainTextComponentSerializer.plainText().serialize(tag));
            assertEquals(NamedTextColor.GOLD, tag.color());
            assertTrue(tag.hasDecoration(TextDecoration.BOLD));
            assertEquals(
                    Component.text("Only staff see this."), tag.hoverEvent().value());
            assertEquals(NamedTextColor.GOLD, opening.color());
        }
    }

    @Test
    void withNoClashThereIsNoNotice() {
        assertEquals(List.of(), DuplicateNotice.lines(List.of()));
    }

    @Test
    void aDuplicateIsListedUnderTheAreaItClashesWithEachAfterItsWorldWhenTheirWorldsDiffer() {
        List<Component> lines =
                DuplicateNotice.lines(List.of(new AreaStore.Clash(Optional.of(MINAS), List.of(DUPLICATE))));

        assertEquals(
                List.of(
                        "[Guidebook] [Staff] These Areas had the same name, so Guidebook renamed the copies."
                                + " Compare them, then delete or rename one.",
                        " › ✎ W ⬚ 🗑 R  world/Minas",
                        " › ✎ W ⬚ 🗑 R  world_nether/minas-duplicate"),
                plain(lines));
    }

    @Test
    void aClashAllInOneWorldLeavesTheWorldOut() {
        Area copy = sphere("Minas-duplicate", "world");

        List<Component> lines = DuplicateNotice.lines(List.of(new AreaStore.Clash(Optional.of(MINAS), List.of(copy))));

        assertEquals(List.of(" › ✎ W ⬚ 🗑 R  Minas", " › ✎ W ⬚ 🗑 R  Minas-duplicate"), plain(lines.subList(1, 3)));
    }

    // So the world can still be checked when it's left out of the line
    @Test
    void hoveringAnAreasNameShowsItsWorld() {
        List<Component> lines =
                DuplicateNotice.lines(List.of(new AreaStore.Clash(Optional.empty(), List.of(LONE_DUPLICATE))));

        Component name = lines.get(1).children().getLast();
        assertEquals(
                "edoras-duplicate", PlainTextComponentSerializer.plainText().serialize(name));
        String tooltip = PlainTextComponentSerializer.plainText()
                .serialize((Component) name.hoverEvent().value());
        assertTrue(tooltip.endsWith("\nWorld: world"), tooltip);
    }

    @Test
    void everyLineCanDeleteOrSuggestRenamingItsArea() {
        List<Component> lines =
                DuplicateNotice.lines(List.of(new AreaStore.Clash(Optional.of(MINAS), List.of(DUPLICATE))));

        assertTrue(clicks(lines.get(1)).contains(ClickEvent.runCommand("/guidebook delete Minas")));
        assertTrue(clicks(lines.get(2)).contains(ClickEvent.runCommand("/guidebook delete minas-duplicate")));
        assertTrue(clicks(lines.get(1)).contains(ClickEvent.suggestCommand("/guidebook rename Minas ")));
        assertTrue(clicks(lines.get(2)).contains(ClickEvent.suggestCommand("/guidebook rename minas-duplicate ")));
    }

    @Test
    void aDuplicateWhoseOriginalNameIsFreeIsListedAloneOfferingThatName() {
        List<Component> lines =
                DuplicateNotice.lines(List.of(new AreaStore.Clash(Optional.empty(), List.of(LONE_DUPLICATE))));

        assertEquals(
                List.of(
                        "[Guidebook] [Staff] No Area is called edoras any more, so edoras-duplicate"
                                + " can have that name. [Rename to edoras]",
                        " › ✎ W ⬚ 🗑 R  edoras-duplicate"),
                plain(lines));
    }

    // The new name is already known, so the button renames straight away
    @Test
    void theRenameToTheOriginalNameButtonRunsTheRename() {
        List<Component> lines =
                DuplicateNotice.lines(List.of(new AreaStore.Clash(Optional.empty(), List.of(LONE_DUPLICATE))));

        assertEquals(List.of(ClickEvent.runCommand("/guidebook rename edoras-duplicate edoras")), clicks(lines.get(0)));
    }

    @Test
    void clashesWithTheirOriginalComeFirstUnderOneOpeningLineWithABlankLineBetweenThem() {
        Area rohan = sphere("Rohan", "world");
        Area rohanDuplicate = sphere("rohan-duplicate", "world");

        List<String> lines = plain(DuplicateNotice.lines(List.of(
                new AreaStore.Clash(Optional.empty(), List.of(LONE_DUPLICATE)),
                new AreaStore.Clash(Optional.of(MINAS), List.of(DUPLICATE)),
                new AreaStore.Clash(Optional.of(rohan), List.of(rohanDuplicate)))));

        assertEquals(8, lines.size());
        assertTrue(lines.get(0).contains("These Areas had the same name"));
        assertEquals("", lines.get(3));
        assertEquals(" › ✎ W ⬚ 🗑 R  Rohan", lines.get(4));
        assertTrue(lines.get(6).contains("No Area is called edoras any more"));
    }
}
