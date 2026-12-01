package com.mcmiddleearth.guidebook.area;

import com.mcmiddleearth.guidebook.webmap.MarkerLayer;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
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

    // Keyed by lowercase name, since names are unique ignoring case: reload renames clashing files and create and
    // rename refuse a name taken ignoring case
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
     * holds, so players standing in it aren't Welcomed again. Names are paired ignoring case, so a file renamed by hand
     * to another case of its name keeps its Area, which takes the file's spelling. A held Area no file was paired with
     * is dropped.
     */
    public ReloadSummary reload() {
        Map<String, Area> held = new HashMap<>(areas);
        areas.clear();
        AreaFiles.Loaded loaded = files.loadAll();

        loaded.backup()
                .ifPresent(backup -> logger.info("Backed up the Guidebook folder to " + backup
                        + " before converting Guidebook areas from Legacy markup to MiniMessage."));
        List<LoadProblem> failures = new ArrayList<>(loaded.failures());
        List<LoadProblem> renames = new ArrayList<>();
        List<Area> loadedAreas = renameClashes(loaded.found(), failures, renames);
        holdLoadedAreas(held, loadedAreas);
        failures.forEach(problem -> logger.severe(problem.logLine()));
        loaded.warnings().forEach(problem -> logger.severe(problem.logLine()));
        renames.forEach(problem -> logger.warning(problem.logLine()));

        webMapLayer.clear();
        drawAreas();
        int disabledCount =
                (int) areas.values().stream().filter(area -> !area.isEnabled()).count();
        List<LoadProblem> warnings = new ArrayList<>(loaded.warnings());
        warnings.addAll(renames);
        return new ReloadSummary(
                loaded.areaFileCount(), areas.size(), disabledCount, failures, warnings, loaded.unconverted());
    }

    /**
     * The Areas found, with each file whose name clashes with an earlier one's ignoring case renamed to a duplicate
     * (see {@link DuplicateName}), so every name is unique ignoring case. Files are taken in order of their paths, so
     * which keeps the name doesn't depend on the order they were found. Each rename is added to {@code renames}, and a
     * file that couldn't be renamed is left out and added to {@code failures}.
     */
    private List<Area> renameClashes(
            List<AreaFiles.AreaInFile> found, List<LoadProblem> failures, List<LoadProblem> renames) {
        Set<String> takenNames = new HashSet<>();
        found.forEach(inFile -> takenNames.add(lowercase(inFile.area().name())));
        Map<String, String> fileOfName = new HashMap<>();
        List<Area> loadedAreas = new ArrayList<>();
        for (AreaFiles.AreaInFile inFile : found.stream()
                .sorted(Comparator.comparing(AreaFiles.AreaInFile::file))
                .toList()) {
            Area area = inFile.area();
            String name = area.name();
            String first = fileOfName.putIfAbsent(lowercase(name), inFile.file());
            if (first == null) {
                loadedAreas.add(area);
                continue;
            }
            String newName = DuplicateName.freeName(name, takenNames);
            Optional<String> renamed = files.rename(inFile.file(), newName);
            if (renamed.isEmpty()) {
                failures.add(new LoadProblem(
                        inFile.file(),
                        "same name as " + first,
                        sameNameAs(first) + ", and that one was loaded. This file couldn't be renamed to " + newName
                                + ".yml.",
                        Optional.of("rename or delete one of them, then /guidebook reload.")));
                continue;
            }
            takenNames.add(lowercase(newName));
            fileOfName.put(lowercase(newName), renamed.get());
            area.setName(newName);
            loadedAreas.add(area);
            renames.add(new LoadProblem(
                    renamed.get(),
                    "renamed, same name as " + first,
                    sameNameAs(first) + ", so this file, " + inFile.file() + ", was renamed and loaded as Area "
                            + newName + ".",
                    Optional.of("compare the two Areas, then /guidebook delete one or /guidebook rename it.")));
        }
        return loadedAreas;
    }

    private static String sameNameAs(String firstFile) {
        return "Another file, " + firstFile + ", has the same Area name ignoring case";
    }

    private static String lowercase(String name) {
        return name.toLowerCase(Locale.ROOT);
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

        areas.put(lowercase(area.name()), area);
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

        areas.remove(lowercase(area.name()));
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

        // Details don't change which Area holds which, so the others are drawn as they were
        drawArea(area);
        return new ChangeOutcome.Done();
    }

    /** The Area a typed name reaches, ignoring case. */
    public Optional<Area> find(String name) {
        return Optional.ofNullable(areas.get(lowercase(name)));
    }

    /** Why the name can't be given to a new or renamed Area, or empty if it can. */
    public Optional<String> newNameProblem(String name) {
        if (!VALID_NAME.matcher(name).matches()) {
            return Optional.of("'" + name + "' isn't a valid Area name. Use only letters, digits and _ - . +");
        }
        // So only a reload can make a duplicate, and the name alone marks one
        if (DuplicateName.isDuplicate(name)) {
            return Optional.of("'" + name + "' ends in " + DuplicateName.SUFFIX
                    + ", which is kept for the duplicates Guidebook renames.");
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

    /**
     * The duplicates (see {@link DuplicateName}) of one original name, with the Area that has it, if one still does.
     *
     * @param duplicates in order of name, ignoring case
     */
    public record Clash(Optional<Area> original, List<Area> duplicates) {}

    /**
     * A clash for each original name some duplicate has, in order of that name ignoring case; none once no Area is a
     * duplicate. Each lasts until its duplicates are renamed or deleted, even if the original Area is deleted first.
     */
    public List<Clash> clashes() {
        Map<String, List<Area>> duplicatesOfName = new TreeMap<>();
        areas.values()
                .forEach(area -> DuplicateName.originalName(area.name())
                        .ifPresent(original -> duplicatesOfName
                                .computeIfAbsent(lowercase(original), name -> new ArrayList<>())
                                .add(area)));
        return duplicatesOfName.entrySet().stream()
                .map(entry -> new Clash(
                        find(entry.getKey()),
                        entry.getValue().stream()
                                .sorted(Comparator.comparing(Area::name, String.CASE_INSENSITIVE_ORDER))
                                .toList()))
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
        for (Area loadedArea : loadedAreas) {
            Area heldArea = held.get(lowercase(loadedArea.name()));
            if (heldArea == null) {
                areas.put(lowercase(loadedArea.name()), loadedArea);
            } else {
                heldArea.takeFrom(loadedArea);
                areas.put(lowercase(heldArea.name()), heldArea);
            }
        }
    }

    /** Gives the Area {@code name}, keeping it under that name in the store. */
    private void giveName(Area area, String name) {
        areas.remove(lowercase(area.name()));
        area.setName(name);
        areas.put(lowercase(name), area);
    }

    /**
     * Whether the Area is the one the store holds under its name, which it stays through every change that keeps it
     * (see the class Javadoc).
     */
    private boolean isCurrent(Area area) {
        return areas.get(lowercase(area.name())) == area;
    }

    /**
     * Draws every Area again, since a change to one can change whether another holds an Area and so is drawn unfilled.
     */
    private void drawAreas() {
        AreaMarkers.toMarkers(areas.values()).forEach(webMapLayer::put);
    }

    private void drawArea(Area area) {
        webMapLayer.put(AreaMarkers.toMarker(area, areas.values()));
    }

    private void eraseArea(String areaName) {
        webMapLayer.remove(AreaMarkers.id(areaName));
    }
}
