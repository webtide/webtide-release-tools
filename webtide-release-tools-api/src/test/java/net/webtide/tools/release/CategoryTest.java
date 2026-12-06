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

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class CategoryTest
{
    @Test
    public void testFirstMatchWinsAndCatchAll()
    {
        Change securityBug = change(1, "Bug", "SECURITY");
        Change bug = change(2, "bug");
        Change other = change(3, "question");

        Map<String, List<Change>> groups = Category.group(List.of(securityBug, bug, other), Category.DEFAULTS);

        assertEquals(List.of("Security", "Breaking changes", "New features and improvements", "Bug fixes", "Changes"), List.copyOf(groups.keySet()));
        assertEquals(List.of(securityBug), groups.get("Security"));
        assertEquals(List.of(bug), groups.get("Bug fixes"));
        assertEquals(List.of(other), groups.get("Changes"));
    }

    @Test
    public void testCatchAllNotLast()
    {
        List<Category> categories = List.of(new Category("Other", List.of()), new Category("Bugs", List.of("bug")));
        Map<String, List<Change>> groups = Category.group(List.of(change(1, "bug")), categories);
        assertEquals(1, groups.get("Bugs").size());
        assertEquals(0, groups.get("Other").size());
    }

    @Test
    public void testSectionsPutCves()
    {
        Config config = new Config();
        Change bug = change(2, "bug");
        List<Cve> cves = List.of(new Cve("CVE-2026-1234", "Some DoS"));

        // the CVE category is in the config: CVEs go first in it, empty sections are dropped
        Map<String, List<String>> sections = new ChangeMetadata(config, "12.0.41", "date", new Changelog(), cves)
            .sections(List.of(bug), Cve::fixLine, WriteVersionEntry::line);
        assertEquals(List.of("Security", "Bug fixes"), List.copyOf(sections.keySet()));
        assertEquals(List.of(" - FIX: CVE-2026-1234 - Some DoS"), sections.get("Security"));
        assertEquals(List.of(" + 2 Change 2"), sections.get("Bug fixes"));

        // the CVE category is not in the config: it is added first
        config.setCategories(List.of(new Category("Changes", List.of())));
        sections = new ChangeMetadata(config, "12.0.41", "date", new Changelog(), cves)
            .sections(List.of(bug), Cve::fixLine, WriteVersionEntry::line);
        assertEquals(List.of("Security", "Changes"), List.copyOf(sections.keySet()));
    }

    private static Change change(int num, String... labels)
    {
        ChangeIssue issue = new ChangeIssue(num);
        issue.setTitle("Change " + num);
        issue.addLabels(List.of(labels));
        Change change = new Change(num);
        change.addIssue(issue);
        change.normalize(IssueType.ISSUE, Set.of());
        return change;
    }
}
