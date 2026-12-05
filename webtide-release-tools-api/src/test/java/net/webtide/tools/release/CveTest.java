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

public class CveTest
{
    @Test
    public void testParse()
    {
        assertEquals(new Cve("CVE-2026-1234", "Some DoS - with a dash"), Cve.parse("CVE-2026-1234 - Some DoS - with a dash"));
        assertEquals(new Cve("CVE-2026-1234", "Some DoS"), Cve.parse("CVE-2026-1234: Some DoS"));
        assertEquals(new Cve("CVE-2026-1234", "Some DoS"), Cve.parse(" - FIX: CVE-2026-1234 - Some DoS  "));
        assertEquals(new Cve("CVE-2026-12345", ""), Cve.parse("CVE-2026-12345"));
        assertNull(Cve.parse(""));
        assertNull(Cve.parse("# CVE-2026-1234 - commented out"));
        assertNull(Cve.parse(" + 13263 NPE from SslEndPoint"));
    }

    @Test
    public void testMerge()
    {
        List<Cve> explicit = List.of(new Cve("CVE-2026-9999", "explicit wins"), new Cve("CVE-2025-5000", ""));
        List<Cve> harvested = List.of(new Cve("CVE-2026-9999", "harvested"), new Cve("CVE-2025-5000", "fills the blank"), new Cve("CVE-2026-10000", "bigger number"));

        assertEquals(List.of(
            new Cve("CVE-2025-5000", "fills the blank"),
            new Cve("CVE-2026-9999", "explicit wins"),
            new Cve("CVE-2026-10000", "bigger number")
        ), Cve.merge(explicit, harvested));
    }
}
