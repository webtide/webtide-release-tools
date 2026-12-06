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

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public record ChangeMetadata(Config config, String projectVersion, String date, Changelog changelog, List<Cve> cves)
{
    /**
     * What the writers need after a run: the version without the tag prefix, the date of the
     * current commit and the CVEs of that version.
     */
    public static ChangeMetadata of(Config config, ChangelogTool tool, String version) throws IOException
    {
        String bareVersion = config.bareVersion(version);
        String date = DateTimeFormatter.ofPattern("dd MMMM yyyy").format(tool.getCurrentVersionCommitterWhen());
        return new ChangeMetadata(config, bareVersion, date, tool.getChangelog(), Cve.forRelease(config, bareVersion));
    }

    /**
     * The changes to print: not skipped, not dependency bumps, lowest number first.
     */
    public List<Change> listedChanges()
    {
        return changelog.stream()
            .filter(change -> !change.isSkip() && !change.isDependency())
            .sorted(Comparator.comparingInt(Change::getRefNumber))
            .toList();
    }

    /**
     * The changes as text lines, grouped by category in config order. CVEs go first in their
     * category, and that category goes first if the config doesn't have it. Empty sections are dropped.
     */
    public Map<String, List<String>> sections(List<Change> changes, Function<Cve, String> cveLine, Function<Change, String> changeLine)
    {
        Map<String, List<Change>> groups = Category.group(changes, config.getCategories());
        Map<String, List<String>> sections = new LinkedHashMap<>();
        if (!cves.isEmpty() && !groups.containsKey(config.getCveCategory()))
            sections.put(config.getCveCategory(), new ArrayList<>());
        groups.keySet().forEach(title -> sections.put(title, new ArrayList<>()));
        cves.forEach(cve -> sections.get(config.getCveCategory()).add(cveLine.apply(cve)));
        groups.forEach((title, grouped) -> grouped.forEach(change -> sections.get(title).add(changeLine.apply(change))));
        sections.values().removeIf(List::isEmpty);
        return sections;
    }
}
