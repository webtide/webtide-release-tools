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

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;

import com.google.common.collect.Lists;

import static java.nio.charset.StandardCharsets.UTF_8;

/**
 * Writes changelog.md, the text of the GitHub release, grouped by category.
 */
public class WriteMarkdown implements WriteOutput
{
    public static String FILENAME = "changelog.md";

    @Override
    public void write(ChangeMetadata changeMetadata) throws IOException
    {
        Path markdown = changeMetadata.config().getOutputPath().resolve(FILENAME);
        try (BufferedWriter writer = Files.newBufferedWriter(markdown, UTF_8);
             PrintWriter out = new PrintWriter(writer))
        {
            List<Change> relevantChanges = changeMetadata.changelog().stream()
                .filter(Predicate.not(Change::isSkip))
                .sorted(Comparator.comparingInt(Change::getRefNumber).reversed())
                .toList();

            // Collect list of community member participation
            Set<String> community = new TreeSet<>();
            for (Change change : relevantChanges)
            {
                for (Author author : change.getAuthors())
                {
                    if (!author.committer())
                    {
                        community.add(String.format("%s (%s)", author.toNiceName(), author.name()));
                    }
                }
            }

            if (!community.isEmpty())
            {
                out.println("# Special Thanks to the following Eclipse Jetty community members");
                out.println();
                community.forEach((author) -> out.printf("* %s%n", author));
                out.println();
            }

            // changelog.md lists the newest first
            List<Change> listed = Lists.reverse(changeMetadata.listedChanges());
            changeMetadata.sections(listed, cve -> "+ " + cve.id() + " - " + cve.description(), WriteMarkdown::line)
                .forEach((title, lines) -> writeSection(out, "## " + title, lines));

            if (changeMetadata.config().isIncludeDependencyChanges())
            {
                // Write out a filtered dependabot "Bump <dep> from <oldver> to <newver>" detail
                writeSection(out, "## Dependencies", relevantChanges.stream()
                    .filter(Change::isDependency)
                    .map(new Dependencies.BumpFromToSimplifier())
                    .sorted(new Dependencies.BumpToComparator())
                    .filter(new Dependencies.BumpDistinct())
                    .map(WriteMarkdown::line)
                    .toList());
            }
        }
    }

    private static String line(Change change)
    {
        return String.format("+ #%d - %s%s", change.getRefNumber(), change.getRefTitle(), change.communitySuffix());
    }

    private void writeSection(PrintWriter out, String heading, List<String> lines)
    {
        if (lines.isEmpty())
            return;
        out.println();
        out.println(heading);
        out.println();
        lines.forEach(out::println);
    }
}
