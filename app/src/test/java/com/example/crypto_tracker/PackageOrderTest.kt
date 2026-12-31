package com.example.crypto_tracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Packages that use each other in a circle cannot be changed one at a time. */
class PackageOrderTest {
    /** Each may only use the ones before it. */
    private val order = listOf("format", "posting", "widget", "alerts", "live", "notification", "ui")

    @Test
    fun noPackageUsesOneThatComesAfterIt() {
        val root = File("src/main/java/com/example/crypto_tracker")
        val wrong = order.flatMapIndexed { index, name ->
            val files = File(root, name).walk().filter { it.extension == "kt" }.toList()
            assertTrue("No code in $name", files.isNotEmpty())
            val later = order.drop(index + 1).map { "import com.example.crypto_tracker.$it." }
            files.flatMap { file -> file.readLines().filter { line -> later.any(line::startsWith) }.map { "${file.name}: $it" } }
        }
        assertEquals(emptyList<String>(), wrong)
    }
}
