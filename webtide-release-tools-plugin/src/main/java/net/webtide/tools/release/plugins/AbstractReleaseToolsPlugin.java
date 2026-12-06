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
import java.nio.file.Path;
import java.nio.file.Paths;

import net.webtide.tools.release.ChangeMetadata;
import net.webtide.tools.release.ChangelogTool;
import net.webtide.tools.release.Config;
import net.webtide.tools.release.FS;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.Parameter;

public abstract class AbstractReleaseToolsPlugin extends AbstractMojo
{

    /**
     * The maven project version.
     */
    @Parameter(property = "webtide.release.tools.version.section", defaultValue = "${project.version}", required = true)
    protected String version;
    @Parameter(required = true)
    private Path configFile;
    @Parameter(readonly = true, defaultValue = "${project.build.directory}")
    protected File projectBuildDirectory;
    @Parameter(property = "webtide.release.tools.refVersionCurrent")
    private String refVersionCurrent;
    @Parameter(property = "webtide.release.tools.tagVersionPrior")
    private String tagVersionPrior;
    private Config config;

    @Parameter(property = "webtide.release.tools.gitCacheDir") // , defaultValue = "${project.build.directory}/gitCacheDir")
    private File gitCacheDir;

    @Parameter(property = "webtide.release.tools.releaseVersion", defaultValue = "${project.version}")
    protected String releaseVersion;

    /**
     * Optional file listing the CVEs fixed in this release, one "CVE-YYYY-NNNN - description" per line.
     * The " - FIX: CVE-..." lines waiting at the top of VERSION.txt are read too.
     */
    @Parameter(property = "webtide.release.tools.cveFile")
    private File cveFile;

    /**
     * The release version as VERSION.txt writes it (no tag prefix). The current tag comes first
     * when given: releaseVersion defaults to the pom version, and that is already the next
     * -SNAPSHOT by the time gh-release runs.
     */
    protected String projectVersion() throws MojoExecutionException
    {
        Config config = buildConfig();
        String ref = config.bareVersion(config.getRefVersionCurrent());
        // the current ref only gives the version when it is a release tag, not a branch, HEAD or a sha
        return ref != null && ref.matches("\\d+\\.\\d+\\.\\d+.*") ? ref : config.bareVersion(releaseVersion);
    }

    public void doExecute() throws MojoExecutionException
    {
        Config config = buildConfig();

        try (ChangelogTool tool = new ChangelogTool(config))
        {
            tool.discoverChanges();

            System.out.printf("Found %,d commit entries%n", tool.getCommits().size());
            System.out.printf("Found %,d issue/pr references%n", tool.getIssues().size());
            System.out.printf("Found %,d changes%n", tool.getChangelog().size());

            FS.ensureDirectoryExists(config.getOutputPath());

            tool.save(ChangeMetadata.of(config, tool, projectVersion()));
        }
        catch (Exception e)
        {
            throw new MojoExecutionException("Failed to tag changelog", e);
        }
    }

    protected Config buildConfig() throws MojoExecutionException
    {
        if (this.config == null)
        {
            try
            {
                this.config = Config.loadConfig(configFile);
                this.config.setOutputPath(projectBuildDirectory.toPath());
                this.config.setRefVersionCurrent(refVersionCurrent);
                this.config.setTagVersionPrior(tagVersionPrior);
                this.config.setRepoPath(Paths.get("./"));
                if(gitCacheDir != null) {
                    this.config.setGitCacheDir(gitCacheDir.toPath());
                }
                if (cveFile != null)
                    this.config.setCveFile(cveFile.toPath());
            }
            catch (IOException e)
            {
                throw new MojoExecutionException(e.getMessage(), e);
            }
        }
        return config;
    }
}
