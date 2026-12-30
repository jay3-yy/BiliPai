// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package top.yukonga.miuix.kmp.nav.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged

/** Decision returned when the top entry on the navigation stack changes. */
internal data class NavFocusTransitionAction(
    val clearCurrentFocus: Boolean,
    val restoreEntryKey: Any?,
)

/**
 * Per-NavDisplay focus preservation and restoration coordinator keyed by entry `contentKey`.
 *
 * - Only entries whose targets actually gained focus (e.g. keyboard, D-pad, remote, or
 *   programmatic focus) record a semantic `itemId`; pure touch interaction leaves entries
 *   unarmed so returning does not draw a spurious focus outline.
 * - When a focused entry is covered by a push (`previousStillInBackStack == true`), it is
 *   armed for restoration while focus is cleared off the covered tree.
 * - When that entry returns to the top, `restoreVersion` advances so its [NavEntryHost]
 *   requests focus on the saved semantic target (or registered fallback) after composition.
 * - If a lazy item registers after the entry returns to top while still armed, it triggers
 *   restoration on registration.
 */
@Stable
internal class NavEntryFocusRestorer {

    private class EntryFocusState {
        val targets = LinkedHashMap<Any, FocusRequester>()
        var fallback: FocusRequester? = null
        var lastFocusedItemId: Any? = null
        var hasFocusedHistory: Boolean = false
        var pendingRestore: Boolean = false
    }

    private val entries = LinkedHashMap<Any, EntryFocusState>()
    private var activeTopContentKey: Any? = null

    /** Monotonic counter read by [NavEntryHost]'s restore effect; bumped only when a restore is due. */
    var restoreVersion: Int by mutableIntStateOf(0)
        private set

    fun onTargetFocused(contentKey: Any, itemId: Any) {
        val state = entries.getOrPut(contentKey) { EntryFocusState() }
        state.lastFocusedItemId = itemId
        state.hasFocusedHistory = true
        if (activeTopContentKey == contentKey) {
            state.pendingRestore = false
        }
    }

    fun registerTarget(contentKey: Any, itemId: Any, requester: FocusRequester) {
        val state = entries.getOrPut(contentKey) { EntryFocusState() }
        state.targets[itemId] = requester
        if (state.pendingRestore && activeTopContentKey == contentKey && state.lastFocusedItemId == itemId) {
            restoreVersion += 1
        }
    }

    fun unregisterTarget(contentKey: Any, itemId: Any, requester: FocusRequester) {
        val state = entries[contentKey] ?: return
        if (state.targets[itemId] === requester) {
            state.targets.remove(itemId)
        }
    }

    fun registerFallback(contentKey: Any, requester: FocusRequester) {
        val state = entries.getOrPut(contentKey) { EntryFocusState() }
        state.fallback = requester
        if (state.pendingRestore && activeTopContentKey == contentKey && state.lastFocusedItemId !in state.targets) {
            restoreVersion += 1
        }
    }

    fun unregisterFallback(contentKey: Any, requester: FocusRequester) {
        val state = entries[contentKey] ?: return
        if (state.fallback === requester) {
            state.fallback = null
        }
    }

    fun onTopEntryChanged(
        previousContentKey: Any?,
        currentContentKey: Any?,
        previousStillInBackStack: Boolean,
    ): NavFocusTransitionAction {
        activeTopContentKey = currentContentKey
        if (previousContentKey == null || previousContentKey == currentContentKey) {
            return NavFocusTransitionAction(clearCurrentFocus = false, restoreEntryKey = null)
        }
        if (previousStillInBackStack) {
            val prevState = entries[previousContentKey]
            if (prevState != null && prevState.hasFocusedHistory) {
                prevState.pendingRestore = true
            }
        }
        val currentState = currentContentKey?.let { entries[it] }
        val restoreKey = if (currentState != null && currentState.pendingRestore) {
            restoreVersion += 1
            currentContentKey
        } else {
            null
        }
        return NavFocusTransitionAction(
            clearCurrentFocus = true,
            restoreEntryKey = restoreKey,
        )
    }

    fun hasPendingRestore(contentKey: Any): Boolean =
        entries[contentKey]?.pendingRestore == true

    fun consumePendingRestore(contentKey: Any) {
        entries[contentKey]?.pendingRestore = false
    }

    fun tryRestore(
        contentKey: Any,
        requestFocus: (FocusRequester) -> Boolean = ::defaultRequestFocus,
    ): Boolean {
        if (activeTopContentKey != contentKey) return false
        val state = entries[contentKey] ?: return false
        if (!state.pendingRestore) return false
        val preferred = state.lastFocusedItemId?.let { state.targets[it] }
        if (preferred != null && requestFocus(preferred)) {
            state.pendingRestore = false
            return true
        }
        val fallback = state.fallback
        if (fallback != null && requestFocus(fallback)) {
            state.pendingRestore = false
            return true
        }
        // If nothing is registered yet (e.g. lazy item still composing), keep pendingRestore armed
        // so registerTarget/registerFallback can satisfy it once attached; if targets exist without
        // the removed item and no fallback succeeded, try the first registered target deterministically.
        val firstAvailable = state.targets.values.firstOrNull()
        if (firstAvailable != null && firstAvailable !== preferred && requestFocus(firstAvailable)) {
            state.pendingRestore = false
            return true
        }
        return false
    }

    fun clearEntry(contentKey: Any) {
        entries.remove(contentKey)
        if (activeTopContentKey == contentKey) {
            activeTopContentKey = null
        }
    }
}

private fun defaultRequestFocus(requester: FocusRequester): Boolean =
    runCatching {
        requester.requestFocus()
        true
    }.getOrDefault(false)

/**
 * Entry-scoped focus restoration handle exposed via [LocalNavEntryFocusScope].
 *
 * Destinations register semantic focus targets (e.g. card item IDs) and optional container
 * fallbacks so popping back to this entry restores keyboard/D-pad/remote focus cleanly.
 */
@Stable
class NavEntryFocusScope internal constructor(
    val contentKey: Any,
    private val restorer: NavEntryFocusRestorer,
) {
    fun onTargetFocused(itemId: Any) {
        restorer.onTargetFocused(contentKey, itemId)
    }

    fun registerTarget(itemId: Any, requester: FocusRequester) {
        restorer.registerTarget(contentKey, itemId, requester)
    }

    fun unregisterTarget(itemId: Any, requester: FocusRequester) {
        restorer.unregisterTarget(contentKey, itemId, requester)
    }

    fun registerFallback(requester: FocusRequester) {
        restorer.registerFallback(contentKey, requester)
    }

    fun unregisterFallback(requester: FocusRequester) {
        restorer.unregisterFallback(contentKey, requester)
    }
}

/** Provides the current navigation entry's focus restoration scope inside [NavDisplay]. */
val LocalNavEntryFocusScope = staticCompositionLocalOf<NavEntryFocusScope?> { null }

/**
 * Opts an interactive focusable node (or a container wrapping one, such as a video card or
 * settings row) into semantic focus restoration when navigating away and returning to the
 * enclosing [NavDisplay] entry.
 */
@Composable
fun Modifier.navEntryRestorableFocus(
    itemId: Any,
    requester: FocusRequester? = null,
): Modifier {
    val scope = LocalNavEntryFocusScope.current ?: return this
    val resolvedRequester = requester ?: remember(itemId) { FocusRequester() }
    DisposableEffect(scope, itemId, resolvedRequester) {
        scope.registerTarget(itemId, resolvedRequester)
        onDispose { scope.unregisterTarget(itemId, resolvedRequester) }
    }
    return this
        .focusRequester(resolvedRequester)
        .onFocusChanged { state ->
            if (state.hasFocus) {
                scope.onTargetFocused(itemId)
            }
        }
}

/**
 * Registers a deterministic container/header fallback focus target for the enclosing
 * [NavDisplay] entry when the previously focused semantic item is no longer present.
 */
@Composable
fun Modifier.navEntryFocusFallback(
    requester: FocusRequester? = null,
): Modifier {
    val scope = LocalNavEntryFocusScope.current ?: return this
    val resolvedRequester = requester ?: remember { FocusRequester() }
    DisposableEffect(scope, resolvedRequester) {
        scope.registerFallback(resolvedRequester)
        onDispose { scope.unregisterFallback(resolvedRequester) }
    }
    return this.focusRequester(resolvedRequester)
}
