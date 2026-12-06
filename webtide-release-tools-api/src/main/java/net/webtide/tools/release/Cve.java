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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static java.nio.charset.StandardCharsets.UTF_8;

/**
 * A CVE fixed in a release. CVEs usually have no public issue or PR (the fix is made in a
 * private repo), so the tool can't find them and they are given by hand.
 */
public record Cve(String id, String description)
{
    private static final Pattern LINE = Pattern.compile("^\\s*(-\\s*FIX:\\s*)?(CVE-\\d{4}-\\d{4,})\\s*[-:]?\\s*(.*?)\\s*$");

    /**
     * Reads "CVE-YYYY-NNNN - desc", "CVE-YYYY-NNNN: desc" or a VERSION.txt " - FIX: CVE-YYYY-NNNN - desc" line.
     * Null for anything else.
     */
    public static Cve parse(String line)
    {
        return parse(line, false);
    }

    /**
     * Reads only a VERSION.txt " - FIX: CVE-YYYY-NNNN - desc" line. Null for anything else.
     */
    public static Cve parseFixLine(String line)
    {
        return parse(line, true);
    }

    private static Cve parse(String line, boolean fixLineOnly)
    {
        if (line == null)
            return null;
        Matcher matcher = LINE.matcher(line);
        if (!matcher.matches() || (fixLineOnly && matcher.group(1) == null))
            return null;
        return new Cve(matcher.group(2), matcher.group(3));
    }

    /**
     * This CVE as one line of VERSION.txt or the tag message.
     */
    public String fixLine()
    {
        return " - FIX: " + id + " - " + description;
    }

    public static List<Cve> load(Path file) throws IOException
    {
        return Files.readAllLines(file, UTF_8).stream().map(Cve::parse).filter(Objects::nonNull).toList();
    }

    /**
     * The CVEs of this release: the ones in the CVE file first, then the FIX lines for this
     * version in the repo's VERSION.txt.
     */
    public static List<Cve> forRelease(Config config, String version) throws IOException
    {
        List<Cve> fromFile = config.getCveFile() == null ? List.of() : load(config.getCveFile());
        Path versionTxt = config.getRepoPath().resolve("VERSION.txt");
        List<Cve> written = Files.exists(versionTxt) ? VersionText.releaseCves(Files.readString(versionTxt, UTF_8), version) : List.of();
        return merge(fromFile, written);
    }

    /**
     * Merges two CVE lists, without duplicates. When both have a CVE the first list wins,
     * unless its description is empty. Sorted by year, then number.
     */
    public static List<Cve> merge(List<Cve> first, List<Cve> second)
    {
        Map<String, String> merged = new HashMap<>();
        Stream.concat(first.stream(), second.stream())
            .forEach(cve -> merged.merge(cve.id(), cve.description(), (a, b) -> a.isEmpty() ? b : a));
        return merged.entrySet().stream()
            .map(e -> new Cve(e.getKey(), e.getValue()))
            .sorted(Comparator.comparingLong((Cve cve) -> idPart(cve, 1)).thenComparingLong(cve -> idPart(cve, 2)))
            .toList();
    }

    // CVE-YYYY-NNNN: part 1 is the year, part 2 the number
    private static long idPart(Cve cve, int part)
    {
        return Long.parseLong(cve.id().split("-")[part]);
    }
}
