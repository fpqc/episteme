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
        val expected = listOf(
            "Bare: Alpha.",
            "Keyword: “Bravo”.",
            "Nested: “Outer ‘Inner’ end”.",
            "Literal: open-quoteDeltaclose-quote."
        )
        assertPageAndSpeechText(entries.getValue("chapter.xhtml"), entries.getValue("quote.css"), expected)
    }

    @Test
    fun blockAndInlineQuotesShareDepthInReadingOrder() {
        assertPageAndSpeechText(
            html = """<div class="outer"><p><q>Inner</q></p></div><p><q>Next</q></p>""",
            css = """
                .outer::before { display: block; content: open-quote; }
                .outer::after { display: block; content: close-quote; }
                q::before { content: open-quote; }
                q::after { content: close-quote; }
            """.trimIndent(),
            expected = listOf("“", "‘Inner’", "”", "“Next”"),
            expectedSpeech = listOf("‘Inner’", "“Next”")
        )
    }

    @Test
    fun suppressedQuotesChangeDepthAndLiteralTokensDoNot() {
        assertPageAndSpeechText(
            html = """<p><span>First</span><q>Second</q></p>""",
            css = """
                span::before { content: close-quote no-open-quote 'open-quote' open-quote; }
                span::after { content: close-quote no-close-quote; }
                q::before { content: OPEN-QUOTE; }
                q::after { content: CLOSE-QUOTE; }
            """.trimIndent(),
            expected = listOf("open-quote‘First’“Second”")
        )
    }

    private fun assertPageAndSpeechText(
        html: String,
        css: String,
        expected: List<String>,
        expectedSpeech: List<String> = expected
    ) {
        val size = Constraints(maxWidth = 400, maxHeight = 800)
        val style = TextStyle(fontSize = 16.sp)
        val density = Density(1f)
        fun rules(css: String) = CssParser.parse(css, null, 16f, 1f, size, false).rules
        val blocks = androidHtmlToSemanticBlocks(
            html,
            rules(UserAgentStylesheet.default).merge(rules(css)),
            style, "chapter.xhtml", "", density, emptyMap(), size
        )
        val styler = ContentStyler(
            style, emptyMap(), density, false, Color.White, Color.Black,
            "chapter.xhtml", "", ReaderTypographyLayer()
        )
        val paragraphs = styler.style(blocks).filterIsInstance<ParagraphBlock>()
        val text = paragraphs.map { it.content.text }
        // BookPaginator queues only text blocks with a source locator.
        val speech = paragraphs.filter { it.cfi != null }.flatMap { paragraph ->
            splitTextIntoChunksWithSourceOffsets(paragraph.content.text).map { it.text }
        }
        assertEquals("Paginated paragraphs", expected, text)
        assertEquals("Read Aloud chunks", expectedSpeech, speech)
    }
}
