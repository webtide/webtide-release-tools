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
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A section of the changelog. A change goes in the first category that has one of its labels.
 * A category with no labels takes whatever is left.
 */
public record Category(String title, List<String> labels)
{
    public static final List<Category> DEFAULTS = List.of(
        new Category("Security", List.of("security", "security vulnerability")),
        new Category("Breaking changes", List.of("breaking", "removed")),
        new Category("New features and improvements", List.of("enhancement", "feature", "rfe", "improvement", "major-enhancement", "major-rfe")),
        new Category("Bug fixes", List.of("bug", "fix", "bugfix", "regression", "major-bug")),
        new Category("Changes", List.of())
    );

    public boolean isCatchAll()
    {
        return labels == null || labels.isEmpty();
    }

    /**
     * Group changes by category title. Categories and changes keep their order.
     */
    public static Map<String, List<Change>> group(Collection<Change> changes, List<Category> categories)
    {
        Map<String, List<Change>> groups = new LinkedHashMap<>();
        categories.forEach(c -> groups.put(c.title(), new ArrayList<>()));

        Category catchAll = categories.stream().filter(Category::isCatchAll).findFirst().orElse(null);
        for (Change change : changes)
        {
            Category target = categories.stream()
                .filter(c -> !c.isCatchAll() && c.labels().stream().anyMatch(change::hasLabel))
                .findFirst()
                .orElse(catchAll);
            if (target != null)
                groups.get(target.title()).add(change);
        }
        return groups;
    }
}
