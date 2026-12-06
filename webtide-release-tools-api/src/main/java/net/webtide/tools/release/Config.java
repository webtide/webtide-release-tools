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

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.google.common.base.Strings;
import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.webtide.tools.github.gson.ISO8601TypeAdapter;
import net.webtide.tools.github.gson.PathTypeAdapter;

public class Config
{
    // Local path to git repo
    protected Path repoPath;
    // github org/user name to github repo
    protected String githubRepoOwner;
    // github repo name
    protected String githubRepoName;
    // local persistent cache directory for git actions
    protected Path gitCacheDir;
    // git branch name to generate changelog for
    protected String branch;
    // tag of prior version
    protected String tagVersionPrior;
    // tag of current version (the one we are generating the changelog for)
    protected String refVersionCurrent;
    // list of labels (on issues and prs) to exclude from changelog
    protected List<String> labelExclusions = new ArrayList<>();
    // list of regex strings to apply to commit paths to exclude from changelog
    // if resulting commit has no paths left after exclusion, that commit is excluded.
    protected List<String> commitPathRegexExclusions = new ArrayList<>();
    // list of regex strings to apply for branch exclusions.
    // if commit belongs to matching exclusion, then that commit is excluded from changelog
    protected List<String> branchRegexExclusions = new ArrayList<>();
    // include the list of dependency changes in the output
    protected boolean includeDependencyChanges = false;
    // output path to generate changelog details
    protected Path outputPath;
    // output types, a set because the config file and the goal can ask for the same one
    protected Set<WriteOutput.Type> outputTypes = new LinkedHashSet<>();
    // release tag prefix, used to find the previous release tag when none is given
    protected String releaseTagPrefix = "jetty-";
    // bot accounts (GitHub login or name), their commits are skipped
    protected List<String> botAuthors = new ArrayList<>(List.of("dependabot[bot]", "dependabot-preview[bot]", "github-actions[bot]"));
    // sections of changelog.md and the tag message, in order: the first label match wins, a section with no labels takes the rest
    protected List<Category> categories = new ArrayList<>(Category.DEFAULTS);
    // the section CVEs go in
    protected String cveCategory = "Security";
    // optional file listing the CVEs fixed in this release, one "CVE-YYYY-NNNN - description" per line
    protected Path cveFile;

    public static Config loadConfig(Path path) throws IOException
    {
        Gson gson = new GsonBuilder()
            .registerTypeAdapter(ZonedDateTime.class, new ISO8601TypeAdapter())
            .registerTypeAdapter(Path.class, new PathTypeAdapter())
            .setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
            .create();

        try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8))
        {
            return gson.fromJson(reader, Config.class);
        }
    }

    public static Config parseArgs(Args args) throws IOException
    {
        Config config = null;

        // load default configuration from file
        String configFile = args.getOptional("config_file");
        if (!Strings.isNullOrEmpty(configFile))
        {
            config = loadConfig(Paths.get(configFile));
        }
        else
        {
            Path changelogDefaultJson = Paths.get("changelog-tool.json");
            if (!Files.exists(changelogDefaultJson))
                throw new IllegalArgumentException("Unable to configure: Either specify a `--config_file=<file>` or have a `changelog-tool.json` present in the CWD");
            config = loadConfig(changelogDefaultJson);
        }

        if (config == null)
        {
            config = new Config();
        }

        if (config.getOutputPath() == null)
        {
            config.setOutputPath(Paths.get(System.getProperty("user.dir")));
        }

        // overlay with arguments from command line
        config.setGitCacheDir(args.getPath("git_cache_path", config.getGitCacheDir()));
        config.setRepoPath(args.getPath("repo_path", config.getRepoPath()));
        config.setGithubRepoName(args.getOrDefault("github_repo_name", config.getGithubRepoName()));
        config.setGithubRepoOwner(args.getOrDefault("github_repo_owner", config.getGithubRepoOwner()));
        config.setBranch(args.getOrDefault("branch", config.getBranch()));
        config.setTagVersionPrior(args.getOrDefault("tag_version_prior", config.getTagVersionPrior()));
        config.setRefVersionCurrent(args.getOrDefault("ref_version_current", config.getRefVersionCurrent()));
        config.setOutputPath(args.getPath("output_path", config.getOutputPath()));
        config.setIncludeDependencyChanges(args.getBoolean("includeDependencyChanges", false));
        config.setCveFile(args.getPath("cve_file", config.getCveFile()));

        return config;
    }

    public String getBranch()
    {
        return branch;
    }

    public void setBranch(String branch)
    {
        this.branch = branch;
    }

    public List<String> getBranchRegexExclusions()
    {
        return branchRegexExclusions;
    }

    public void setBranchRegexExclusions(List<String> branchRegexExclusions)
    {
        this.branchRegexExclusions = branchRegexExclusions;
    }

    public List<String> getCommitPathRegexExclusions()
    {
        return commitPathRegexExclusions;
    }

    public void setCommitPathRegexExclusions(List<String> commitPathRegexExclusions)
    {
        this.commitPathRegexExclusions = commitPathRegexExclusions;
    }

    public Path getGitCacheDir()
    {
        return gitCacheDir;
    }

    public void setGitCacheDir(Path gitCacheDir)
    {
        this.gitCacheDir = gitCacheDir;
    }

    public String getGithubRepoName()
    {
        return githubRepoName;
    }

    public void setGithubRepoName(String githubRepoName)
    {
        this.githubRepoName = githubRepoName;
    }

    public String getGithubRepoOwner()
    {
        return githubRepoOwner;
    }

    public void setGithubRepoOwner(String githubRepoOwner)
    {
        this.githubRepoOwner = githubRepoOwner;
    }

    public List<String> getLabelExclusions()
    {
        return labelExclusions;
    }

    public void setLabelExclusions(List<String> labelExclusions)
    {
        this.labelExclusions = labelExclusions;
    }

    public Path getOutputPath()
    {
        return outputPath;
    }

    public void setOutputPath(Path outputPath)
    {
        this.outputPath = outputPath;
    }

    public Set<WriteOutput.Type> getOutputTypes()
    {
        return outputTypes;
    }

    public void setOutputTypes(Set<WriteOutput.Type> outputTypes)
    {
        this.outputTypes = outputTypes;
    }

    public String getRefVersionCurrent()
    {
        return refVersionCurrent;
    }

    public void setRefVersionCurrent(String refVersionCurrent)
    {
        this.refVersionCurrent = refVersionCurrent;
    }

    public Path getRepoPath()
    {
        return repoPath;
    }

    public void setRepoPath(Path repoPath)
    {
        this.repoPath = repoPath;
    }

    public String getTagVersionPrior()
    {
        return tagVersionPrior;
    }

    public void setTagVersionPrior(String tagVersionPrior)
    {
        this.tagVersionPrior = tagVersionPrior;
    }

    public boolean isIncludeDependencyChanges()
    {
        return includeDependencyChanges;
    }

    public void setIncludeDependencyChanges(boolean includeDependencyChanges)
    {
        this.includeDependencyChanges = includeDependencyChanges;
    }

    public String getReleaseTagPrefix()
    {
        return releaseTagPrefix;
    }

    /**
     * The version as VERSION.txt writes it: jetty-12.0.40 and refs/tags/jetty-12.0.40 become 12.0.40.
     */
    public String bareVersion(String version)
    {
        if (version != null)
            version = version.replaceFirst("^refs/tags/", "");
        if (version != null && releaseTagPrefix != null && version.startsWith(releaseTagPrefix))
            return version.substring(releaseTagPrefix.length());
        return version;
    }

    public void setReleaseTagPrefix(String releaseTagPrefix)
    {
        this.releaseTagPrefix = releaseTagPrefix;
    }

    public List<String> getBotAuthors()
    {
        return botAuthors;
    }

    public void setBotAuthors(List<String> botAuthors)
    {
        this.botAuthors = botAuthors;
    }

    public List<Category> getCategories()
    {
        return categories;
    }

    public void setCategories(List<Category> categories)
    {
        this.categories = categories;
    }

    public String getCveCategory()
    {
        return cveCategory;
    }

    public void setCveCategory(String cveCategory)
    {
        this.cveCategory = cveCategory;
    }

    public Path getCveFile()
    {
        return cveFile;
    }

    public void setCveFile(Path cveFile)
    {
        this.cveFile = cveFile;
    }
}
