// The pom says 1.0.2-SNAPSHOT but the tag says 1.0.1, so the CVEs must come from the 1.0.1 section.
def changelog = new File(basedir, "target/changelog.md").text
assert changelog.contains("## Security")
assert changelog.contains("+ CVE-2026-12345 - Request smuggling fixed in 1.0.1")
assert !changelog.contains("CVE-2025-11111")
return true
