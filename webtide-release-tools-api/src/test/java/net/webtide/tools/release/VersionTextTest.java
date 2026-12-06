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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

public class VersionTextTest
{
    private static final String ENTRY = """
        12.0.41 - 02 December 2026
         - FIX: CVE-2026-1234 - Some DoS
         + 15900 Fix something
        """;

    @Test
    public void testInsertAtTop()
    {
        String content = """
            12.0.40 - 02 October 2026
             + 15368 Older change
            """;
        assertEquals("""
            12.0.41 - 02 December 2026
             - FIX: CVE-2026-1234 - Some DoS
             + 15900 Fix something

            12.0.40 - 02 October 2026
             + 15368 Older change
            """, VersionText.insertSection(content, ENTRY, "12.0.41"));
    }

    @Test
    public void testInsertUnderSnapshotFoldsPendingCves()
    {
        String content = """
            jetty-12.0.42-SNAPSHOT

             - FIX: CVE-2026-1234 - Some DoS
            some pending note

            12.0.40 - 02 October 2026
             + 15368 Older change
            """;
        assertEquals("""
            jetty-12.0.42-SNAPSHOT

            12.0.41 - 02 December 2026
             - FIX: CVE-2026-1234 - Some DoS
             + 15900 Fix something

            some pending note

            12.0.40 - 02 October 2026
             + 15368 Older change
            """, VersionText.insertSection(content, ENTRY, "12.0.41"));
    }

    @Test
    public void testInsertTwiceDoesNothing()
    {
        String once = VersionText.insertSection("12.0.40 - 02 October 2026\n", ENTRY, "12.0.41");
        assertNull(VersionText.insertSection(once, ENTRY, "12.0.41"));
    }

    @Test
    public void testSnapshotTextInOldSectionIsIgnored()
    {
        String content = """
            12.0.40 - 02 October 2026
             + 15368 Upgrade to foo-1.0-SNAPSHOT
            """;
        assertEquals(ENTRY + "\n" + content, VersionText.insertSection(content, ENTRY, "12.0.41"));
    }

    @Test
    public void testReleaseCves()
    {
        String content = """
             - FIX: CVE-2026-0001 - Pending

            12.0.41 - 02 December 2026
             - FIX: CVE-2026-0002 - Already folded

            12.0.40 - 02 October 2026
             - FIX: CVE-2025-0003 - Older release
            """;
        // 12.0.41 has its section, so the waiting line is for the next release
        assertEquals(List.of(new Cve("CVE-2026-0002", "Already folded")), VersionText.releaseCves(content, "12.0.41"));
        assertEquals(List.of(new Cve("CVE-2026-0001", "Pending")), VersionText.releaseCves(content, "12.0.42"));
    }

    @Test
    public void testSnapshotOfReleasedVersionIsReplaced()
    {
        // what release-jetty.sh has when it runs update-version-text
        String content = """
            jetty-12.0.41-SNAPSHOT

             - FIX: CVE-2026-1234 - Some DoS
             - FIX: CVE-2026-9999 - Not in the entry

            12.0.40 - 02 October 2026
             + 15368 Older change
            """;
        assertEquals("""
            12.0.41 - 02 December 2026
             - FIX: CVE-2026-1234 - Some DoS
             + 15900 Fix something

             - FIX: CVE-2026-9999 - Not in the entry

            12.0.40 - 02 October 2026
             + 15368 Older change
            """, VersionText.insertSection(content, ENTRY, "12.0.41"));
    }

    @Test
    public void testOlderJettyPrefixedHeaders()
    {
        // 10.0.x and 11.0.x only have headers like these
        String content = """
            jetty-12.0.41-SNAPSHOT

            jetty-12.0.40 - 02 October 2026
             - FIX: CVE-2025-0003 - Older release
             + 15368 Older change

            jetty-12.0.39 - 01 September 2026
             + 15000 Even older
            """;
        String updated = VersionText.insertSection(content, ENTRY, "12.0.41");
        assertEquals(ENTRY + "\n" + content.substring(content.indexOf("jetty-12.0.40")), updated);
        assertEquals(List.of(), VersionText.releaseCves(content, "12.0.41"));
        assertEquals(List.of(new Cve("CVE-2025-0003", "Older release")), VersionText.releaseCves(content, "12.0.40"));

        String prefixed = content.replace("jetty-12.0.41-SNAPSHOT", "jetty-12.0.41 - 02 December 2026");
        assertNull(VersionText.insertSection(prefixed, ENTRY, "12.0.41"));
    }
}
