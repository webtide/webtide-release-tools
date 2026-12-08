# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

Tools that build the release notes for Eclipse Jetty (`jetty/jetty.project`) from the commits, issues and PRs between two
release tags. jetty.project uses the Maven plugin from `build/scripts/release-jetty.sh`:

1. `mvn -N -Pupdate-version generate-resources` runs `update-version-text` then `tag`. The new section goes into
   VERSION.txt and the tag message into `target/version-tag.txt`.
2. `git tag --file=target/version-tag.txt`.
3. At the very end, when the pom is already on the next `-SNAPSHOT`, `gh-release` writes `target/changelog.md` for the
   GitHub release. It is given the tag with `-Dwebtide.release.tools.refVersionCurrent=<tag>`.

There is a separate Python copy of this tool in `webtide/claude-plugins` (`plugins/jetty-release-notes`). The two are not
kept in sync: change only this repo.

## Commands

```bash
./mvnw clean install                                    # build and test everything (what CI runs, on Java 17 and 21)
./mvnw -pl webtide-release-tools-api -am test -Dtest=VersionTextTest -Dsurefire.failIfNoSpecifiedTests=false
./mvnw -pl webtide-release-tools-api -am install -DskipTests   # only rebuild the CLI jar
```

- `verify` runs `license-maven-plugin` in strict mode. Every `.java` file must start with the `header-template.txt`
  header as `//` comments (copy it from any source file), or the build fails.
- Some tests in `webtide-github-api` call the real GitHub API. The token comes from `GITHUB_TOKEN` or `GITHUB_OAUTH`,
  else from `~/.github` (or `~/.github/oauth`) with a line `oauth=<token>`. GraphQL calls always need a token.
- The plugin module has invoker ITs in `webtide-release-tools-plugin/src/it/`. `install` runs them, `-Dinvoker.skip`
  skips them. Each one makes a tiny git repo in `setup.groovy` and checks the output in `verify.groovy`. Put both tags
  on the same commit so the range is empty and GitHub is never called.

Run the CLI (the shaded `-hybrid` jar, main class `net.webtide.tools.release.Main`, arguments as `--key=value`):

```bash
cd webtide-release-tools-api
java -jar target/webtide-release-tools-api-1.2-SNAPSHOT-hybrid.jar \
  --config_file=configs/config-12.0.x.json --repo_path=/path/to/jetty.project \
  --tag_version_prior=jetty-12.0.39 --ref_version_current=jetty-12.0.40 \
  --output_path=logs/12.0.40 [--git_cache_path=DIR] [--cve_file=FILE] [--includeDependencyChanges=true]
```

You can leave out `--tag_version_prior`. The tool then takes the newest `jetty-<line>.<patch>` tag (the line comes from
the config `branch`) whose commit is older than the current one. It goes by commit time, not git history: releases are
merged back as squashed PRs, so a release tag is usually not in the history of the next release.

When no current ref is given, the tool uses the head of the local `branch`. JGit can't see that branch from a linked
`git worktree`, so run the plugin in a normal checkout or clone.

## Modules

- `webtide-github-api`: a small GitHub REST and GraphQL client (`GitHubApi`) built on `java.net.http` and Gson.
  Responses are cached (`MemoryCache` by default, `PersistentCache` when a git cache dir is given), by request path for
  REST and by a hash of the query for GraphQL. GraphQL queries are templates in `src/main/resources/graphql-templates/`
  with `@KEY@` placeholders.
- `webtide-release-tools-api`: the changelog engine (`ChangelogTool`), the config, the output writers and the CLI.
- `webtide-release-tools-plugin`: the Maven goals `gh-release`, `tag` and `update-version-text` (which extends
  `TagMojo`), all built on `AbstractReleaseToolsPlugin.doExecute()`.

## How the engine works (`ChangelogTool.discoverChanges`)

1. JGit's `git log <prior>..<current>` gives the commits of the range. For each commit the tool finds the author (from
   `authors.json` by email, else the GitHub login), the issue numbers in the message (`IssueScanner`), the changed
   files, the branches that contain it, and its PRs.
2. Then it loops until nothing is left to look up. Issues and PRs found in commits are fetched from GitHub. They bring in
   more commits (PR commits, issue events), more issues (any `#N` in a title, but only a closing keyword like
   `fixes #N` in a body, see `IssueScanner`) and the issues a PR closes (GraphQL `closingIssuesReferences`, same repo
   only). So commits from outside the range end up in the maps too.
   `rangeCommits` holds the ones really in the range.
3. Commits and issues collect `Skip` reasons: merge commit, only excluded files, branch of an older line, bot author,
   excluded label, PR not merged or on the wrong base branch, and so on. `resolveRelevancy` drops issues that have no
   commit left, but keeps an issue closed by a PR that is kept.
4. `resolveChanges` groups linked issues, PRs and commits into `Change`s. `Change.normalize` picks the number and title
   a change is listed under: an issue before a PR, then the issues an in-range commit or PR says it fixes, then the
   lowest number.

The slow parts are cached outside the repo: GitHub responses in the git cache dir, and the branches and files of each
commit in `~/.cache/git-changelog/<repo-dir>/commits.json` (`ChangelogCache`). A second run over the same range takes
seconds.

## Outputs (`WriteOutput.Type`, picked by config `output_types` or by the goal)

- `MARKDOWN` → `changelog.md`: the GitHub release text. "Special Thanks" for community authors, then one `##` section
  per category.
- `VERSION_TXT` → `version-tag.txt`: the git tag message, grouped by category, with no version line. jetty's release
  script tags with it.
- `VERSION_ENTRY` → `version-entry.txt`: the flat `<version> - <dd Month yyyy>` block that `update-version-text` puts
  into VERSION.txt.
- `ChangelogTool.save` also always writes JSON debug files (`change-groups.json`, `change-issues*.json`,
  `change-commits.json`, ...). Look at them first when a change is missing or wrong: they show the skip reasons.

The listed changes leave out skipped changes and anything labelled `dependencies` (`ChangeMetadata.listedChanges`).
Categories come from the config `categories` (defaults in `Category.DEFAULTS`). The first label match wins, and a
category with no labels takes the rest. Labels are compared ignoring case.

CVEs usually have no public issue or PR, so they are given by hand: the `cveFile` / `--cve_file` file (one
`CVE-YYYY-NNNN - desc` per line), plus the ` - FIX: CVE-...` lines in VERSION.txt: the ones in this version's section,
or, while it has no section yet, the ones waiting above the first release section. jetty runs `update-version-text`
then `tag` back to back, and the first goal has already moved the waiting lines into the section.
In the plugin the version comes from the current ref when it is a release tag, else from `releaseVersion`
(`AbstractReleaseToolsPlugin.projectVersion`). `VersionText.insertSection` puts the section in place of this version's
`-SNAPSHOT` line (jetty's release script runs it while VERSION.txt still starts with that line), under any other
`-SNAPSHOT` line, or else at the top. It does nothing if this version already has a section. Older headers carry the
`jetty-` prefix (`jetty-10.0.26 - 14 August 2025`), and both forms count as sections.

## Config

JSON read by Gson with snake_case names (`Config.loadConfig`). Keys left out keep the field defaults. There is one file
per Jetty line: `webtide-release-tools-api/configs/config-<line>.json` for the CLI, and jetty.project's own
`build/release-tools-config.json` on each branch for the Maven plugin. `branch` must be the line's branch
(`jetty-12.0.x`): PRs must target it. The `tag` and `update-version-text` goals ignore it and use the checked-out
branch, unless `-Dwebtide.release.tools.branch` is set. `branch_regex_exclusions` are meant to drop commits already
shipped on older lines (merge-ups), but `newStringPredicate` ANDs the regexes, so with two or more nothing is dropped.
