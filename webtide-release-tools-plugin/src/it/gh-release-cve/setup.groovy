// A tiny git repo, as it looks right after the 1.0.1 release. Both tags sit on the same
// commit, so the range is empty and GitHub is never called.
def git(String... args)
{
    def command = ["git", "-c", "user.name=it", "-c", "user.email=it@example.com",
                   "-c", "commit.gpgsign=false", "-c", "tag.gpgsign=false"] + args.toList()
    def process = new ProcessBuilder(command).directory(basedir).redirectErrorStream(true).start()
    def output = process.inputStream.text
    if (process.waitFor() != 0)
        throw new IllegalStateException("git ${args.join(' ')} failed: ${output}")
}

git("init", "-q")
git("add", ".")
git("commit", "-q", "-m", "Updating to version 1.0.1")
git("tag", "jetty-1.0.0")
git("tag", "jetty-1.0.1")
return true
