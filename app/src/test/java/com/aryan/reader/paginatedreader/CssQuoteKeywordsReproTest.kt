package com.aryan.reader.paginatedreader

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.aryan.reader.shared.reader.ReaderTypographyLayer
import com.aryan.reader.tts.splitTextIntoChunksWithSourceOffsets
import java.util.zip.ZipInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CssQuoteKeywordsReproTest {
    @Test
    fun cssQuoteInstructionsDoNotBecomePageOrSpeechText() {
        val entries = mutableMapOf<String, String>()
        val epub = requireNotNull(javaClass.getResourceAsStream("/epub/css-quote-keywords.epub"))
        ZipInputStream(epub).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries[entry.name] = zip.readBytes().decodeToString()
            }
        }
        val size = Constraints(maxWidth = 400, maxHeight = 800)
        val style = TextStyle(fontSize = 16.sp)
        val density = Density(1f)
        fun rules(css: String) = CssParser.parse(css, null, 16f, 1f, size, false).rules
        val blocks = androidHtmlToSemanticBlocks(
            entries.getValue("chapter.xhtml"),
            rules(UserAgentStylesheet.default).merge(rules(entries.getValue("quote.css"))),
            style, "chapter.xhtml", "", density, emptyMap(), size
        )
        val styler = ContentStyler(
            style, emptyMap(), density, false, Color.White, Color.Black,
            "chapter.xhtml", "", ReaderTypographyLayer()
        )
        val text = styler.style(blocks).filterIsInstance<ParagraphBlock>().map { it.content.text }
        val speech = text.flatMap { paragraph -> splitTextIntoChunksWithSourceOffsets(paragraph).map { it.text } }
        assertEquals(4, text.size)
        assertEquals(text, speech)
        assertEquals("Literal: open-quoteDeltaclose-quote.", text.last())
        for (paragraph in text.take(3)) {
            assertFalse("Page paragraphs: $text; speech chunks: $speech",
                "open-quote" in paragraph || "close-quote" in paragraph)
        }
    }
}
