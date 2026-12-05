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
import java.util.List;

import static java.nio.charset.StandardCharsets.UTF_8;

/**
 * Writes version-tag.txt, the message of the release git tag: the changes grouped by
 * category, lowest number first, with no version or date line.
 */
public class WriteVersionTagText implements WriteOutput
{
    public static final String FILENAME = "version-tag.txt";

    @Override
    public void write(ChangeMetadata changeMetadata) throws IOException
    {
        List<String> sections = changeMetadata.sections(changeMetadata.listedChanges(), Cve::fixLine, WriteVersionEntry::line)
            .entrySet().stream()
            .map(section -> section.getKey() + "\n" + String.join("\n", section.getValue()))
            .toList();
        Path versionTag = changeMetadata.config().getOutputPath().resolve(FILENAME);
        Files.writeString(versionTag, sections.isEmpty() ? "" : String.join("\n\n", sections) + "\n", UTF_8);
    }
}
