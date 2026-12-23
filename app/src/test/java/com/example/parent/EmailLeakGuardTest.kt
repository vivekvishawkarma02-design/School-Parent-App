package com.example.parent

import java.io.File
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guard test preventing real/personal email addresses from slipping into docs/, app/src/,
 * .github/, or README files.
 *
 * Only @example.com, @example.org, noreply addresses, and explicitly reviewed synthetic
 * unit-test scrubber fixtures below are permitted.
 */
class EmailLeakGuardTest {

    private data class AllowlistedFixture(
        val relativePath: String,
        val email: String,
    )

    private fun resolveRepoRoot(): File {
        var current: File? = File(".").absoluteFile
        while (current != null) {
            if (File(current, "settings.gradle.kts").exists() && File(current, "app").isDirectory) {
                return current
            }
            current = current.parentFile
        }
        return File(".").absoluteFile
    }

    private fun maskEmail(email: String): String {
        val parts = email.split('@', limit = 2)
        if (parts.size != 2) return "[INVALID]"
        val local = parts[0]
        val domain = parts[1]
        val prefix = when {
            local.length >= 2 -> local.substring(0, 2)
            local.isNotEmpty() -> local.substring(0, 1)
            else -> "*"
        }
        return "$prefix***@$domain"
    }

    private fun isAllowedEmail(relativePath: String, email: String): Boolean {
        val normalizedPath = relativePath.replace('\\', '/')
        val lowerEmail = email.lowercase(Locale.US)
        val atIndex = lowerEmail.indexOf('@')
        if (atIndex <= 0) return false
        val local = lowerEmail.substring(0, atIndex)
        val domain = lowerEmail.substring(atIndex + 1)

        if (domain in ALLOWED_SYNTHETIC_DOMAINS) return true
        if (local == "noreply" || local.endsWith("+noreply") || domain.contains("noreply")) return true

        return AllowlistedFixture(normalizedPath, lowerEmail) in EXPLICIT_TEST_FIXTURE_ALLOWLIST
    }

    @Test
    fun `docs app src github and readme contain no non allowlisted email addresses`() {
        val root = resolveRepoRoot()
        val scanTargets = buildList {
            add(File(root, "docs"))
            add(File(root, "app/src"))
            add(File(root, ".github"))
            root.listFiles()
                ?.filter { it.isFile && it.name.startsWith("README", ignoreCase = true) }
                ?.forEach { add(it) }
        }

        val violations = mutableListOf<String>()

        for (target in scanTargets) {
            if (!target.exists()) continue
            val files = if (target.isFile) {
                listOf(target)
            } else {
                target.walkTopDown().filter { it.isFile }.toList()
            }
            for (file in files) {
                val ext = file.extension.lowercase(Locale.US)
                if (ext in BINARY_EXTENSIONS) continue
                val relativePath = file.relativeTo(root).path.replace('\\', '/')
                file.useLines { lines ->
                    lines.forEachIndexed { zeroIdx, line ->
                        EMAIL_REGEX.findAll(line).forEach { match ->
                            val email = match.value
                            if (!isAllowedEmail(relativePath, email)) {
                                violations += "$relativePath:${zeroIdx + 1} (${maskEmail(email)})"
                            }
                        }
                    }
                }
            }
        }

        assertTrue(
            "Found unexpected email address(es) outside example.com / example.org / noreply / allowlist:\n" +
                violations.joinToString("\n"),
            violations.isEmpty(),
        )
    }

    @Test
    fun `allowlist helper correctly flags unapproved personal emails and permits synthetic domains`() {
        assertTrue(isAllowedEmail("docs/GUIDE.md", "parent@example.com"))
        assertTrue(isAllowedEmail("README.md", "support@example.org"))
        assertTrue(isAllowedEmail(".github/workflows/ci.yml", "41898282+github-actions[bot]@users.noreply.github.com".replace("[bot]", "")))
        assertTrue(isAllowedEmail(".github/workflows/ci.yml", "noreply@example.net"))

        val bannedGmail = listOf("personal.owner", "gmail.com").joinToString("@")
        val disallowed = isAllowedEmail(
            "app/src/test/java/com/example/parent/AuthSessionStateMachineTest.kt",
            bannedGmail,
        )
        assertTrue("Non-allowlisted Gmail must be rejected", !disallowed)
    }

    companion object {
        private val EMAIL_REGEX = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")
        private val ALLOWED_SYNTHETIC_DOMAINS = setOf("example.com", "example.org")
        private val BINARY_EXTENSIONS = setOf(
            "png", "jpg", "jpeg", "webp", "gif", "ico", "ttf", "otf",
            "jar", "keystore", "jks", "class", "dex", "so", "zip", "apk", "aab",
        )

        private fun fixture(path: String, local: String, domain: String): AllowlistedFixture =
            AllowlistedFixture(path, "$local@$domain")

        // Strictly path-scoped synthetic test inputs used by existing unit/scrubber tests.
        // Do NOT add real/owner addresses here.
        private val EXPLICIT_TEST_FIXTURE_ALLOWLIST: Set<AllowlistedFixture> = setOf(
            fixture("app/src/test/java/com/example/parent/AuthSessionStateMachineTest.kt", "parent.real", "gmail.com"),
            fixture("app/src/test/java/com/example/parent/AuthSessionStateMachineTest.kt", "priya.sharma", "gmail.com"),
            fixture("app/src/test/java/com/example/parent/AuthSessionStateMachineTest.kt", "parent", "gmail.com"),
            fixture("app/src/test/java/com/example/parent/CrashReporterAndHardeningTest.kt", "parent.demo", "gmail.com"),
            fixture("app/src/test/java/com/example/parent/CrashReporterAndHardeningTest.kt", "test", "school.in"),
            fixture("app/src/test/java/com/example/parent/FeedbackSystemTest.kt", "parent.user", "gmail.com"),
            fixture("app/src/test/java/com/example/parent/MaskedErrorLogTest.kt", "parent", "school.edu.in"),
            fixture("app/src/test/java/com/example/parent/MaskedErrorLogTest.kt", "a", "b.com"),
            fixture("app/src/test/java/com/example/parent/ReportProblemUiTest.kt", "mom", "school.in"),
            fixture("app/src/test/java/com/example/parent/SupportReportBuilderTest.kt", "user", "mail.com"),
            fixture("app/src/test/java/com/example/parent/SupportReportBuilderTest.kt", "mom", "school.in"),
        )
    }
}
