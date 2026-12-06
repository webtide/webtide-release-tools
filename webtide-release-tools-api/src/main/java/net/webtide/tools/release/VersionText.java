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
    // a release header line, like "12.0.23 - 02 July 2025" or the older "jetty-12.0.23 - 02 July 2025"
    private static final Pattern SECTION = Pattern.compile("^(?:jetty-)?\\d+\\.\\d+\\.\\d+\\S* - \\S.*");

    private VersionText()
    {
    }

    /**
     * The CVE FIX lines of a release: the ones in that version's section, or, while it has no section yet,
     * the ones still waiting above the first release section.
     */
    public static List<Cve> releaseCves(String content, String version)
    {
        List<String> lines = content.lines().toList();
        // waiting lines belong to the next release, so they don't count once this version has its section
        boolean pending = version == null || lines.stream().noneMatch(line -> isHeaderOf(line, version));
        boolean inVersion = false;
        List<Cve> cves = new ArrayList<>();
        for (String line : lines)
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
     * Adds a release section. It takes the place of this version's -SNAPSHOT line, goes under any other
     * -SNAPSHOT line, or else at the top. Waiting CVE FIX lines that made it into the entry are removed,
     * other waiting lines stay.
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
        int snapshot = Iterables.indexOf(lines.subList(0, section), line -> line.strip().endsWith("-SNAPSHOT"));
        boolean released = snapshot >= 0 && bare(lines.get(snapshot).strip()).equals(version + "-SNAPSHOT");
        List<String> head = lines.subList(0, released ? snapshot : snapshot + 1);
        List<String> waiting = lines.subList(snapshot + 1, section);

        // the -SNAPSHOT line, the new entry, the other waiting lines, then the older sections, with a blank line between them
        return Stream.of(
                head.stream().filter(line -> !foldedIn(line, entry)).collect(Collectors.joining("\n")),
                String.join("\n", entry.stripTrailing().lines().toList()),
                waiting.stream().filter(line -> !line.isBlank() && !foldedIn(line, entry)).collect(Collectors.joining("\n")),
                String.join("\n", lines.subList(section, lines.size())))
            .filter(block -> !block.isBlank())
            .collect(Collectors.joining("\n\n"))
            .stripTrailing() + "\n";
    }

    // a waiting FIX line the entry already lists
    private static boolean foldedIn(String line, String entry)
    {
        Cve cve = Cve.parseFixLine(line);
        return cve != null && entry.contains(cve.id());
    }

    private static boolean isHeaderOf(String line, String version)
    {
        return SECTION.matcher(line).matches() && bare(line).startsWith(version + " - ");
    }

    private static String bare(String line)
    {
        return line.replaceFirst("^jetty-", "");
    }
}
