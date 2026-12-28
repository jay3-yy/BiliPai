package com.android.purebilibili.feature.comment

import com.android.purebilibili.feature.video.viewmodel.filteredSubReplies

import android.net.Uri
import androidx.paging.LoadState
import androidx.paging.PagingConfig
import com.android.purebilibili.core.paging.ForwardPagingSession
import com.android.purebilibili.feature.video.viewmodel.mergeSentSubReplies
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.CommentFraudStatus
import com.android.purebilibili.data.repository.CommentFraudRepository
import com.android.purebilibili.data.model.response.ReplyControl
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.repository.CommentRepository
import com.android.purebilibili.feature.video.viewmodel.CommentComposerDraft
import com.android.purebilibili.feature.video.viewmodel.CommentMention
import com.android.purebilibili.feature.video.viewmodel.mentionIdsFor
import com.android.purebilibili.feature.video.viewmodel.resolveCommentReplyMessage
import com.android.purebilibili.feature.video.viewmodel.CommentComposerDraftState
import com.android.purebilibili.feature.video.viewmodel.commentComposerDraftKey
import com.android.purebilibili.feature.video.viewmodel.hasUnavailableFloor
import com.android.purebilibili.feature.video.viewmodel.SubReplySortMode
import com.android.purebilibili.feature.video.viewmodel.SubReplyPageRequest
import com.android.purebilibili.feature.video.viewmodel.SubReplyUiState
import com.android.purebilibili.feature.video.viewmodel.resetForSort
import com.android.purebilibili.feature.video.viewmodel.resolveRoutedCommentRootReply
import com.android.purebilibili.feature.video.viewmodel.resolveSubReplyLoadedTotalCount
import com.android.purebilibili.feature.video.viewmodel.resolveSubReplyRemoteTotalCount
import com.android.purebilibili.feature.video.viewmodel.resolveSentSubReply
import com.android.purebilibili.feature.video.viewmodel.withSentSubReply
import com.android.purebilibili.feature.video.viewmodel.shouldApplySentSubReplyResult
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.android.purebilibili.R

data class CommentDetailFraudResult(
    val rpid: Long,
    val oid: Long,
    val type: Int,
    val message: String,
    val status: CommentFraudStatus
)

class CommentDetailViewModel : ViewModel() {
    private val _subReplyState = MutableStateFlow(SubReplyUiState())
    val subReplyState = _subReplyState.filteredSubReplies(viewModelScope)

    private val _likedComments = MutableStateFlow<ImmutableSet<Long>>(persistentSetOf())
    val likedComments = _likedComments.asStateFlow()

    private val _hatedComments = MutableStateFlow<ImmutableSet<Long>>(persistentSetOf())
    val hatedComments = _hatedComments.asStateFlow()

    private val _showCommentInput = MutableStateFlow(false)
    val showCommentInput = _showCommentInput.asStateFlow()

    private val _replyingTo = MutableStateFlow<ReplyItem?>(null)
    val replyingTo = _replyingTo.asStateFlow()

    private val _composerDrafts = MutableStateFlow(CommentComposerDraftState())
    val composerDrafts = _composerDrafts.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending = _isSending.asStateFlow()

    private val _fraudResult = MutableStateFlow<CommentDetailFraudResult?>(null)
    val fraudResult = _fraudResult.asStateFlow()
    private var fraudCheckJob: Job? = null

    fun checkCommentFraud(reply: ReplyItem) {
        val oid = currentOid
        val type = currentType
        val identity = accountIdentity.value
        if (oid <= 0L || reply.rpid <= 0L) return
        fraudCheckJob?.cancel()
        _fraudResult.value = null
        fraudCheckJob = viewModelScope.launch {
            CommentRepository.checkCommentStatus(
                aid = oid,
                rpid = reply.rpid,
                rootId = reply.root,
                type = type,
            ).onSuccess { status ->
                if (accountIdentity.value != identity || currentOid != oid || currentType != type) return@onSuccess
                CommentFraudRepository.saveRecord(
                    rpid = reply.rpid,
                    oid = oid,
                    type = type,
                    root = reply.root,
                    uid = reply.mid,
                    message = reply.content.message,
                    status = status,
                    initialStatus = null
                )
                _fraudResult.value = CommentDetailFraudResult(reply.rpid, oid, type, reply.content.message, status)
            }
        }
    }

    fun dismissFraudResult() {
        _fraudResult.value = null
    }

    private var currentOid: Long = 0L
    private var currentType: Int = 1
    private var currentRootId: Long = 0L
    private var currentTargetReplyId: Long = 0L
    private var subReplyLoadJob: Job? = null
    private var threadSession = 0L
    private var pagingSession: ForwardPagingSession<SubReplyPageRequest, SubReplyPageChunk>? = null
    private var dialogPagingSession: CommentPagingSession? = null
    private var dialogLoadJob: Job? = null
    private var sentReplyStore: SentCommentReplyStore? = null
    private val accountIdentity = TokenManager.accountIdentity
    private var currentAccount = accountIdentity.value

    init {
        viewModelScope.launch {
            accountIdentity.collect { account ->
                if (account != currentAccount) {
                    val oid = currentOid
                    val rootId = currentRootId
                    val type = currentType
                    val target = currentTargetReplyId
                    val wasVisible = _subReplyState.value.visible
                    close()
                    currentAccount = account
                    _subReplyState.value = SubReplyUiState()
                    if (wasVisible && oid > 0L && (rootId > 0L || target > 0L)) loadInitial(oid, rootId, type, target)
                }
            }
        }
    }

    fun close() {
        threadSession++
        subReplyLoadJob?.cancel()
        dialogLoadJob?.cancel()
        pagingSession = null
        dialogPagingSession = null
        sentReplyStore = null
        fraudCheckJob?.cancel()
        _fraudResult.value = null
        _composerDrafts.update { it.reset() }
        hideReplyInput()
        _isSending.value = false
        _likedComments.value = persistentSetOf()
        _hatedComments.value = persistentSetOf()
        // Successful sends and deletions remain in the subject store across UI sessions.
        _subReplyState.update { SubReplyUiState(totalCount = it.totalCount) }
    }

    fun loadInitial(
        oid: Long,
        rootId: Long,
        type: Int = 1,
        targetReplyId: Long = 0L
    ) {
        if (oid <= 0L || (rootId <= 0L && targetReplyId <= 0L)) {
            close()
            _subReplyState.value = SubReplyUiState(visible = true, error = com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_invalid_params) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_invalid_params) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_invalid_params) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_invalid_params) ?: "评论定位参数无效", isEnd = true)
            return
        }
        if (currentAccount == accountIdentity.value &&
            currentOid == oid && currentRootId == rootId && currentType == type &&
            currentTargetReplyId == targetReplyId &&
            _subReplyState.value.visible &&
            (_subReplyState.value.isLoading ||
                ((_subReplyState.value.rootReply != null || _subReplyState.value.items.isNotEmpty()) &&
                    _subReplyState.value.error == null))
        ) {
            return
        }

        if (currentAccount != accountIdentity.value ||
            currentOid != oid || currentRootId != rootId || currentType != type
        ) {
            _subReplyState.value = SubReplyUiState()
        }
        close()
        currentAccount = accountIdentity.value
        currentOid = oid
        currentType = type
        currentRootId = rootId
        currentTargetReplyId = targetReplyId
        val store = SentCommentReplyStores.forSubject(oid, type)
        sentReplyStore = store
        if (targetReplyId <= 0L && store.isRootRemoved(rootId)) {
            _subReplyState.value = SubReplyUiState(visible = true, error = com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_deleted) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_deleted) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_deleted) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_deleted) ?: "评论已删除", isEnd = true)
            return
        }

        val localItems = store.repliesFor(rootId).toImmutableList()
        val localRoot = store.rootFor(rootId)
        _subReplyState.update { prev ->
            SubReplyUiState(
                visible = true,
                rootReply = localRoot,
                items = localItems,
                baseItems = localItems,
                totalCount = maxOf(prev.totalCount, localRoot?.count ?: 0, localRoot?.rcount ?: 0, localItems.size),
                isLoading = true,
                error = null,
                targetReplyId = targetReplyId
            )
        }

        startSubReplyPaging()
    }

    fun setSortMode(mode: SubReplySortMode) {
        val state = _subReplyState.value
        if (!state.visible || (state.rootReply == null && !state.isLoading) || state.sortMode == mode) return
        subReplyLoadJob?.cancel()
        val localItems = sentReplyStore?.repliesFor(currentRootId).orEmpty().toImmutableList()
        _subReplyState.update { it.resetForSort(mode).copy(items = localItems, baseItems = localItems) }
        startSubReplyPaging()
    }

    fun refresh() {
        val state = _subReplyState.value
        if (!state.visible || currentOid <= 0L || currentRootId <= 0L || state.isRefreshing) return
        // A conversation with a complete floor refreshes itself; without one, retry the full floor.
        val anchor = state.conversationAnchor.takeUnless { state.hasUnavailableFloor }
        dialogPagingSession = null
        dialogLoadJob?.cancel()
        _subReplyState.update { current ->
            current.copy(
                isLoading = true, isRefreshing = true, error = null,
                conversationAnchor = anchor,
                targetReplyId = if (current.hasUnavailableFloor) current.targetReplyId else 0L,
            )
        }
        if (anchor != null) {
            loadConversationReplies(anchor, page = 1)
        } else {
            startSubReplyPaging()
        }
    }

    fun loadMore() {
        val state = _subReplyState.value
        if (state.isLoading) return
        if (state.conversationAnchor != null) {
            if (!state.isEnd || state.error != null) dialogPagingSession?.loadMore()
            return
        }
        if (state.error != null) {
            if (pagingSession != null) pagingSession?.retry() else startSubReplyPaging()
            return
        }
        if (state.rootReply == null) return
        if (pagingSession == null) {
            // Returning from a conversation dropped the session; reload from the first page.
            _subReplyState.update { it.copy(isLoading = true, error = null) }
            startSubReplyPaging()
            return
        }
        if (!state.isEnd) pagingSession?.append()
    }

    private fun startSubReplyPaging() {
        val sortMode = _subReplyState.value.sortMode
        val target = _subReplyState.value.targetReplyId
        val oid = currentOid
        val rootId = currentRootId
        var threadRootId = rootId
        val type = currentType
        val seedRoot = _subReplyState.value.rootReply
        val account = currentAccount
        val sessionId = threadSession
        val store = sentReplyStore ?: return
        subReplyLoadJob?.cancel()
        var appliedPages = 0
        lateinit var session: ForwardPagingSession<SubReplyPageRequest, SubReplyPageChunk>
        session = ForwardPagingSession(
            config = PagingConfig(pageSize = 1, initialLoadSize = 1, prefetchDistance = 1, enablePlaceholders = false),
            sourceFactory = {
                var resolvedRoot = seedRoot
                subReplyPagingSource { request ->
                    val data = CommentRepository.getMobileSortedSubCommentsForSubject(applyDisplayFilter = false,
                        oid = oid, type = type, rootId = threadRootId, mode = sortMode.apiMode,
                        paginationOffset = request.offset,
                        targetReplyId = store.remoteTargetReplyId(rootId, target).takeIf { request.page == 1 } ?: 0L
                    ).getOrThrow()
                    currentCoroutineContext().ensureActive()
                    if (data.resolvedRootId > 0) threadRootId = data.resolvedRootId
                    check(data.root?.let { it.rpid == threadRootId } != false) { com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_subreply_mismatch) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_subreply_mismatch) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_subreply_mismatch) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_subreply_mismatch) ?: "回复楼层不匹配，请重试" }
                    resolvedRoot = resolveRoutedCommentRootReply(emptyList(), data, threadRootId) ?: resolvedRoot
                    check(resolvedRoot != null || data.isTargetOnly) { com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_deleted_or_hidden) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_deleted_or_hidden) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_deleted_or_hidden) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_deleted_or_hidden) ?: "评论可能已被删除或不可见" }
                    data
                }
            },
            onChanged = { pages, states ->
                if (pagingSession === session && threadSession == sessionId && accountIdentity.value == account &&
                    currentOid == oid && (currentRootId == rootId || currentRootId == threadRootId) && currentType == type && states != null &&
                    _subReplyState.value.conversationAnchor == null
                ) {
                    val failure = (states.refresh as? LoadState.Error)?.error ?: (states.append as? LoadState.Error)?.error
                    val ready = states.refresh is LoadState.NotLoading && pages.size > appliedPages
                    if (ready) {
                        currentRootId = threadRootId
                        currentTargetReplyId = pages.first().data.resolvedTargetReplyId.takeIf { it > 0L }
                            ?: target.takeIf { it != threadRootId } ?: 0L
                    }
                    var recoveredConversationTarget: ReplyItem? = null
                    _subReplyState.update { current ->
                        var next = current
                        if (ready) {
                            val last = pages.last()
                            val remoteRoot = resolveRoutedCommentRootReply(emptyList(), last.data, threadRootId)
                                ?: current.rootReply?.takeIf { it.rpid == threadRootId } ?: seedRoot?.takeIf { it.rpid == threadRootId }
                            val root = remoteRoot?.let { store.merge(listOf(it)).firstOrNull { reply -> reply.rpid == threadRootId } }
                            if (root != null || last.data.isTargetOnly) {
                                // Rebuild from server pages, never from items carrying a local overlay.
                                val remoteItems = pages.flatMap { it.data.replies.orEmpty() }
                                    .filterNot { store.isReplyRemoved(it.rpid) }
                                val items = mergeSentSubReplies(
                                    remoteItems,
                                    store.repliesFor(threadRootId).filterNot { store.isReplyRemoved(it.rpid) }
                                )
                                val total = if (last.data.isTargetOnly) 0 else resolveSubReplyLoadedTotalCount(
                                    rootReply = root, loadedReplyCount = items.size,
                                    remoteReplyCount = resolveSubReplyRemoteTotalCount(last.data, root),
                                    previousTotalCount = if (current.rootReply == null || current.threadRootId != threadRootId) 0 else current.totalCount
                                )
                                next = current.copy(
                                    visible = true, rootReply = root,
                                    upMid = last.data.upper?.mid?.takeIf { it > 0L } ?: current.upMid,
                                    targetReplyId = pages.first().data.resolvedTargetReplyId.takeIf { it > 0L } ?: target.takeIf { it != threadRootId } ?: 0L,
                                    items = items.toImmutableList(), baseItems = items.toImmutableList(),
                                    totalCount = total, page = last.request.page, basePage = last.request.page,
                                    grpcNextOffset = last.data.grpcNextOffset, baseGrpcNextOffset = last.data.grpcNextOffset,
                                    retryRequest = null
                                )
                                // An unreadable floor falls back to the recovered target's conversation.
                                recoveredConversationTarget = if (root == null) {
                                    items.firstOrNull { it.rpid == next.targetReplyId }
                                } else null
                            }
                        }
                        next.copy(
                            isLoading = states.refresh is LoadState.Loading || states.append is LoadState.Loading,
                            isRefreshing = current.isRefreshing && states.refresh is LoadState.Loading,
                            isEnd = states.append.endOfPaginationReached,
                            baseIsEnd = states.append.endOfPaginationReached,
                            error = failure?.let { it.message ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_replies_load_failed) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_replies_load_failed) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_replies_load_failed) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_replies_load_failed) ?: "回复加载失败" },
                        )
                    }
                    // An unreadable floor opens the recovered target's conversation instead of a bare target.
                    recoveredConversationTarget?.let(::openConversation)
                    if (ready) appliedPages = pages.size
                }
            }
        )
        pagingSession = session
        subReplyLoadJob = viewModelScope.launch { session.run() }
    }

    fun openConversation(reply: ReplyItem) {
        val snapshot = _subReplyState.value
        if (!snapshot.visible || reply.root <= 0L || reply.dialog <= 0L ||
            reply.parent == reply.root || reply.root != snapshot.threadRootId
        ) return
        val dialogId = reply.dialog
        val parentId = reply.parent
        val anchorId = reply.rpid
        dialogPagingSession = null
        _subReplyState.update { current ->
            if (!current.visible || reply.root != current.threadRootId) return@update current
            val baseItems = if (current.conversationAnchor == null) current.items else current.baseItems
            val localItems = baseItems.filter { candidate ->
                candidate.rpid == anchorId ||
                    (dialogId > 0 && (
                        candidate.dialog == dialogId ||
                            candidate.rpid == dialogId ||
                            candidate.parent == dialogId
                        )) ||
                    (parentId > 0 && (
                        candidate.rpid == parentId ||
                            candidate.parent == parentId
                        ))
            }.ifEmpty { listOf(reply) }.distinctBy { it.rpid }
            current.copy(
                items = localItems.toImmutableList(),
                baseItems = baseItems.toImmutableList(),
                basePage = current.page,
                baseIsEnd = current.isEnd,
                baseGrpcNextOffset = current.grpcNextOffset,
                conversationAnchor = reply,
                page = 1,
                isEnd = false,
                isLoading = true,
                isRefreshing = false,
                retryRequest = null,
                error = null,
                grpcNextOffset = null,
            )
        }
        loadConversationReplies(reply, page = 1)
    }

    fun closeConversation() {
        val current = _subReplyState.value
        if (current.conversationAnchor == null) return
        dialogPagingSession = null
        dialogLoadJob?.cancel()
        if (current.rootReply == null) {
            close()
            return
        }
        _subReplyState.update { state ->
            if (state.conversationAnchor == null) state
            else state.copy(
                items = state.baseItems,
                page = state.basePage,
                isEnd = state.baseIsEnd,
                grpcNextOffset = state.baseGrpcNextOffset,
                conversationAnchor = null,
                isLoading = false,
                isRefreshing = false,
                retryRequest = null,
                error = null,
            )
        }
    }

    private fun loadConversationReplies(anchorReply: ReplyItem, page: Int) {
        val rootId = anchorReply.root
        val dialogId = anchorReply.dialog
        if (rootId <= 0L || dialogId <= 0L || anchorReply.parent == rootId) return
        val oid = currentOid
        val type = currentType
        if (oid <= 0L || type <= 0 || currentRootId != rootId) return
        val sessionId = threadSession
        val account = currentAccount
        dialogLoadJob?.cancel()
        var remoteItems = if (page > 1) {
            _subReplyState.value.items.filter { it.rpid !in (sentReplyStore?.repliesFor(rootId)?.map { it.rpid }?.toSet() ?: emptySet()) }
        } else emptyList()
        lateinit var session: CommentPagingSession
        session = CommentPagingSession(
            initial = CommentPageRequest(page = page, offset = null), mainList = false,
            load = { request ->
                CommentRepository.getDialogCommentsForSubject(applyDisplayFilter = false,
                    oid = oid, type = type, rootId = rootId, dialogId = dialogId,
                    page = request.page, paginationOffset = request.offset
                ).getOrThrow()
            },
            onPage = { request, data ->
                if (dialogPagingSession === session && threadSession == sessionId &&
                    accountIdentity.value == account && _subReplyState.value.conversationAnchor?.let { it.rpid } == anchorReply.rpid
                ) {
                    val newItems = data.replies.orEmpty()
                    val nextOffset = data.grpcNextOffset.takeIf { it.isNotBlank() }
                    remoteItems = if (request.page == 1) newItems else remoteItems + newItems
                    val snapshotRemote = remoteItems
                    _subReplyState.update { current ->
                        if (current.conversationAnchor?.rpid != anchorReply.rpid) return@update current
                        // DialogList can omit the known target from its first page.
                        val knownTarget = if (current.rootReply == null) anchorReply else null
                        val updatedItems = mergeSentSubReplies(snapshotRemote, listOfNotNull(knownTarget))
                            .filterNot { sentReplyStore?.isReplyRemoved(it.rpid) == true }
                        current.copy(
                            items = updatedItems.ifEmpty { current.items }.toImmutableList(),
                            isLoading = false,
                            isRefreshing = false,
                            page = request.page,
                            isEnd = data.cursor.isEnd,
                            error = null,
                            retryRequest = null,
                            grpcNextOffset = nextOffset,
                        )
                    }
                }
            },
            onState = { loading, end, failure ->
                if (dialogPagingSession === session && threadSession == sessionId &&
                    accountIdentity.value == account && _subReplyState.value.conversationAnchor?.let { it.rpid } == anchorReply.rpid
                ) {
                    _subReplyState.update {
                        it.copy(
                            isLoading = loading,
                            isRefreshing = it.isRefreshing && loading,
                            isEnd = end,
                            error = failure?.let { error -> error.message ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_conversation_load_failed) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_conversation_load_failed) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_conversation_load_failed) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_conversation_load_failed) ?: "对话加载失败" },
                        )
                    }
                }
            },
        )
        dialogPagingSession = session
        dialogLoadJob = viewModelScope.launch { session.run() }
    }

    fun showReplyInput(reply: ReplyItem? = null) {
        _composerDrafts.update { it.open() }
        _replyingTo.value = reply ?: _subReplyState.value.rootReply
        _showCommentInput.value = true
    }

    fun hideReplyInput() {
        _showCommentInput.value = false
        _replyingTo.value = null
    }

    fun updateCommentDraft(
        sessionId: Long,
        replyRpid: Long?,
        text: String,
        imageUris: List<Uri>,
        syncToDynamic: Boolean,
        mentions: List<CommentMention> = emptyList(),
    ) {
        val immutableUris = imageUris.toImmutableList()
        _composerDrafts.update {
            it.update(sessionId, replyRpid, CommentComposerDraft(text, immutableUris, syncToDynamic, mentions))
        }
    }

    fun sendReply(
        message: String,
        pictures: List<Uri> = emptyList(),
        syncToDynamic: Boolean = false,
        onSuccess: () -> Unit = {}
    ) {
        if (_isSending.value || currentAccount != accountIdentity.value) return
        val rootReply = _subReplyState.value.rootReply
        val rootId = currentRootId
        if (rootId <= 0L) return
        val replying = _replyingTo.value ?: rootReply ?: return
        // B 站 /x/v2/reply/add 要求楼中楼回复同时携带非零 root 与 parent；
        // 回复主评论本身时 parent 必须等于 rootId（传 0 会被服务端当作主评论区一级评论）。
        val parentId = replying.rpid.takeIf { it > 0L } ?: rootId
        val oid = currentOid
        val type = currentType
        val sendSession = threadSession
        val sendAccount = currentAccount
        val store = sentReplyStore ?: return
        val sendDraftSession = _composerDrafts.value.sessionId
        val sendDraftReplyRpid = replying.rpid
        val sentDraft = _composerDrafts.value.drafts[commentComposerDraftKey(sendDraftReplyRpid)]
        _isSending.value = true

        viewModelScope.launch {
            // Bind the result to the thread that opened this composer, not the current destination.
            CommentRepository.addCommentForSubject(
                atNameToMid = sentDraft.mentionIdsFor(message),
                oid = oid, type = type, root = rootId,
                message = resolveCommentReplyMessage(message, replying.member.uname, replying.root),
                parent = parentId, syncToDynamic = syncToDynamic
            ).onSuccess { newReply ->
                if (currentOid == oid && currentType == type && currentRootId == rootId &&
                    threadSession == sendSession && accountIdentity.value == sendAccount
                ) {
                    _isSending.value = false
                }
                if (currentOid != oid || currentType != type || accountIdentity.value != sendAccount ||
                    !shouldApplySentSubReplyResult(
                        rootId, sendSession, threadSession, _subReplyState.value
                    )
                ) return@onSuccess
                _composerDrafts.update {
                    it.complete(sendDraftSession, sendDraftReplyRpid, sentDraft)
                }
                if (_composerDrafts.value.sessionId == sendDraftSession) {
                    hideReplyInput()
                }
                if (newReply != null) {
                    if (store.isReplyRemoved(newReply.rpid) || store.isRootRemoved(rootId)) return@onSuccess
                    val resolvedReply = resolveSentSubReply(
                        newReply, rootId, parentId, replying, oid = oid, replyType = type
                    )
                    store.record(resolvedReply, listOfNotNull(rootReply))
                    _subReplyState.update {
                        it.withSentSubReply(resolvedReply, conversationItemsAreFiltered = false)
                    }
                } else {
                    startSubReplyPaging()
                }
                if (_composerDrafts.value.sessionId == sendDraftSession) {
                    onSuccess()
                }
            }.onFailure {
                if (currentOid == oid && currentType == type && currentRootId == rootId &&
                    threadSession == sendSession && accountIdentity.value == sendAccount
                ) {
                    _isSending.value = false
                }
            }
        }
    }

    fun likeComment(rpid: Long, onConfirmed: (Boolean) -> Unit = {}) {
        val isCurrentlyLiked = _likedComments.value.contains(rpid)
        val oid = currentOid
        val type = currentType
        val session = threadSession
        val account = accountIdentity.value
        _likedComments.update {
            if (isCurrentlyLiked) it.toPersistentSet().remove(rpid) else it.toPersistentSet().add(rpid)
        }
        if (!isCurrentlyLiked) {
            _hatedComments.update { it.toPersistentSet().remove(rpid) }
        }
        viewModelScope.launch {
            val result = CommentRepository.likeCommentForSubject(oid, type, rpid, !isCurrentlyLiked)
            (result.exceptionOrNull() as? kotlinx.coroutines.CancellationException)?.let { throw it }
            if (threadSession != session || accountIdentity.value != account) return@launch
            result.onSuccess {
                onConfirmed(!isCurrentlyLiked)
            }.onFailure {
                _likedComments.update {
                    if (isCurrentlyLiked) it.toPersistentSet().add(rpid) else it.toPersistentSet().remove(rpid)
                }
            }
        }
    }

    fun hateComment(rpid: Long) {
        val isCurrentlyHated = _hatedComments.value.contains(rpid)
        val oid = currentOid
        val type = currentType
        _hatedComments.update {
            if (isCurrentlyHated) it.toPersistentSet().remove(rpid) else it.toPersistentSet().add(rpid)
        }
        if (!isCurrentlyHated) {
            _likedComments.update { it.toPersistentSet().remove(rpid) }
        }
        viewModelScope.launch {
            CommentRepository.hateCommentForSubject(oid, type, rpid, !isCurrentlyHated).onFailure { error ->
                if (error is kotlinx.coroutines.CancellationException) throw error
                _hatedComments.update {
                    if (isCurrentlyHated) it.toPersistentSet().add(rpid) else it.toPersistentSet().remove(rpid)
                }
            }
        }
    }

    fun deleteComment(rpid: Long) {
        val oid = currentOid
        val type = currentType
        val session = threadSession
        val account = currentAccount
        val store = sentReplyStore ?: return
        viewModelScope.launch {
            CommentRepository.deleteCommentForSubject(oid, type, rpid).onSuccess {
                if (session != threadSession || currentOid != oid || currentType != type ||
                    accountIdentity.value != account
                ) return@onSuccess
                val state = _subReplyState.value
                if (rpid == currentRootId ||
                    (state.rootReply == null && state.items.isNotEmpty() && state.items.all { it.rpid == rpid })
                ) {
                    if (rpid == currentRootId) store.removeRoot(rpid) else store.removeReply(currentRootId, rpid)
                    close()
                    _subReplyState.value = SubReplyUiState(visible = true, error = com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_deleted) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_deleted) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_deleted) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_deleted) ?: "评论已删除", isEnd = true)
                    return@onSuccess
                }
                if (store.isReplyRemoved(rpid)) return@onSuccess
                store.removeReply(currentRootId, rpid)
                _subReplyState.update { current ->
                    current.copy(
                        items = current.items.filterNot { it.rpid == rpid }.toImmutableList(),
                        baseItems = current.baseItems.filterNot { it.rpid == rpid }.toImmutableList(),
                        conversationAnchor = current.conversationAnchor?.takeUnless { it.rpid == rpid },
                        totalCount = (current.totalCount - 1).coerceAtLeast(0)
                    )
                }
            }
        }
    }

    fun startDissolve(rpid: Long) {
        _subReplyState.update { it.copy(dissolvingIds = (it.dissolvingIds + rpid).toPersistentSet()) }
    }

    fun reportComment(
        rpid: Long,
        reason: Int,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) {
        val oid = currentOid
        val type = currentType
        if (oid <= 0L || rpid <= 0L) {
            onResult(false, com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_missing_params) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_missing_params) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_missing_params) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_missing_params) ?: "无法确定评论参数")
            return
        }
        viewModelScope.launch {
            CommentRepository.reportCommentForSubject(
                oid = oid,
                type = type,
                rpid = rpid,
                reason = reason,
            ).fold(
                onSuccess = { onResult(true, com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_report_success) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_report_success) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_report_success) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_report_success) ?: "举报成功") },
                onFailure = {
                    if (it is kotlinx.coroutines.CancellationException) throw it
                    onResult(false, it.message ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_report_failed) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_report_failed) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_report_failed) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_report_failed) ?: "举报失败")
                },
            )
        }
    }

    fun toggleTopComment(
        reply: ReplyItem,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) {
        val oid = currentOid
        val type = currentType
        if (oid <= 0L || reply.rpid <= 0L) {
            onResult(false, com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_missing_params) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_missing_params) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_missing_params) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_comment_missing_params) ?: "无法确定评论参数")
            return
        }
        val isCurrentlyTop = reply.replyControl?.isUpTop == true
        val session = threadSession
        val account = currentAccount
        viewModelScope.launch {
            CommentRepository.setCommentTopForSubject(
                oid = oid,
                type = type,
                rpid = reply.rpid,
                isCurrentlyTop = isCurrentlyTop,
            ).fold(
                onSuccess = {
                    if (session == threadSession && currentOid == oid && currentType == type &&
                        accountIdentity.value == account
                    ) {
                        _subReplyState.update { state ->
                            if (state.rootReply?.rpid == reply.rpid) {
                                val updatedControl = (state.rootReply.replyControl ?: ReplyControl()).copy(
                                    isUpTop = !isCurrentlyTop
                                )
                                state.copy(rootReply = state.rootReply.copy(replyControl = updatedControl))
                            } else state
                        }
                    }
                    onResult(true, com.android.purebilibili.core.network.NetworkModule.appContext?.getString(if (isCurrentlyTop) R.string.w10v_pin_removed else R.string.w10v_pinned) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(if (isCurrentlyTop) R.string.w10v_pin_removed else R.string.w10v_pinned) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(if (isCurrentlyTop) R.string.w10v_pin_removed else R.string.w10v_pinned) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(if (isCurrentlyTop) R.string.w10v_pin_removed else R.string.w10v_pinned) ?: if (isCurrentlyTop) "已取消置顶" else "已置顶")
                },
                onFailure = {
                    if (it is kotlinx.coroutines.CancellationException) throw it
                    onResult(false, it.message ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_pin_failed) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_pin_failed) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_pin_failed) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(R.string.w10v_pin_failed) ?: "置顶操作失败")
                },
            )
        }
    }
}
