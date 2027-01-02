package com.sattchittanand.yoga

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/*
 * The server's replies take seconds and come in any order. What the screens show of them goes through these, so that it
 * never goes back to an older reply, nor shows one student's, pose's or class's in another's place.
 */

/** Lets the replies to one question, asked again and again, land in the order they were asked for: one that comes after the
 *  reply to a later asking is dropped. */
class InOrder {
    private var asked = 0
    private var landed = 0

    suspend fun <T> read(ask: suspend () -> T, land: (T) -> Unit) {
        val mine = ++asked
        val reply = ask()
        if (mine < landed) return
        landed = mine
        land(reply)
    }
}

/** What the server says about one thing at a time: a student's poses, say, [K] being which. */
class Answer<K : Any, V : Any> {
    private var about by mutableStateOf<K?>(null)
    private var answer by mutableStateOf<V?>(null)
    private val order = InOrder()

    /** What it says about [key]; null while that has not come, or when something else was asked about last. */
    fun of(key: K): V? = answer.takeIf { about == key }

    /** Asks about [key], from now on the thing in question. What is here about it already stays until the reply comes. */
    suspend fun read(key: K, ask: suspend () -> V) {
        if (about != key) clear()
        about = key
        order.read(ask) { if (about == key) answer = it }
    }

    /** The same, if [key] is still the thing in question: after a write about it, which may take longer than the page is open. */
    suspend fun readAgain(key: K, ask: suspend () -> V) {
        if (about == key) read(key, ask)
    }

    fun clear() {
        about = null
        answer = null
    }
}
