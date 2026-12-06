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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.eclipse.jetty.toolchain.test.MavenTestingUtils;
import org.hamcrest.MatcherAssert;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class ChangeTest
{
    @Test
    public void testSortDependencyChanges() throws IOException
    {
        List<Change> changes = loadSimpleChangeList(MavenTestingUtils.getTestResourcePathFile("dep-changes-unsorted.txt"));

        List<String> actual = changes.stream()
            .map(new Dependencies.BumpFromToSimplifier())
            .sorted(new Dependencies.BumpToComparator())
            .filter(new Dependencies.BumpDistinct())
            .map((change) -> String.format("* #%d - %s", change.getRefNumber(), change.getRefTitle()))
            .collect(Collectors.toList());

        List<String> expected = Files.lines(MavenTestingUtils.getTestResourcePathFile("dep-changes-sorted.txt"), StandardCharsets.UTF_8)
            .collect(Collectors.toList());

        MatcherAssert.assertThat("Sorted Dependency Bumps", actual, contains(expected.toArray()));
    }

    private List<Change> loadSimpleChangeList(Path testResource) throws IOException
    {
        Pattern pat = Pattern.compile("^. #([0-9]{4,}) - (.*)$");

        return Files.lines(testResource, StandardCharsets.UTF_8)
            .map((line) ->
            {
                Matcher matcher = pat.matcher(line);
                if (matcher.matches())
                {
                    int num = Integer.parseInt(matcher.group(1));
                    String text = matcher.group(2);
                    Change change = new Change(num);
                    ChangeIssue pr = new ChangeIssue(num);
                    pr.setTitle(text);
                    change.addPullRequest(pr);
                    change.normalize(IssueType.ISSUE, Set.of());
                    return change;
                }
                return new Change(0);
            })
            .collect(Collectors.toList());
    }

    @Test
    public void testNormalizePrefersDeclaredIssue()
    {
        Change change = new Change(0);
        change.addIssue(issue(100, "Old issue only mentioned"));
        change.addIssue(issue(13280, "Second fixed issue"));
        change.addIssue(issue(13263, "First fixed issue"));
        change.addPullRequest(issue(13265, "The PR"));

        change.normalize(IssueType.ISSUE, Set.of(13263, 13280));
        assertEquals(13263, change.getRefNumber());
        assertEquals("First fixed issue", change.getRefTitle());

        // no fixed issue given: the lowest number wins
        change.normalize(IssueType.ISSUE, Set.of());
        assertEquals(100, change.getRefNumber());

        // PRs first: the lowest PR number wins
        change.addPullRequest(issue(13264, "Earlier PR"));
        change.normalize(IssueType.PULL_REQUEST, Set.of());
        assertEquals(13264, change.getRefNumber());
    }

    @Test
    public void testCommunitySuffix()
    {
        Change change = new Change(0);
        assertEquals("", change.communitySuffix());
        change.addAuthor(new Author("Greg").github("gregw").committer(true));
        assertEquals("", change.communitySuffix());
        change.addAuthor(new Author("Zed").github("zed").committer(false));
        change.addAuthor(new Author("Amy").github("amy").committer(false));
        assertEquals(" (@amy, @zed)", change.communitySuffix());
    }

    private static ChangeIssue issue(int num, String title)
    {
        ChangeIssue issue = new ChangeIssue(num);
        issue.setTitle(title);
        return issue;
    }
}
