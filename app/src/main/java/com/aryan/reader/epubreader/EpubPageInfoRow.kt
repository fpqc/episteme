package com.aryan.reader.epubreader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aryan.reader.R
import com.aryan.reader.epub.EpubChapter
import com.aryan.reader.shared.reader.estimateSharedChapterPageCount
import com.aryan.reader.shared.reader.plainTextCharacterCount

@Composable
internal fun footerChapterTitle(title: String?, index: Int): String {
    val label = title?.trim().orEmpty()
    if (label.isEmpty()) return stringResource(R.string.chapter_number, index + 1)
    val number = label.toIntOrNull() ?: return label
    return stringResource(R.string.chapter_number, number)
}

@Composable
internal fun EpubPageInfoRow(
    pageText: String,
    progressText: String?,
    color: Color,
    showingBookPages: Boolean,
    onToggle: () -> Unit,
) {
    val action = stringResource(if (showingBookPages) R.string.show_chapter_pages else R.string.show_book_pages)
    Row(
        Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            pageText,
            modifier = Modifier.weight(1f, fill = false)
                .clickable(role = Role.Button, onClickLabel = action, onClick = onToggle),
            color = color,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (progressText != null) {
            Text(progressText, Modifier.padding(start = 8.dp), color = color, style = MaterialTheme.typography.bodySmall)
        }
    }
}

// The WebView measures one chapter at a time. Use its actual count for that chapter
// and the reader's page-count estimator for the rest of the spine.
@Composable
internal fun webBookPageLabel(
    chapters: List<EpubChapter>,
    chapter: Int,
    page: Int,
    chapterPages: Int,
    viewportWidth: Int,
    viewportHeight: Int,
    fontScale: Float,
    lineHeight: Float,
): String {
    val starts = remember(chapters, viewportWidth, viewportHeight, fontScale, lineHeight) {
        val fontSize = 16f * fontScale
        chapters.runningFold(0) { offset, item ->
            offset + estimateSharedChapterPageCount(
                item.htmlContent.length, viewportWidth, viewportHeight, fontSize,
                fontSize * 1.5f * lineHeight, item.plainTextCharacterCount(),
            )
        }
    }
    if (chapter !in chapters.indices) return "—"
    val current = starts[chapter] + page
    val total = starts.last() - (starts[chapter + 1] - starts[chapter]) + chapterPages
    return stringResource(if (chapters.size == 1) R.string.epub_book_pages else R.string.epub_estimated_book_pages, current.toString(), total)
}
