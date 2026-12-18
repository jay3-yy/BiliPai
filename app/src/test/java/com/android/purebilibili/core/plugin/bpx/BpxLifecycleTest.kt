package com.android.purebilibili.core.plugin.bpx

import com.android.purebilibili.core.plugin.PluginChange
import com.android.purebilibili.core.plugin.PluginEventJournal
import com.android.purebilibili.core.plugin.PluginFamily
import com.android.purebilibili.data.model.response.ReplyContent
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.model.response.ReplyMember
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BpxLifecycleTest {
    private fun extension(id: String = "demo.a", priority: Int = 1) = InstalledBpxRecord(
        manifest = BpxManifest(
            id = id, name = "Demo", author = BpxAuthor("Author"),
            permissions = BpxPermissions(events = listOf("enabled", "accountChanged")),
            mounts = listOf(
                BpxMount(slot = "action.menu", id = "default"),
                BpxMount(slot = "action.menu", id = "comment", target = "comment", priority = priority),
            ),
        ),
        format = "js", sha256 = "digest", sourceFileName = "$id.bpx.js", installedAtMs = 1,
        activationId = "first",
    )

    @Test
    fun committedChangesDistinguishLifecycleFromTelemetry() {
        val active = extension()
        val stopped = active.copy(enabled = false)
        assertEquals(listOf(PluginChange.INSTALLED, PluginChange.ENABLED), bpxChanges(null, active))
        assertEquals(listOf(PluginChange.INSTALLED), bpxChanges(null, stopped))
        assertEquals(listOf(PluginChange.ENABLED), bpxChanges(stopped, active))
        assertTrue(bpxChanges(active, active).isEmpty())
        assertTrue(bpxChanges(active, active.copy(trippedCount = 1)).isEmpty())
        assertEquals(listOf(PluginChange.TRIPPED), bpxChanges(active, stopped.copy(trippedCount = 3)))
        assertEquals(listOf(PluginChange.UPDATED, PluginChange.DISABLED), bpxChanges(active, stopped, installed = true))
        assertEquals(listOf(PluginChange.SETTINGS), bpxChanges(active, active.copy(settingValues = mapOf("a" to "b"))))
        assertEquals(listOf(PluginChange.REMOVED), bpxChanges(active, null))
    }

    @Test
    fun subscriptionRequiresCurrentEnabledV2Script() {
        val active = extension()
        assertTrue(active.acceptsEvent(PluginChange.ACCOUNT))
        assertFalse(active.acceptsEvent(PluginChange.UPDATED))
        assertFalse(active.copy(enabled = false).acceptsEvent(PluginChange.ACCOUNT))
        assertFalse(active.copy(format = "json").acceptsEvent(PluginChange.ENABLED))
        assertFalse(active.copy(manifest = active.manifest.copy(bpxVersion = 1)).acceptsEvent(PluginChange.ENABLED))
        assertFalse(BpxInstaller.isCurrent(active, active.copy(activationId = "re-enabled")))
        assertTrue(BpxInstaller.isCurrent(active, active.copy(trippedCount = 1)))
    }

    @Test
    fun switchingAccountsDropsOldJournalWithoutReusingSequenceNumbers() {
        val journal = PluginEventJournal(2)
        journal.publish(PluginFamily.JS, "demo", PluginChange.INSTALLED)
        journal.publish(PluginFamily.JS, "demo", PluginChange.ENABLED)
        journal.publish(PluginFamily.JS, "demo", PluginChange.DISABLED)
        assertEquals(listOf(2L, 3L), journal.events.value.map { it.sequence })
        journal.publish(PluginFamily.HOST, null, PluginChange.ACCOUNT)
        assertEquals(4L, journal.events.value.single().sequence)
    }

    @Test
    fun actionsMatchTheirOwnTargetAndPriorityOnly() {
        val entries = listOf(extension(), extension("demo.b", 8), extension("demo.c", 12).copy(enabled = false))
        val comments = resolveBpxActions(entries, BpxActionTarget.COMMENT)
        assertEquals(listOf("demo.b", "demo.a"), comments.map { it.first.manifest.id })
        assertTrue(comments.all { it.second.id == "comment" })
        assertTrue(resolveBpxActions(entries, BpxActionTarget.PLAYER).isEmpty())
        assertEquals("default", resolveBpxActions(entries.take(1), BpxActionTarget.DETAIL).single().second.id)
    }

    @Test
    fun selectedCommentAndPlaybackPositionRequireIndependentGrants() {
        val reply = ReplyItem(rpid = 9007199254740993L, member = ReplyMember(uname = "author"),
            content = ReplyContent(message = "sample")).commentActionContext()
        val denied = BpxPermissions(videoContext = listOf("metadata"))
        assertEquals(setOf("target"), denied.filterContext(reply).keys)
        val allowed = BpxPermissions(videoContext = listOf("comments")).filterContext(reply)
        assertEquals(JsonPrimitive("9007199254740993"), allowed.getValue("comment").jsonObject["rpid"])
        val player = bpxVideoAction(BpxActionTarget.PLAYER, "BVdemo", 1, 2, "test", "a", 3, positionMs = 999, page = 2)
        assertFalse("positionMs" in denied.filterContext(player))
        assertEquals(JsonPrimitive("https://www.bilibili.com/video/BVdemo?p=2"), denied.filterContext(player)["url"])
        assertEquals(setOf("positionMs", "target"),
            BpxPermissions(videoContext = listOf("playbackPosition")).filterContext(player).keys)
    }
}
