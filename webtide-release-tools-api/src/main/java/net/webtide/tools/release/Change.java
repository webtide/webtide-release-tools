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

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Represents a change detected within the issues/pull-requests/commits
 */
public class Change
{
    private final int number;
    private final Set<Author> authors = new HashSet<>();
    private Set<RefTitle> commits;
    private Set<NumTitle> issues;
    private Set<NumTitle> pullRequests;
    private boolean skip = false;
    private int refNumber;
    private IssueType refType = IssueType.UNKNOWN;
    private Set<Integer> refsAssociated;
    private String refTitle;
    private Set<String> labels = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    public Change(int number)
    {
        this.number = number;
    }

    public boolean isDependency()
    {
        return hasLabel("dependencies");
    }

    /**
     * The community authors as " (@a, @b)", or "" if only committers worked on it.
     */
    public String communitySuffix()
    {
        List<String> names = authors.stream()
            .filter(Predicate.not(Author::committer))
            .map(Author::toNiceName)
            .distinct()
            .sorted()
            .toList();
        return names.isEmpty() ? "" : " (" + String.join(", ", names) + ")";
    }

    private static String cleanupTitle(String rawTitle)
    {
        String title = rawTitle;

        title = title.replaceAll("Issue #?[0-9]{3,5}", "");
        title = title.replaceAll("Close[sd] #?[0-9]{3,5}", "");
        title = title.replaceAll("Fixe[sd] #?[0-9]{3,5}", "");
        title = title.replaceAll("Fix #?[0-9]{3,5}", "");
        title = title.replaceAll("Resolve[sd] #?[0-9]{3,5}", "");
        title = title.replaceAll("^\\s*[.:-]*", "");
        title = title.replaceAll("^\\s*", "");

        return title;
    }

    public void addAuthor(Author author)
    {
        if (author.github() == null)
            return;
        this.authors.add(author);
    }

    public void addCommit(ChangeCommit commit)
    {
        if (this.commits == null)
            this.commits = new HashSet<>();

        this.commits.add(new RefTitle(commit.getSha(), commit.getTitle(), commit.getSkipSet()));
    }

    public void addIssue(ChangeIssue issue)
    {
        if (this.issues == null)
            this.issues = new HashSet<>();

        this.issues.add(new NumTitle(issue.getNum(), issue.getTitle(), issue.getSkipSet()));
        this.labels.addAll(issue.getLabels());
    }

    public void addPullRequest(ChangeIssue pr)
    {
        if (this.pullRequests == null)
            this.pullRequests = new HashSet<>();
        this.pullRequests.add(new NumTitle(pr.getNum(), pr.getTitle(), pr.getSkipSet()));
        this.labels.addAll(pr.getLabels());
    }

    public Set<Author> getAuthors()
    {
        return authors;
    }

    public Set<RefTitle> getCommits()
    {
        return commits;
    }

    public Set<NumTitle> getIssues()
    {
        return issues;
    }

    public int getNumber()
    {
        return number;
    }

    public Set<NumTitle> getPullRequests()
    {
        return pullRequests;
    }

    public int getRefNumber()
    {
        return refNumber;
    }

    public String getRefTitle()
    {
        return refTitle;
    }

    public void setRefTitle(String title)
    {
        this.refTitle = title;
    }

    public IssueType getRefType()
    {
        return refType;
    }

    public Set<Integer> getRefsAssociated()
    {
        return refsAssociated;
    }

    public boolean hasIssues()
    {
        return (issues != null) && (!issues.isEmpty());
    }

    public boolean hasLabel(String labelName)
    {
        return labels.contains(labelName);
    }

    public boolean hasPRs()
    {
        return (pullRequests != null) && (!pullRequests.isEmpty());
    }

    public boolean isSkip()
    {
        return skip;
    }

    /**
     * Pick the issue or PR this change is listed under.
     *
     * @param titlePriority issues first or PRs first
     * @param declaredRefs issues a commit or PR says it fixes (Fixes #N). They win over issues
     * that are only mentioned. After that the lowest number wins, so the pick never changes.
     */
    public void normalize(IssueType titlePriority, Set<Integer> declaredRefs)
    {
        if (hasIssues())
        {
            if (hasPRs())
            {
                // Mixed approach
                if (titlePriority == IssueType.PULL_REQUEST)
                {
                    // Mixed: PR First approach
                    if (!normalizeRefByPR(true))
                    {
                        if (!normalizeRefByIssue(declaredRefs))
                        {
                            skip = true;
                        }
                    }
                }
                else if (titlePriority == IssueType.ISSUE)
                {
                    // Mixed: Issue First approach
                    if (!normalizeRefByIssue(declaredRefs))
                    {
                        if (!normalizeRefByPR(true))
                        {
                            skip = true;
                        }
                    }
                }
            }
            else
            {
                // Issue Unique approach
                if (!normalizeRefByIssue(declaredRefs))
                    skip = true;
            }
        }
        else
        {
            if (hasPRs())
            {
                // PR Unique approach
                if (!normalizeRefByPR(false))
                    skip = true;
            }
            else
            {
                // No issues or prs, ignore this one.
                skip = true;
            }
        }
    }

    @Override
    public String toString()
    {
        return "Change{" +
            "number=" + number +
            ", authors=" + authors +
            ", pullRequests=" + pullRequests +
            ", issues=" + issues +
            ", skip=" + skip +
            ", refTitle='" + refTitle + '\'' +
            ", labels=" + labels +
            '}';
    }

    private boolean normalizeRefByIssue(Set<Integer> declaredRefs)
    {
        Optional<NumTitle> ref = issues.stream()
            .filter(Predicate.not(NumTitle::isSkipped))
            .min(Comparator.comparing((NumTitle issue) -> !declaredRefs.contains(issue.getNumber()))
                .thenComparingInt(NumTitle::getNumber));
        if (ref.isPresent())
        {
            NumTitle issue = ref.get();
            this.refNumber = issue.getNumber();
            this.refType = IssueType.ISSUE;
            this.refsAssociated = null;
            setRefTitle(cleanupTitle(issue.getTitle()));
            return true;
        }
        else
        {
            // Didn't find a relevant PR
            return false;
        }
    }

    private boolean normalizeRefByPR(boolean associateIssues)
    {
        Optional<NumTitle> ref = pullRequests.stream()
            .filter(Predicate.not(NumTitle::isSkipped))
            .min(Comparator.comparingInt(NumTitle::getNumber));
        if (ref.isPresent())
        {
            NumTitle pr = ref.get();
            this.refNumber = pr.getNumber();
            this.refType = IssueType.PULL_REQUEST;
            if (associateIssues && (issues != null))
            {
                this.refsAssociated = issues.stream()
                    .filter(Predicate.not(NumTitle::isSkipped))
                    .map(NumTitle::getNumber)
                    .collect(Collectors.toSet());
            }
            else
            {
                this.refsAssociated = null;
            }
            setRefTitle(cleanupTitle(pr.getTitle()));
            return true;
        }
        else
        {
            // Didn't find a relevant PR
            return false;
        }
    }

    public static class RefTitle
    {
        private final String id;
        private final String title;
        private final Set<Skip> skips;

        public RefTitle(String id, String title, Set<Skip> skips)
        {
            this.id = id;
            this.title = title;
            this.skips = skips;
        }

        @Override
        public boolean equals(Object o)
        {
            if (this == o)
                return true;
            if (o == null || getClass() != o.getClass())
                return false;
            RefTitle refTitle = (RefTitle)o;
            return Objects.equals(id, refTitle.id);
        }

        public String getId()
        {
            return id;
        }

        public Set<Skip> getSkips()
        {
            return skips;
        }

        public String getTitle()
        {
            return title;
        }

        @Override
        public int hashCode()
        {
            return Objects.hash(id);
        }

        public boolean isSkipped()
        {
            if (skips == null)
                return false;
            return !skips.isEmpty();
        }
    }

    public static class NumTitle
    {
        private final int number;
        private final String title;
        private final Set<Skip> skips;

        public NumTitle(int number, String title, Set<Skip> skips)
        {
            this.number = number;
            this.title = title;
            this.skips = skips;
        }

        @Override
        public boolean equals(Object o)
        {
            if (this == o)
                return true;
            if (o == null || getClass() != o.getClass())
                return false;
            NumTitle numTitle = (NumTitle)o;
            return number == numTitle.number;
        }

        public int getNumber()
        {
            return number;
        }

        public Set<Skip> getSkips()
        {
            return skips;
        }

        public String getTitle()
        {
            return title;
        }

        @Override
        public int hashCode()
        {
            return Objects.hash(number);
        }

        public boolean isSkipped()
        {
            if (skips == null)
                return false;
            return !skips.isEmpty();
        }
    }
}
