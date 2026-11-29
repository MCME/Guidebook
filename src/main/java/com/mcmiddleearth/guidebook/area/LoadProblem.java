package com.mcmiddleearth.guidebook.area;

import java.util.Optional;

/**
 * Something that went wrong loading Area files, told in a few words for one line of chat and in full for a tooltip and
 * the server log.
 *
 * @param file the Area file it's about, relative to Guidebook's data folder, or that folder itself when it's about
 *     every file
 * @param reason what went wrong, in a few words that follow the file's name
 * @param why what went wrong and what was done about it, in sentences that make sense under the file's name
 * @param fix what staff can do about it, starting in lower case to follow "To fix: ", if there's anything useful to say
 */
public record LoadProblem(String file, String reason, String why, Optional<String> fix) {

    /** The problem as one line for the server log. */
    public String logLine() {
        return file + ": " + why + fix.map(text -> " To fix: " + text).orElse("");
    }
}
