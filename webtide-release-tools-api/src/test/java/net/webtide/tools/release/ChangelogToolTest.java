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
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.transport.RemoteConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ChangelogToolTest
{
    @Test
    public void testFindGithubRepo() throws IOException, GitAPIException
    {
        Path gitRoot = GitUtil.findGitRoot();
        try (Git git = Git.open(gitRoot.toFile()))
        {
            List<RemoteConfig> remotes = git.remoteList().call();
            for (RemoteConfig remote : remotes)
            {
                System.out.printf("remote: [%s]%n", remote.getName());
                remote.getURIs().forEach((urIish) ->
                {
                    System.out.printf("   %s%n", urIish.toASCIIString());
                    System.out.printf("   .user = %s%n", urIish.getUser());
                    System.out.printf("   .host = %s%n", urIish.getHost());
                    System.out.printf("   .port = %d%n", urIish.getPort());
                    System.out.printf("   .path = %s%n", urIish.getPath());
                });
            }
        }
    }

    @Test
    public void testReleaseTagPattern()
    {
        Matcher plain = ChangelogTool.releaseTagPattern("jetty-", "12.0").matcher("jetty-12.0.41");
        assertTrue(plain.matches());
        assertEquals("41", plain.group(1));

        // older 9.4 tags carry a date
        Matcher dated = ChangelogTool.releaseTagPattern("jetty-", "9.4").matcher("jetty-9.4.57.v20241219");
        assertTrue(dated.matches());
        assertEquals("57", dated.group(1));

        assertFalse(ChangelogTool.releaseTagPattern("jetty-", "12.0").matcher("jetty-12.0.41-beta1").matches());
        assertFalse(ChangelogTool.releaseTagPattern("jetty-", "12.0").matcher("jetty-12.0.4.webtide-01").matches());
    }
}
