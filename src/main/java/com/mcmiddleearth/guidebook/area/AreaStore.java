package com.mcmiddleearth.guidebook.area;

import com.mcmiddleearth.guidebook.webmap.MarkerLayer;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Holds every Area, keeps each one's file up to date through {@link AreaFiles}, and draws every Area on the Web map
 * after each change (ADR 0007).
 *
 * <p>A change either reaches the Area's file or doesn't happen: if the file can't be written or deleted, the Area is
 * left as it was and the change returns {@link ChangeOutcome.NotWritten}, so players and the Web map never see an
 * Area its file doesn't hold. An Area stays the same object through every change, a reload included, since the Watchman
 * and open dialogs hold it. A change to an Area deleted since the caller found it, or dropped by a reload, returns
 * {@link ChangeOutcome.Gone}.
 */
public final class AreaStore {

    // The characters Brigadier allows in an unquoted word, so every name can be typed as one argument
    private static final Pattern VALID_NAME = Pattern.compile("[0-9A-Za-z_\\-.+]+");

    private final Map<String, Area> areas = new HashMap<>();

    private final AreaFiles files;
    private final MarkerLayer webMapLayer;
    private final Logger logger;

    /**
     * Holds no Areas until {@link #reload()}.
     *
     * @param logger where load problems are logged
     */
    public AreaStore(AreaFiles files, MarkerLayer webMapLayer, Logger logger) {
        this.files = files;
        this.webMapLayer = webMapLayer;
        this.logger = logger;
    }

    /**
     * Makes the Areas what the files hold, and draws the Web map again from scratch. Each problem is logged.
     *
     * <p>An Area the store holds whose name a file still has keeps being the same object, taking what its file now
     * holds, so players standing in it aren't Welcomed again. Names are paired exactly first, then ignoring case, and
     * each held Area at most once; an Area paired ignoring case takes its file's spelling. A held Area no file was
     * paired with is dropped.
     */
    public ReloadSummary reload() {
        Map<String, Area> held = new HashMap<>(areas);
        areas.clear();
        AreaFiles.Loaded loaded = files.loadAll();

        loaded.backup()
                .ifPresent(backup -> logger.info("Backed up the Guidebook folder to " + backup
                        + " before converting Guidebook areas from Legacy markup to MiniMessage."));
        List<LoadProblem> failures = new ArrayList<>(loaded.failures());
        // Areas are named by the files' names, so two files of one name can only be in different folders. Sorted, so
        // which of them loads doesn't depend on the order the files were found
        Map<String, String> fileOfName = new HashMap<>();
        List<Area> loadedAreas = new ArrayList<>();
        loaded.found().stream()
                .sorted(Comparator.comparing(AreaFiles.AreaInFile::file))
                .forEach(found -> {
                    String name = found.area().name();
                    String first = fileOfName.putIfAbsent(name, found.file());
                    if (first == null) {
                        loadedAreas.add(found.area());
                    } else {
                        failures.add(new LoadProblem(
                                found.file(),
                                "same name as " + first,
                                "Another file, " + first + ", has the same Area name, and that one was loaded.",
                                Optional.of("rename or delete one of them, then /guidebook reload.")));
                    }
                });
        holdLoadedAreas(held, loadedAreas);
        failures.forEach(problem -> logger.severe(problem.logLine()));
        loaded.warnings().forEach(problem -> logger.severe(problem.logLine()));

        webMapLayer.clear();
        drawAreas();
        int disabledCount =
                (int) areas.values().stream().filter(area -> !area.isEnabled()).count();
        return new ReloadSummary(
                loaded.areaFileCount(), areas.size(), disabledCount, failures, loaded.warnings(), loaded.unconverted());
    }

    /**
     * Adds a new Area with {@code details}. Returns {@link ChangeOutcome.NameTaken} if its name can no longer be given
     * (see {@link #newNameProblem}), since another Area may have taken it while staff filled in the dialog.
     */
    public ChangeOutcome create(Area area, AreaDetails details) {
        if (newNameProblem(area.name()).isPresent()) {
            return new ChangeOutcome.NameTaken();
        }

        area.setDetails(details);
        try {
            files.write(area);
        } catch (IOException ex) {
            return new ChangeOutcome.NotWritten(ex);
        }

        areas.put(area.name(), area);
        drawAreas();
        return new ChangeOutcome.Done();
    }

    public ChangeOutcome delete(Area area) {
        if (!isCurrent(area)) {
            return new ChangeOutcome.Gone();
        }

        if (!files.delete(area.worldName(), area.name())) {
            return new ChangeOutcome.NotWritten(new IOException("Couldn't delete the file of Area " + area.name()
                    + " in the folder of world " + area.worldName() + "."));
        }

        areas.remove(area.name());
        eraseArea(area.name());
        drawAreas();
        return new ChangeOutcome.Done();
    }

    /**
     * Gives the Area {@code newName}, so players standing in it aren't Welcomed again. Its file under the old name is
     * deleted afterwards; if that fails, the rename stands but returns {@link ChangeOutcome.DoneButOldFileLeft},
     * because the Area would load under both names.
     */
    public ChangeOutcome rename(Area area, String newName) {
        if (!isCurrent(area)) {
            return new ChangeOutcome.Gone();
        }
        if (newNameProblem(newName).isPresent()) {
            return new ChangeOutcome.NameTaken();
        }

        String oldName = area.name();
        giveName(area, newName);
        try {
            files.write(area);
        } catch (IOException ex) {
            giveName(area, oldName);
            return new ChangeOutcome.NotWritten(ex);
        }

        boolean oldFileDeleted = files.delete(area.worldName(), oldName);
        eraseArea(oldName);
        drawAreas();
        return oldFileDeleted
                ? new ChangeOutcome.Done()
                : new ChangeOutcome.DoneButOldFileLeft(area.worldName(), oldName);
    }

    /**
     * Places the Area as {@link Area#place} does, possibly in another world or with another Shape. Moving it to
     * another world deletes its file in the old world's folder; if that fails, the move stands but returns
     * {@link ChangeOutcome.DoneButOldFileLeft}.
     */
    public ChangeOutcome move(Area area, String worldName, WarpPoint warpPoint, AreaGeometry geometry) {
        if (!isCurrent(area)) {
            return new ChangeOutcome.Gone();
        }

        String oldWorldName = area.worldName();
        WarpPoint oldWarpPoint = area.warpPoint();
        AreaGeometry oldGeometry = area.geometry();
        area.place(worldName, warpPoint, geometry);
        try {
            files.write(area);
        } catch (IOException ex) {
            area.place(oldWorldName, oldWarpPoint, oldGeometry);
            return new ChangeOutcome.NotWritten(ex);
        }

        boolean oldFileGone = Objects.equals(oldWorldName, worldName) || files.delete(oldWorldName, area.name());
        // The marker's id doesn't change, so this replaces it even in another world
        drawAreas();
        return oldFileGone ? new ChangeOutcome.Done() : new ChangeOutcome.DoneButOldFileLeft(oldWorldName, area.name());
    }

    public ChangeOutcome edit(Area area, AreaDetails details) {
        if (!isCurrent(area)) {
            return new ChangeOutcome.Gone();
        }

        AreaDetails oldDetails = area.details();
        area.setDetails(details);
        try {
            files.write(area);
        } catch (IOException ex) {
            area.setDetails(oldDetails);
            return new ChangeOutcome.NotWritten(ex);
        }

        drawAreas();
        return new ChangeOutcome.Done();
    }

    /**
     * The Area a typed name reaches, ignoring case. An Area with exactly that name wins, for folders that already hold
     * names differing only in case.
     */
    public Optional<Area> find(String name) {
        Area exact = areas.get(name);
        if (exact != null) {
            return Optional.of(exact);
        }
        return areas.values().stream()
                .filter(area -> area.name().equalsIgnoreCase(name))
                .findFirst();
    }

    /** Why the name can't be given to a new or renamed Area, or empty if it can. */
    public Optional<String> newNameProblem(String name) {
        if (!VALID_NAME.matcher(name).matches()) {
            return Optional.of("'" + name + "' isn't a valid Area name. Use only letters, digits and _ - . +");
        }
        return find(name).map(area -> "Area " + area.name() + " already has that name");
    }

    /** A suggested Area name, with what its tooltip shows about the Area. */
    public record Suggestion(String name, String title, Shape shape, boolean disabled) {}

    /**
     * The Areas whose name has a hyphen segment starting with the typed text, ignoring case, since an Area name is
     * written {@code <world>-<project>-<place>}: {@code minas} and {@code gondor-mi} both reach
     * {@code world-gondor-minas}.
     */
    public List<Suggestion> suggest(String typed) {
        String search = typed.toLowerCase(Locale.ROOT);
        return areas.values().stream()
                .filter(area -> anySegmentStartsWith(area.name(), search))
                .map(area -> new Suggestion(area.name(), area.details().title(), area.shape(), !area.isEnabled()))
                .toList();
    }

    /** Every Area, as it is now; later changes show through. */
    public Collection<Area> all() {
        return Collections.unmodifiableCollection(areas.values());
    }

    private static boolean anySegmentStartsWith(String name, String search) {
        String lowerName = name.toLowerCase(Locale.ROOT);
        if (lowerName.startsWith(search)) {
            return true;
        }
        for (int i = lowerName.indexOf('-'); i != -1; i = lowerName.indexOf('-', i + 1)) {
            if (lowerName.startsWith(search, i + 1)) {
                return true;
            }
        }
        return false;
    }

    /** Holds each loaded Area, or the held Area it pairs with (see {@link #reload}) taking what the loaded one has. */
    private void holdLoadedAreas(Map<String, Area> held, List<Area> loadedAreas) {
        List<Area> unpaired = new ArrayList<>();
        for (Area loadedArea : loadedAreas) {
            Area exact = held.remove(loadedArea.name());
            if (exact == null) {
                unpaired.add(loadedArea);
            } else {
                hold(exact, loadedArea);
            }
        }
        for (Area loadedArea : unpaired) {
            Optional<Area> sameIgnoringCase = held.values().stream()
                    .filter(area -> area.name().equalsIgnoreCase(loadedArea.name()))
                    .min(Comparator.comparing(Area::name));
            sameIgnoringCase.ifPresentOrElse(
                    area -> {
                        held.remove(area.name());
                        hold(area, loadedArea);
                    },
                    () -> areas.put(loadedArea.name(), loadedArea));
        }
    }

    /** Holds {@code area}, given everything {@code loadedArea} has. */
    private void hold(Area area, Area loadedArea) {
        area.takeFrom(loadedArea);
        areas.put(area.name(), area);
    }

    /** Gives the Area {@code name}, keeping it under that name in the store. */
    private void giveName(Area area, String name) {
        areas.remove(area.name());
        area.setName(name);
        areas.put(name, area);
    }

    /**
     * Whether the Area is the one the store holds under its name, which it stays through every change that keeps it
     * (see the class Javadoc).
     */
    private boolean isCurrent(Area area) {
        return areas.get(area.name()) == area;
    }

    /**
     * Draws every Area again, since a change to one can change whether another holds an Area and so is drawn unfilled.
     */
    private void drawAreas() {
        List<Area> all = List.copyOf(areas.values());
        all.forEach(area -> webMapLayer.put(AreaMarkers.toMarker(area, all)));
    }

    private void eraseArea(String areaName) {
        webMapLayer.remove(AreaMarkers.id(areaName));
    }
}
