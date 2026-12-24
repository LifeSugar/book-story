// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story

import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import java.io.File
import org.junit.Test
import org.junit.Assert.*
import ua.acclorite.book_story.data.study.ReadingService
import ua.acclorite.book_story.ui.study.*

class ReadingServiceTest {
    @Test fun deviceKey() = runBlocking<Unit> {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val service = ReadingService(ctx)
        when (InstrumentationRegistry.getArguments().getString("leaf")) {
            "prepare" -> File(ctx.noBackupFilesDir, "leaf.pub").writeBytes(service.publicKey().encoded)
            "dictionary" -> {
                for ((context, expected) in listOf(
                    "She sat on the grassy ⟦bank⟧ and watched the river flow." to "岸",
                    "He went to the ⟦bank⟧ to deposit a cheque." to "银行"
                )) {
                    val result = lookup(service, WordQuery("bank", "简体中文", context))
                    assertTrue(result.meaning.contains(expected))
                    assertTrue(result.example.isNotBlank() && result.translation.isNotBlank())
                    assertTrue(result.part.isNotBlank() && result.clue.isNotBlank())
                    assertEquals(result, Definition.parse(result.json().toString()))
                }
            }
            "check" -> {
                val answer = service.ask("仅回复单词 LEAF", "LEAF", "")
                assertTrue(answer.contains("LEAF", true))
            }
            else -> assertTrue(ReadingService.DEFAULT.isEmpty() || ReadingService.DEFAULT.startsWith("https://"))
        }
    }
}
