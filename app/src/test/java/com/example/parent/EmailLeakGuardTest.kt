package com.example.parent

import java.io.File
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guard test preventing real/personal or free-email addresses from slipping into docs/, app/src/,
 * .github/, or README / root text files.
 *
 * Only @example.com, @example.org, @example.net (and non-free noreply service addresses) are
 * permitted. Failure messages strictly print `file:line` ONLY — never any detected email address.
 */
class EmailLeakGuardTest {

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

    private fun isFreeEmailDomain(domain: String): Boolean {
        val lower = domain.lowercase(Locale.US)
        if (lower in FREE_EMAIL_EXACT_DOMAINS) return true
        return FREE_EMAIL_PREFIXES.any { prefix -> lower.startsWith("$prefix.") }
    }

    private fun isAllowedEmail(email: String): Boolean {
        val lowerEmail = email.lowercase(Locale.US)
        val atIndex = lowerEmail.indexOf('@')
        if (atIndex <= 0) return false
        val domain = lowerEmail.substring(atIndex + 1)

        if (isFreeEmailDomain(domain)) return false
        if (domain in ALLOWED_SYNTHETIC_DOMAINS) return true
        return domain in ALLOWED_NOREPLY_DOMAINS
    }

    @Test
    fun `repo docs src workflows and readme contain no non-example or free-email addresses`() {
        val root = resolveRepoRoot()
        val scanTargets = buildList {
            add(File(root, "docs"))
            add(File(root, "app/src"))
            add(File(root, ".github"))
            add(File(root, "scripts"))
            root.listFiles()
                ?.filter {
                    it.isFile && (
                        it.name.startsWith("README", ignoreCase = true) ||
                            it.extension.lowercase(Locale.US) in ROOT_TEXT_EXTENSIONS
                        )
                }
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
                        val hasDisallowed = EMAIL_REGEX.findAll(line).any { match ->
                            !isAllowedEmail(match.value)
                        }
                        if (hasDisallowed) {
                            // Never include the email text itself in error output.
                            violations += "$relativePath:${zeroIdx + 1}"
                        }
                    }
                }
            }
        }

        assertTrue(
            "Found disallowed email address(es) outside example.com / example.org / example.net at:\n" +
                violations.joinToString("\n"),
            violations.isEmpty(),
        )
    }

    @Test
    fun `allowlist helper rejects free-email and real domains while permitting example domains`() {
        assertTrue(isAllowedEmail("parent@example.com"))
        assertTrue(isAllowedEmail("support@example.org"))
        assertTrue(isAllowedEmail("mom@example.net"))
        assertTrue(isAllowedEmail("41898282+github-actions@users.noreply.github.com"))

        val freeDomains = listOf(
            "gmail.com",
            "googlemail.com",
            "yahoo.com",
            "yahoo.co.in",
            "ymail.com",
            "hotmail.com",
            "outlook.com",
            "live.com",
            "msn.com",
            "icloud.com",
            "me.com",
            "aol.com",
            "proton.me",
            "protonmail.com",
            "pm.me",
            "rediffmail.com",
            "zoho.com",
            "mail.com",
            "gmx.com",
            "yandex.com",
            "school.in",
        )
        freeDomains.forEach { domain ->
            val candidate = listOf("sample.tester", domain).joinToString("@")
            assertTrue("Disallowed domain must be rejected: $domain", !isAllowedEmail(candidate))
            val noreplyCandidate = listOf("noreply", domain).joinToString("@")
            assertTrue("Free domain must be rejected even with noreply local-part: $domain", !isAllowedEmail(noreplyCandidate))
        }
    }

    companion object {
        private val EMAIL_REGEX = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")
        private val ALLOWED_SYNTHETIC_DOMAINS = setOf("example.com", "example.org", "example.net")
        private val ALLOWED_NOREPLY_DOMAINS = setOf("users.noreply.github.com", "noreply.github.com")
        private val FREE_EMAIL_PREFIXES = setOf(
            "gmail", "googlemail", "yahoo", "ymail", "hotmail", "outlook",
            "live", "msn", "icloud", "aol", "proton", "protonmail",
            "rediffmail", "zoho", "gmx", "yandex",
        )
        private val FREE_EMAIL_EXACT_DOMAINS = setOf("me.com", "pm.me", "mail.com", "mail.ru")
        private val ROOT_TEXT_EXTENSIONS = setOf("md", "txt", "kts", "properties", "yml", "yaml")
        private val BINARY_EXTENSIONS = setOf(
            "png", "jpg", "jpeg", "webp", "gif", "ico", "ttf", "otf",
            "jar", "keystore", "jks", "class", "dex", "so", "zip", "apk", "aab",
        )
    }
}
