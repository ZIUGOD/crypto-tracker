package com.example.crypto_tracker

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The licenses pages in `docs/` must name every library the app ships, also after a new one is added. */
class LicensesPageTest {

    private val root = generateSequence(File("").absoluteFile) { it.parentFile }
        .first { File(it, "gradle/libs.versions.toml").isFile }

    @Test
    fun everyShippedLibraryIsOnBothPages() {
        val groups = Regex("""(?m)^([\w-]+) = \{ group = "([^"]+)"""")
            .findAll(File(root, "gradle/libs.versions.toml").readText())
            .associate { it.groupValues[1].replace('-', '.') to it.groupValues[2] }
        val shipped = Regex("""(?m)^ {4}implementation\((?:platform\()?libs\.([\w.]+)\)""")
            .findAll(File(root, "app/build.gradle.kts").readText())
            .map { groups.getValue(it.groupValues[1]) }
            .toSet()
        assertTrue("No library found: did the build file change?", shipped.size > 5)

        listOf("docs/licenses/index.html", "docs/pt-br/licenses/index.html").forEach { path ->
            val listed = Regex("<code>([^<]+)</code>").findAll(File(root, path).readText()).map { it.groupValues[1] }.toSet()
            shipped.forEach { group ->
                assertTrue("$path does not credit $group", listed.any { group == it || group.startsWith("$it.") })
            }
        }
    }
}
