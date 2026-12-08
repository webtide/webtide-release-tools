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

import static java.nio.charset.StandardCharsets.UTF_8;

/**
 * Writes version-entry.txt, the section that goes into VERSION.txt: a "version - date" line,
 * the CVE FIX lines, then all changes, lowest number first.
 */
public class WriteVersionEntry implements WriteOutput
{
    public static final String FILENAME = "version-entry.txt";

    /**
     * A change as one line of VERSION.txt or the tag message.
     */
    static String line(Change change)
    {
        return String.format(" + %d %s%s", change.getRefNumber(), change.getRefTitle(), change.communitySuffix());
    }

    @Override
    public void write(ChangeMetadata changeMetadata) throws IOException
    {
        StringBuilder out = new StringBuilder();
        out.append(changeMetadata.projectVersion()).append(" - ").append(changeMetadata.date()).append('\n');
        changeMetadata.cves().forEach(cve -> out.append(cve.fixLine()).append('\n'));
        changeMetadata.listedChanges().forEach(change -> out.append(line(change)).append('\n'));
        Path entry = changeMetadata.config().getOutputPath().resolve(FILENAME);
        Files.writeString(entry, out.toString(), UTF_8);
    }
}
