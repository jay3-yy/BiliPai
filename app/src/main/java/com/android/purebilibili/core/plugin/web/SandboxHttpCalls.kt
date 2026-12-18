package com.android.purebilibili.core.plugin.web

import okhttp3.Call
import okhttp3.Response

/** Tracks synchronous JavaScript-bridge requests for one sandbox invocation. */
internal class SandboxHttpCalls {
    private val active = mutableSetOf<Call>()
    private var closed = false

    fun <T> execute(call: Call, read: (Response) -> T): T {
        synchronized(active) {
            check(!closed) { "Sandbox execution has ended" }
            active.add(call)
        }
        return try {
            call.execute().use(read)
        } finally {
            synchronized(active) { active.remove(call) }
        }
    }

    suspend fun <T> executeSuspend(call: Call, read: suspend (Response) -> T): T {
        synchronized(active) {
            check(!closed) { "Sandbox execution has ended" }
            active.add(call)
        }
        return try {
            call.execute().use { response -> read(response) }
        } finally {
            synchronized(active) { active.remove(call) }
        }
    }

    fun cancel() {
        val calls = synchronized(active) {
            closed = true
            active.toList().also { active.clear() }
        }
        calls.forEach(Call::cancel)
    }
}
