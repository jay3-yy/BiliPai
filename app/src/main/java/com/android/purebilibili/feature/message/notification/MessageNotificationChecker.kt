package com.android.purebilibili.feature.message.notification

import android.content.Context
import com.android.purebilibili.core.network.DynamicAuthorUpdatesApi
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.network.grpc.DynamicPersonalFeedApi
import com.android.purebilibili.core.network.grpc.DynamicPersonalFeedPage
import com.android.purebilibili.data.model.response.DynamicItem
import com.android.purebilibili.data.model.response.FollowedLiveData
import com.android.purebilibili.data.model.response.FollowedLiveRoom
import com.android.purebilibili.data.model.response.FollowingUser
import com.android.purebilibili.data.model.response.FollowingsData
import com.android.purebilibili.data.model.response.MessageFeedUnreadData
import com.android.purebilibili.data.model.response.SessionItem
import com.android.purebilibili.data.model.response.SystemNoticeItem
import com.android.purebilibili.data.repository.MessageRepository
import com.android.purebilibili.feature.message.MessagePreviewParser
import com.android.purebilibili.navigation.ScreenRoutes
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

// Interaction polling queries unread counts; list viewing and acknowledgements stay in message pages.
internal interface MessageNotificationSource {
    suspend fun sessions(): List<SessionItem>
    suspend fun sessionDetail(talkerId: Long, sessionType: Int): SessionItem
    suspend fun feedUnread(): MessageFeedUnreadData
    suspend fun systemNotices(): List<SystemNoticeItem>
    suspend fun dynamicUpdateCount(baseline: String): Int
    suspend fun dynamicAuthorUpdates(): Map<Long, Boolean>
    suspend fun followings(selfMid: Long, page: Int): FollowingsData
    suspend fun personalDynamicFeed(hostUid: Long, offset: String, page: Int): DynamicPersonalFeedPage
    suspend fun followedLive(page: Int): FollowedLiveData
}

private object NetworkMessageNotificationSource : MessageNotificationSource {
    override suspend fun sessions() = MessageRepository.getSessions(sessionType = 4, size = 20)
        .getOrThrow().session_list.orEmpty()
    override suspend fun sessionDetail(talkerId: Long, sessionType: Int): SessionItem {
        val response = NetworkModule.messageApi.getSessionDetail(talkerId, sessionType)
        check(response.code == 0) { "Session detail code ${response.code}" }
        return checkNotNull(response.data).also {
            check(it.talker_id == talkerId && it.session_type == sessionType) { localizedString(R.string.w14_msg_err_session_mismatch, "会话详情标识不匹配") }
        }
    }
    override suspend fun feedUnread() = MessageRepository.getFeedUnread().getOrThrow()
    override suspend fun systemNotices() = MessageRepository.getSystemNotices().getOrThrow()
    override suspend fun dynamicUpdateCount(baseline: String): Int {
        val response = NetworkModule.dynamicApi.getDynamicUpdateCount(type = "all", updateBaseline = baseline)
        check(response.code == 0) { "Dynamic update code ${response.code}" }
        return checkNotNull(response.data).update_num
    }
    override suspend fun dynamicAuthorUpdates() = DynamicAuthorUpdatesApi.load()
    override suspend fun followings(selfMid: Long, page: Int): FollowingsData {
        val response = NetworkModule.api.getFollowings(vmid = selfMid, pn = page, ps = 50)
        check(response.code == 0) { "Followings code ${response.code}" }
        return checkNotNull(response.data)
    }
    override suspend fun personalDynamicFeed(hostUid: Long, offset: String, page: Int) =
        DynamicPersonalFeedApi.load(hostUid, offset, page)
    override suspend fun followedLive(page: Int): FollowedLiveData {
        val response = NetworkModule.api.getFollowedLive(page = page, pageSize = 10)
        check(response.code == 0) { "Followed live code ${response.code}" }
        // A missing payload is not evidence that every previously live room went offline.
        return checkNotNull(response.data)
    }
}

internal data class MessageNotificationCheckResult(
    val state: AccountNotificationState,
    val notifications: List<PendingMessageNotification>,
    val shouldRetry: Boolean,
    val cancelNotificationKeys: Set<String> = emptySet(),
)

private data class DynamicNotificationCandidates(
    val ids: List<String>,
    val previews: List<DynamicItem>,
)

private data class DynamicUpScanResult(
    val baseline: String?,
    val candidates: DynamicNotificationCandidates? = null,
    val shouldRetry: Boolean = false,
)

private class NotificationSessionChanged : Exception()

internal class MessageNotificationPoller(
    private val source: MessageNotificationSource,
    private val ensureSession: suspend () -> Unit = {},
) {
    private suspend fun <T> fetch(block: suspend () -> T): T {
        currentCoroutineContext().ensureActive()
        ensureSession()
        val result = block()
        currentCoroutineContext().ensureActive()
        ensureSession()
        return result
    }

    private suspend fun scanDynamicUp(mid: Long, previousBaseline: String?, selfMid: Long): DynamicUpScanResult = try {
        val initializing = previousBaseline == null
        val baseline = previousBaseline.orEmpty()
        var newest = baseline
        var offset = ""
        var pageNumber = 1
        val offsets = hashSetOf("")
        val seen = hashSetOf<String>()
        val previews = ArrayList<DynamicItem>(MAX_DYNAMIC_NOTIFICATION_PREVIEWS)
        val ids = ArrayList<String>()
        while (true) {
            val page = fetch { source.personalDynamicFeed(mid, offset, pageNumber) }
            var lastRegularId: String? = null
            for (item in page.items) {
                if (item.type == "DYNAMIC_TYPE_AD" || item.type == "DYNAMIC_TYPE_BANNER" ||
                    item.type == "0" || item.type == "5" || item.id_str.isBlank()) continue
                if (isNewerDynamicNotificationId(item.id_str, newest)) newest = item.id_str
                if (item.modules.module_tag?.text != "置顶") lastRegularId = item.id_str
                if (!initializing && isNewerDynamicNotificationId(item.id_str, baseline) &&
                    seen.add(item.id_str) && item.modules.module_author?.mid == mid &&
                    shouldNotifyDynamicItem(item, selfMid)) {
                    ids += item.id_str
                    addNewestDynamicNotificationPreview(previews, item)
                }
            }
            if (initializing || !page.hasMore ||
                (lastRegularId != null && !isNewerDynamicNotificationId(lastRegularId, baseline))) break
            check(page.offset.isNotBlank() && offsets.add(page.offset)) { localizedString(R.string.w14_msg_err_dyn_stuck, "动态预加载分页未推进") }
            offset = page.offset
            pageNumber++
        }
        DynamicUpScanResult(newest, if (ids.isEmpty()) null else DynamicNotificationCandidates(ids, previews))
    } catch (e: CancellationException) {
        throw e
    } catch (e: NotificationSessionChanged) {
        throw e
    } catch (e: Exception) {
        DynamicUpScanResult(null, shouldRetry = e is IOException)
    }

    private suspend fun dynamicFollowingUsers(selfMid: Long): Map<Long, FollowingUser> {
        val users = linkedMapOf<Long, FollowingUser>()
        var page = 1
        var expectedTotal = 0
        while (true) {
            val response = fetch { source.followings(selfMid, page) }
            val before = users.size
            val rows = response.list.orEmpty()
            expectedTotal = maxOf(expectedTotal, response.total)
            for (user in rows) if (user.mid > 0L) users[user.mid] = user
            if (expectedTotal > 0 && users.size >= expectedTotal) break
            if (rows.size < 50) {
                check(expectedTotal == 0 || users.size >= expectedTotal) { localizedString(R.string.w14_msg_err_follow_incomplete, "关注列表返回不完整") }
                break
            }
            check(users.size > before) { localizedString(R.string.w14_msg_err_follow_stuck, "关注列表分页未推进") }
            page++
        }
        users.remove(selfMid)
        return users
    }

    suspend fun check(
        settings: MessageNotificationSettings,
        previous: AccountNotificationState,
        selfMid: Long,
        activeNotificationKeys: Set<String> = emptySet(),
    ): MessageNotificationCheckResult {
        if (!settings.enabled) return MessageNotificationCheckResult(previous, emptyList(), false)
        var state = previous
        var shouldRetry = false
        val notifications = mutableListOf<PendingMessageNotification>()
        val cancelNotificationKeys = mutableListOf<String>()
        var systemUnreadCount: Int? = null

        suspend fun category(id: String?, block: suspend () -> Unit): Boolean {
            val before = state
            val notificationCount = notifications.size
            val cancellationCount = cancelNotificationKeys.size
            try {
                block()
                if (id != null) state = state.copy(initialized = state.initialized + id)
                return true
            } catch (e: CancellationException) {
                throw e
            } catch (e: NotificationSessionChanged) {
                throw e
            } catch (e: Exception) {
                state = before
                notifications.subList(notificationCount, notifications.size).clear()
                cancelNotificationKeys.subList(cancellationCount, cancelNotificationKeys.size).clear()
                if (e is IOException) shouldRetry = true
                return false
            }
        }

        fun feed(id: String, unreadCount: Int, previousCount: Int?, notificationId: Int, route: String, title: String, text: (Int) -> String): Int {
            val count = unreadCount.coerceAtLeast(0)
            if (unreadCount == 0 && id in activeNotificationKeys) cancelNotificationKeys += id
            // A missing baseline (including after upgrading from ID-based polling) is silent.
            val increase = if (previousCount == null) 0 else (count - previousCount).coerceAtLeast(0)
            if (increase > 0) {
                notifications += PendingMessageNotification(id, notificationId, route, title, text(increase), "interactions")
            }
            return count
        }

        if (settings.notifyPrivateMessages) category("dm") {
            val sessions = fetch { source.sessions() }
            val activeSessions = activeNotificationKeys.asSequence()
                .filter { it.startsWith("dm:") && it != "dm:summary" }
                .map { it.removePrefix("dm:") }.toSet()
            val pending = LinkedHashSet(
                if ("dm:summary" in activeNotificationKeys) state.pendingPrivateSessionKeys + activeSessions
                else activeSessions
            )
            val currentSessions = sessions.associateBy(::sessionNotificationKey)
            // A notice can outlive the first 20 conversations; absence is not proof of a read.
            for (key in pending.toList()) {
                category(null) {
                    val session = currentSessions[key] ?: run {
                        val separator = key.lastIndexOf('_')
                        check(separator > 0) { localizedString(R.string.w14_msg_err_dm_id, "私信通知会话标识无效") }
                        fetch { source.sessionDetail(key.substring(0, separator).toLong(), key.substring(separator + 1).toInt()) }
                    }
                    if (session.unread_count == 0) {
                        cancelNotificationKeys += "dm:$key"
                        pending.remove(key)
                    }
                }
            }
            val fresh = if ("dm" in state.initialized) filterNewPrivateSessions(sessions, selfMid, state.sessionMsgKeys) else emptyList()
            for (session in fresh) pending += sessionNotificationKey(session)
            for (session in fresh.take(5)) {
                val message = checkNotNull(session.last_msg)
                val name = session.account_info?.name?.takeIf { it.isNotBlank() } ?: localizedString(R.string.w14_msg_dm_label, "私信")
                val prefix = if (session.unread_count > 1) localizedString(R.string.w14_msg_unread_prefix_fmt, "[${session.unread_count} 条新消息] ", session.unread_count) else ""
                val key = sessionNotificationKey(session)
                notifications += PendingMessageNotification(
                    "dm:$key", 6000 + ("${session.talker_id}:${session.session_type}".hashCode() and 0xFFFF),
                    ScreenRoutes.Chat.createRoute(session.talker_id, session.session_type, name), name,
                    prefix + MessagePreviewParser.parseSessionPreview(message.content, message.msg_type), "dm",
                )
            }
            if (fresh.size > 5) notifications += PendingMessageNotification(
                "dm:summary", 5106, ScreenRoutes.Inbox.route, localizedString(R.string.w14_msg_new_dm_title, "新私信"), localizedString(R.string.w14_msg_new_dm_summary_fmt, "有 ${fresh.size} 个会话发来新消息", fresh.size), "dm",
                isGroupSummary = true,
            )
            val keys = LinkedHashMap(state.sessionMsgKeys)
            for (session in sessions.asReversed()) {
                val message = session.last_msg ?: continue
                if (session.talker_id <= 0 || message.msg_key <= 0) continue
                val key = sessionNotificationKey(session)
                keys.remove(key)
                keys[key] = message.msg_key
                if (keys.size > 100) keys.entries.iterator().apply { next(); remove() }
            }
            state = state.copy(sessionMsgKeys = keys, pendingPrivateSessionKeys = pending)
        }
        if (settings.notifyReplies || settings.notifyAtMe || settings.notifyLikes || settings.notifySystemNotices) category(null) {
            // One read-only snapshot serves all enabled interaction categories. Failure rolls
            // back their baselines together without blocking private/system/dynamic/live checks.
            val unread = fetch { source.feedUnread() }
            systemUnreadCount = unread.sysMsg
            if (settings.notifySystemNotices && unread.sysMsg == 0 && "sysmsg" in activeNotificationKeys) {
                cancelNotificationKeys += "sysmsg"
            }
            state = state.copy(
                replyUnreadCount = if (settings.notifyReplies) {
                    feed("reply", unread.reply, state.replyUnreadCount,
                        5101, ScreenRoutes.ReplyMe.route, localizedString(R.string.w14_msg_reply_me, "回复我的")) { localizedString(R.string.w14_msg_new_replies_fmt, "你有 $it 条新回复", it) }
                } else state.replyUnreadCount,
                atUnreadCount = if (settings.notifyAtMe) {
                    feed("at", unread.at, state.atUnreadCount,
                        5102, ScreenRoutes.AtMe.route, localizedString(R.string.w14_msg_at_me, "@我")) { localizedString(R.string.w14_msg_new_mentions_fmt, "有 $it 条新消息提到你", it) }
                } else state.atUnreadCount,
                likeUnreadCount = if (settings.notifyLikes) {
                    feed("like", unread.like, state.likeUnreadCount,
                        5103, ScreenRoutes.LikeMe.route, localizedString(R.string.w14_msg_like_me, "收到的赞")) { localizedString(R.string.w14_msg_new_likes_fmt, "你的内容收到 $it 个新赞", it) }
                } else state.likeUnreadCount,
            )
        }
        if (settings.notifySystemNotices) category("sysmsg") {
            val items = fetch { source.systemNotices() }
            val known = state.seenSystemCursors.toHashSet()
            val latest = items.firstOrNull { it.cursor !in known }
            if ("sysmsg" in state.initialized && latest != null && systemUnreadCount != 0) notifications += PendingMessageNotification(
                "sysmsg", 5104, ScreenRoutes.SystemNotice.route, localizedString(R.string.w14_msg_sys_notice, "系统通知"), latest.title.ifBlank { latest.content }, "interactions",
            )
            state = state.copy(seenSystemCursors = mergeNotificationSeen(state.seenSystemCursors, items.map { it.cursor }, 100))
        }
        if (settings.notifyDynamicUpdates) category("dynamic") {
            val pending = LinkedHashMap(
                if ("dynamic:summary" in activeNotificationKeys) state.pendingDynamicIds
                else state.pendingDynamicIds.filterKeys { "dynamic:$it" in activeNotificationKeys }
            )
            // The full following set is required: an incomplete page must never look like an unfollow.
            val users = dynamicFollowingUsers(selfMid)
            val previousByUp = state.dynamicUpBaselines
            val retained = if (previousByUp.keys.all { it in users }) previousByUp
                else previousByUp.filterKeys { it in users }
            var safeProbe = "0"
            for (id in retained.values) if (isNewerDynamicNotificationId(id, safeProbe)) safeProbe = id
            val previousProbe = state.dynamicProbeBaseline
            var scanAll = users.isNotEmpty()
            if (scanAll && previousProbe != null) category(null) {
                // A failed probe must not block content or read-state reconciliation.
                scanAll = fetch { source.dynamicUpdateCount(previousProbe) } > 0
            }
            val baselines = LinkedHashMap(retained)
            val freshByUp = LinkedHashMap<Long, DynamicNotificationCandidates>()
            var complete = true
            val targets = when {
                scanAll -> users.keys.toList()
                retained.size == users.size -> emptyList()
                else -> users.keys.filterNot { it in retained }
            }
            if (targets.isNotEmpty()) {
                val nextIndex = AtomicInteger()
                val scans = arrayOfNulls<DynamicUpScanResult>(targets.size)
                coroutineScope {
                    // Fixed workers avoid allocating one coroutine per followed UP. Each UP owns
                    // its entire sequential page scan; transaction state is untouched until join.
                    repeat(minOf(MAX_DYNAMIC_NOTIFICATION_CONCURRENCY, targets.size)) {
                        launch {
                            try {
                                while (true) {
                                    ensureActive()
                                    val index = nextIndex.getAndIncrement()
                                    if (index >= targets.size) break
                                    val mid = targets[index]
                                    scans[index] = scanDynamicUp(mid, retained[mid], selfMid)
                                }
                            } catch (e: CancellationException) {
                                // A child cancellation alone does not cancel a launch-based scope.
                                this@coroutineScope.cancel(e)
                                throw e
                            }
                        }
                    }
                }
                // All writers have joined. Merge in following-list order, never completion order.
                for (index in targets.indices) {
                    val mid = targets[index]
                    val scan = checkNotNull(scans[index])
                    val baseline = scan.baseline
                    if (baseline == null) {
                        complete = false
                        if (scan.shouldRetry) shouldRetry = true
                    } else {
                        baselines[mid] = baseline
                        scan.candidates?.let { freshByUp[mid] = it }
                    }
                }
            }

            // A continuously unlit author dot is not evidence that a publication was read.
            // Arm cleanup per pending ID only after observing a lit dot for that notice.
            val redDotObservedIds = state.dynamicRedDotObservedIds
                .filterTo(linkedSetOf()) { it in pending }
            var authorUpdates: Map<Long, Boolean> = emptyMap()
            if (pending.isNotEmpty() || freshByUp.isNotEmpty()) category(null) {
                authorUpdates = fetch { source.dynamicAuthorUpdates() }
            }
            val pendingIterator = pending.entries.iterator()
            while (pendingIterator.hasNext()) {
                val (id, mid) = pendingIterator.next()
                if (authorUpdates[mid] == false && id in redDotObservedIds) {
                    cancelNotificationKeys += "dynamic:$id"
                    pendingIterator.remove()
                    redDotObservedIds.remove(id)
                }
            }
            val previews = ArrayList<DynamicItem>(MAX_DYNAMIC_NOTIFICATION_PREVIEWS)
            var freshCount = 0
            for ((mid, candidates) in freshByUp) {
                for (id in candidates.ids) pending[id] = mid
                freshCount += candidates.ids.size
                for (item in candidates.previews) addNewestDynamicNotificationPreview(previews, item)
            }
            // Include fresh notices only after cleanup, so this snapshot cannot cancel them.
            // Missing or failed snapshots retain previous evidence without arming new IDs.
            for ((id, mid) in pending) {
                if (authorUpdates[mid] == true) redDotObservedIds += id
            }
            state = state.copy(
                // Commit only IDs already known before this full scan. A post arriving between
                // two UP requests can be below the later UP's newest ID, so the end maximum is unsafe.
                dynamicProbeBaseline = when {
                    users.isEmpty() -> "0"
                    scanAll && complete -> safeProbe
                    else -> previousProbe
                },
                dynamicUpBaselines = baselines,
                pendingDynamicIds = pending,
                dynamicRedDotObservedIds = redDotObservedIds,
            )
            for (item in previews) {
                val route = resolveDynamicNotificationRoute(item) ?: continue
                val author = item.modules.module_author?.name.orEmpty().ifBlank {
                    item.modules.module_author?.mid?.let { users[it]?.uname }.orEmpty().ifBlank { localizedString(R.string.w14_msg_followed_up, "关注的 UP 主") }
                }
                val archive = item.modules.module_dynamic?.major?.archive
                notifications += PendingMessageNotification(
                    "dynamic:${item.id_str}", 8000 + (item.id_str.hashCode() and 0xFFFF), route,
                    if (archive != null) localizedString(R.string.w14_msg_posted_new_video_fmt, "$author 发布了新视频", author) else localizedString(R.string.w14_msg_posted_new_dyn_fmt, "$author 发布了新动态", author), dynamicNotificationText(item), "dynamic",
                )
            }
            if (freshCount > MAX_DYNAMIC_NOTIFICATION_PREVIEWS) notifications += PendingMessageNotification(
                "dynamic:summary", 5105, ScreenRoutes.Dynamic.route, localizedString(R.string.w14_msg_follow_updates_title, "关注更新"), localizedString(R.string.w14_msg_follow_updates_summary_fmt, "有 $freshCount 条关注更新", freshCount), "dynamic",
                isGroupSummary = true,
            )
        }
        if (settings.notifyLiveAlerts) category("live") {
            val living = linkedMapOf<Long, FollowedLiveRoom>()
            var complete = false
            for (page in 1..10) {
                val data = fetch { source.followedLive(page) }
                val rooms = data.list.orEmpty()
                for (room in rooms) if (room.liveStatus == 1) living.putIfAbsent(room.roomid, room)
                if (rooms.isEmpty() || data.livingNum == 0 || data.livingNum?.let { living.size >= it } == true ||
                    (data.pageinfo?.total_page?.let { it > 0 && page >= it } == true)) {
                    complete = true
                    break
                }
            }
            val (fresh, current) = resolveLiveSessionTransitions(living.values.toList(), state.liveSessions, "live" in state.initialized)
            for (room in fresh.take(5)) notifications += PendingMessageNotification(
                "live:${room.uid}", 7000 + (room.uid % 100000).toInt(),
                ScreenRoutes.Live.createRoute(room.roomid, room.title, room.uname), localizedString(R.string.w14_msg_live_alert_title, "开播提醒"),
                localizedString(R.string.w14_msg_live_now_fmt, "${room.uname} 正在直播", room.uname) + if (room.title.isBlank()) "" else "：${room.title}", "live",
            )
            // Hitting the page bound is not an offline transition for rooms outside the scan.
            state = state.copy(liveSessions = if (complete) current else state.liveSessions + current)
        }
        return MessageNotificationCheckResult(state, notifications, shouldRetry, cancelNotificationKeys.toSet())
    }
}

internal class MessageNotificationChecker(private val context: Context) {
    companion object {
        // Only accessed while holding MessageNotificationTransaction.
        private var verifiedSession: Pair<Long, String>? = null
    }

    suspend fun runCheck(): Boolean = MessageNotificationTransaction.withLock(context) {
        val settings = MessageNotificationSettingsStore.getSettings(context).first()
        if (!settings.enabled || !MessageNotificationNotifier.canPost(context)) return@withLock true
        val remoteSession = isMessageNotificationProcess(context)
        if (remoteSession) TokenManager.refreshServiceSession(context) else TokenManager.awaitRestore()
        val mid = TokenManager.midCache?.takeIf { it > 0 } ?: return@withLock true
        val session = TokenManager.sessDataCache?.takeIf { it.isNotBlank() } ?: return@withLock true
        fun isSameSession() = TokenManager.midCache == mid && TokenManager.sessDataCache == session
        // Login's cookie and profile saves can be separate. Do not pair a new cookie with
        // a previous account's MID while that transition is being persisted.
        if (remoteSession && verifiedSession != (mid to session)) {
            val response = NetworkModule.api.getNavInfo()
            TokenManager.refreshServiceSession(context)
            if (!isSameSession()) return@withLock true
            if (response.code != 0 || response.data?.isLogin != true || response.data?.mid != mid) {
                return@withLock false
            }
            verifiedSession = mid to session
        }
        if (MessageNotificationStateStore.checkedRecently(context, mid)) return@withLock true
        val result = try {
            MessageNotificationPoller(NetworkMessageNotificationSource) {
                if (remoteSession) TokenManager.refreshServiceSession(context)
                if (!isSameSession()) throw NotificationSessionChanged()
            }.check(
                settings, MessageNotificationStateStore.getState(context, mid), mid,
                MessageNotificationNotifier.activeMessageKeys(context, mid),
            )
        } catch (_: NotificationSessionChanged) {
            return@withLock true
        }
        if (remoteSession) TokenManager.refreshServiceSession(context)
        if (!isSameSession() || MessageNotificationSettingsStore.getSettings(context).first() != settings ||
            !MessageNotificationNotifier.canPost(context)) return@withLock true
        MessageNotificationStateStore.putState(context, mid, result.state)
        val smallIconRes = com.android.purebilibili.core.notification.resolveCurrentAppNotificationSmallIconRes(context)
        MessageNotificationNotifier.postAll(context, mid, result, ::isSameSession, smallIconRes)
        if (!result.shouldRetry) MessageNotificationStateStore.markChecked(context, mid)
        !result.shouldRetry
    }
}
