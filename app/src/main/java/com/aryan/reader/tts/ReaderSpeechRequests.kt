package com.aryan.reader.tts

import java.util.concurrent.atomic.AtomicLong

/** Identifies the reader operation that requested asynchronous text or audio. */
internal object ReaderSpeechRequests {
    private val sequence = AtomicLong()
    fun next(): Long = sequence.incrementAndGet()
    fun stop(reader: VisibleReader?) {
        invalidate()
        reader?.stop()
    }

    fun invalidate() { sequence.incrementAndGet() }
    fun current(): Long = sequence.get()
    fun valid(request: Long): Boolean = current() == request

    // Screen and session callbacks run on the main looper. The service can outlive the screen.
    interface VisibleReader {
        val bookId: String
        val suppressPlayback: Boolean
        fun interruption(active: Boolean)
        fun externalPlay(): Boolean
        fun pause()
        fun ready(request: Long)
        fun stop()
    }

    var interruptedBook: String? = null
    var visible: VisibleReader? = null
    fun reader(bookId: String?, source: String?) =
        visible?.takeIf { source == "READER" && it.bookId == bookId }
}
