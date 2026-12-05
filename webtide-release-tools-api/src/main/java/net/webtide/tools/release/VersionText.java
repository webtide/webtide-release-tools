//
// ========================================================================
// Copyright (c) Webtide LLC and others.
//
// This program and the accompanying materials are made available under the
// terms of the Apache License, Version 2.0 which is available at
// https://www.apache.org/licenses/LICENSE-2.0.
//
// SPDX-License-Identifier: Apache-2.0
// ========================================================================
//

package net.webtide.tools.release;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.google.common.collect.Iterables;

/**
 * Reads and updates the content of a VERSION.txt file.
 */
public final class VersionText
{
    // a release header line, like "12.0.23 - 02 July 2025"
    private static final Pattern SECTION = Pattern.compile("^\\d+\\.\\d+\\.\\d+\\S* - \\S.*");

    private VersionText()
    {
    }

    /**
     * The CVE FIX lines of a release: the ones still waiting above the first release section,
     * plus the ones already in that version's section, so a second run still finds them.
     */
    public static List<Cve> releaseCves(String content, String version)
    {
        List<Cve> cves = new ArrayList<>();
        boolean pending = true;
        boolean inVersion = false;
        for (String line : content.lines().toList())
        {
            if (SECTION.matcher(line).matches())
            {
                pending = false;
                inVersion = version != null && isHeaderOf(line, version);
            }
            else if (pending || inVersion)
            {
                Cve cve = Cve.parseFixLine(line);
                if (cve != null)
                    cves.add(cve);
            }
        }
        return cves;
    }

    /**
     * Adds a release section, under the -SNAPSHOT line if there is one, otherwise at the top.
     * Waiting CVE FIX lines are removed since the entry already has them. Other waiting lines stay.
     *
     * @return the new content, or null if this version already has a section
     */
    public static String insertSection(String content, String entry, String version)
    {
        List<String> lines = content.lines().toList();
        if (lines.stream().anyMatch(line -> isHeaderOf(line, version)))
            return null;

        int section = Iterables.indexOf(lines, line -> SECTION.matcher(line).matches());
        if (section < 0)
            section = lines.size();
        int headEnd = Iterables.indexOf(lines.subList(0, section), line -> line.strip().endsWith("-SNAPSHOT")) + 1;

        // the -SNAPSHOT line, the new entry, the other waiting lines, then the older sections, with a blank line between them
        return Stream.of(
                String.join("\n", lines.subList(0, headEnd)),
                String.join("\n", entry.stripTrailing().lines().toList()),
                lines.subList(headEnd, section).stream()
                    .filter(line -> !line.isBlank() && Cve.parseFixLine(line) == null)
                    .collect(Collectors.joining("\n")),
                String.join("\n", lines.subList(section, lines.size())))
            .filter(block -> !block.isEmpty())
            .collect(Collectors.joining("\n\n"))
            .stripTrailing() + "\n";
    }

    private static boolean isHeaderOf(String line, String version)
    {
        return SECTION.matcher(line).matches() && line.startsWith(version + " - ");
    }
}
