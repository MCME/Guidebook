package com.mcmiddleearth.guidebook.area;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * A way of keeping each Area in a file of its own, filed under its world's name and its Area name. Loading builds new
 * Areas from the files every time, so an Area loaded earlier is never handed out again.
 */
public interface AreaFiles {

    /**
     * An Area loaded from {@code file}, written as staff would find it among the files.
     */
    record AreaInFile(Area area, String file) {}

    /**
     * Every Area the files hold. A file that can't be read is left out and reported as a failure instead. Files are
     * written as {@link LoadProblem#file} is.
     *
     * @param areaFileCount how many Area files were found, whether or not they loaded
     * @param backup where the files were copied to before this load changed any of them, if it did
     * @param failures each problem that kept Area files from loading; one can cover many files
     * @param warnings each problem about an Area that did load
     * @param unconverted files an earlier load set aside, waiting to be fixed by hand; not Area files, so not counted
     */
    record Loaded(
            List<AreaInFile> found,
            int areaFileCount,
            Optional<File> backup,
            List<LoadProblem> failures,
            List<LoadProblem> warnings,
            List<LoadProblem> unconverted) {

        public List<Area> areas() {
            return found.stream().map(AreaInFile::area).toList();
        }
    }

    Loaded loadAll();

    /** Writes the Area to the file for its world and name, replacing what that file held. */
    void write(Area area) throws IOException;

    /** @return false if there was no such file or it couldn't be deleted */
    boolean delete(String worldName, String areaName);

    /**
     * Renames an Area file in its own folder, so the Area it holds is named {@code newAreaName}. Never replaces another
     * file.
     *
     * @param file the file, written as {@link AreaInFile#file} is
     * @return the renamed file, written the same way, or empty if it couldn't be renamed
     */
    Optional<String> rename(String file, String newAreaName);
}
