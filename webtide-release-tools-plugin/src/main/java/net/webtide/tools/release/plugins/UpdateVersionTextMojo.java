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

package net.webtide.tools.release.plugins;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import net.webtide.tools.release.VersionText;
import net.webtide.tools.release.WriteOutput;
import net.webtide.tools.release.WriteVersionEntry;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import static java.nio.charset.StandardCharsets.UTF_8;

/**
 * Adds the release section to VERSION.txt, and writes the tag message like the tag goal.
 * The section goes under the -SNAPSHOT line if there is one, otherwise at the top.
 * Running it again for the same version does nothing.
 */
@Mojo(name = "update-version-text", defaultPhase = LifecyclePhase.PACKAGE, threadSafe = true)
public class UpdateVersionTextMojo extends TagMojo
{

    /**
     * The VERSION.txt file to update.
     */
    @Parameter(property = "version.text.input.file", defaultValue = "./VERSION.txt")
    protected File originalVersionTextOutputFile;

    @Override
    public void execute() throws MojoExecutionException, MojoFailureException
    {
        buildConfig().getOutputTypes().add(WriteOutput.Type.VERSION_ENTRY);
        super.execute();
        try
        {
            Path versionText = originalVersionTextOutputFile.toPath();
            String entry = Files.readString(projectBuildDirectory.toPath().resolve(WriteVersionEntry.FILENAME), UTF_8);
            String bareVersion = projectVersion();
            String updated = VersionText.insertSection(Files.readString(versionText, UTF_8), entry, bareVersion);
            if (updated == null)
                getLog().info(versionText + " already has a " + bareVersion + " section, leaving it as is");
            else
                Files.writeString(versionText, updated, UTF_8);
        }
        catch (IOException e)
        {
            throw new MojoExecutionException(e);
        }
    }
}
