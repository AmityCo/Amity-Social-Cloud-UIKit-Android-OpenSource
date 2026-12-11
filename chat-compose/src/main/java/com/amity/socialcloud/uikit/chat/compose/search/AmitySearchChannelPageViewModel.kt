package com.amity.socialcloud.uikit.chat.compose.search

import androidx.lifecycle.viewModelScope
import com.amity.socialcloud.sdk.api.chat.AmityChatClient
import com.amity.socialcloud.sdk.api.core.AmityCoreClient
import com.amity.socialcloud.sdk.model.chat.channel.AmityChannel
import com.amity.socialcloud.sdk.model.chat.member.AmityChannelMember
import com.amity.socialcloud.sdk.model.chat.message.AmityMessage
import com.amity.socialcloud.uikit.common.base.AmityBaseViewModel
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.schedulers.Schedulers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.reactive.asFlow

enum class SearchTab { CHATS, MESSAGES }

data class SearchChannelState(
    val channels: List<AmityChannel> = emptyList(),
    val messages: List<AmityMessage> = emptyList(),
    val indexToMessageMap: Map<Int, AmityMessage> = emptyMap(),
    val channelMembers: Map<String, AmityChannelMember?> = emptyMap(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val query: String = "",
    val lastValidSearchText: String = "",
    val archivedChannelIds: List<String> = emptyList(),
    val activeTab: SearchTab = SearchTab.CHATS,
    val nextPageToken: String? = null,
    val hasNextPage: Boolean = false,
) {
    fun isChannelArchived(channelId: String) = archivedChannelIds.contains(channelId)
    fun getSearchMessageForIndex(index: Int) = indexToMessageMap[index]
}

class AmitySearchChannelPageViewModel : AmityBaseViewModel() {

    private val _searchKeyword = MutableStateFlow("")
    val searchKeyword: StateFlow<String> = _searchKeyword

    private val _searchState = MutableStateFlow(SearchChannelState())
    val searchState: StateFlow<SearchChannelState> = _searchState.asStateFlow()

    private var searchJob: Job? = null

    // One presenter per search. A new keyword or tab cancels it, so an old response cannot
    // replace the new results (PDT-6753).
    private var presenter: AmitySearchPagingPresenter<*>? = null

    // A search message can arrive without its channel. These channels are loaded by ID,
    // like the iOS search page (fetchChannelsForMessages).
    private val messageChannels = mutableMapOf<String, AmityChannel>()
    private val requestedChannelIds = mutableSetOf<String>()
    private var lastMessages: List<AmityMessage> = emptyList()
    private var lastMessageStatus: AmitySearchPagingPresenter.PagingStatus? = null

    init {
        fetchArchivedChannelIds()
    }

    fun onSearchKeywordChanged(keyword: String) {
        _searchKeyword.value = keyword
        searchJob?.cancel()
        if (keyword.trim().length < 3) {
            presenter?.cancel()
            presenter = null
            _searchState.update { it.copy(query = keyword) }
            return
        }
        // PDT-6753: show loading during the debounce, so an empty list is not read as "no results".
        _searchState.update { it.copy(isLoading = true) }
        searchJob = viewModelScope.launch {
            delay(300)
            searchChannels(keyword.trim())
        }
    }

    fun changeTab(tab: SearchTab) {
        if (_searchState.value.activeTab == tab) return
        presenter?.cancel()
        presenter = null
        _searchState.update {
            it.copy(
                activeTab = tab,
                channels = emptyList(),
                messages = emptyList(),
                indexToMessageMap = emptyMap(),
                isLoading = false,
                isLoadingMore = false,
                nextPageToken = null,
                hasNextPage = false,
            )
        }
        val currentQuery = _searchState.value.query.trim()
        if (currentQuery.length >= 3) {
            viewModelScope.launch { searchChannels(currentQuery) }
        }
    }

    fun loadMore() {
        val state = _searchState.value
        if (state.isLoadingMore || state.isLoading || !state.hasNextPage) return
        presenter?.loadMore()
    }

    fun archiveChannel(channelId: String,
                       onSuccess: () -> Unit = {},
                       onError: (Throwable) -> Unit = {},
    ) {
        AmityChatClient.newChannelRepository()
            .archiveChannel(channelId)
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .doOnComplete {
                onSuccess()
                markChannelArchived(channelId)
            }
            .doOnError { onError(it) }
            .subscribe()
    }

    fun unarchiveChannel(channelId: String,
                         onSuccess: () -> Unit = {},
                         onError: (Throwable) -> Unit = {}) {
        viewModelScope.launch {
            AmityChatClient.newChannelRepository()
                .unarchiveChannel(channelId)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe({
                    onSuccess()
                    markChannelUnarchived(channelId)
                }, {
                    onError(it)
                })
        }
    }

    fun markChannelArchived(channelId: String) {
        _searchState.update {
            it.copy(archivedChannelIds = it.archivedChannelIds + channelId)
        }
    }

    fun markChannelUnarchived(channelId: String) {
        _searchState.update {
            it.copy(archivedChannelIds = it.archivedChannelIds - channelId)
        }
    }

    private fun fetchArchivedChannelIds() {
        AmityChatClient.newChannelRepository()
            .getArchivedChannelIds()
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe({ ids ->
                _searchState.update { it.copy(archivedChannelIds = ids) }
            }, {})
    }

    private fun searchChannels(query: String) {
        presenter?.cancel()
        lastMessages = emptyList()
        lastMessageStatus = null
        _searchState.update {
            it.copy(
                isLoading = true,
                query = query,
                lastValidSearchText = query,
                channels = emptyList(),
                messages = emptyList(),
                indexToMessageMap = emptyMap(),
                nextPageToken = null,
                hasNextPage = false,
            )
        }
        presenter = if (_searchState.value.activeTab == SearchTab.CHATS) {
            searchChatChannels(query)
        } else {
            searchMessages(query)
        }
    }

    private fun searchChatChannels(query: String): AmitySearchPagingPresenter<AmityChannel> {
        val pagingData = AmityChatClient.newChannelRepository()
            .searchChannels()
            .withQuery(query)
            .memberOnly(true)
            .types(listOf(AmityChannel.Type.CONVERSATION, AmityChannel.Type.COMMUNITY))
            .sortBy("lastActivity")
            .orderBy("desc")
            .limit(PAGE_SIZE)
            .build()
            .queryPagingData()
            .asFlow()
        return AmitySearchPagingPresenter(
            scope = viewModelScope,
            pagingData = pagingData,
            sameItem = { a, b -> a.getChannelId() == b.getChannelId() },
        ) { channels, status ->
            val knownIds = _searchState.value.channelMembers.keys
            _searchState.update { state ->
                state.copy(
                    channels = channels,
                    isLoading = status.isLoading && channels.isEmpty(),
                    isLoadingMore = status.isLoadingMore,
                    hasNextPage = status.hasNextPage,
                )
            }
            // The search response persists its `channelUsers` before emitting
            // (ChannelQueryPersister), so members are readable from cache here.
            fetchChannelMembers(channels.filter { it.getChannelId() !in knownIds })
        }
    }

    private fun searchMessages(query: String): AmitySearchPagingPresenter<AmityMessage> {
        val pagingData = AmityChatClient.newMessageRepository()
            .searchMessages(query)
            .limit(PAGE_SIZE)
            .build()
            .queryPagingData()
            .asFlow()
        return AmitySearchPagingPresenter(
            scope = viewModelScope,
            pagingData = pagingData,
            sameItem = { a, b -> a.getMessageId() == b.getMessageId() },
        ) { messages, status ->
            lastMessages = messages
            lastMessageStatus = status
            publishMessages(query)
        }
    }

    private fun publishMessages(query: String) {
        val status = lastMessageStatus ?: return
        val filteredMessages = lastMessages.filter { message ->
            val text = (message.getData() as? AmityMessage.Data.TEXT)?.getText()
                ?: return@filter false
            text.contains(query, ignoreCase = true)
        }
        // Keep each message with its own channel. A message whose channel is not loaded yet
        // waits until fetchMissingChannels() returns.
        val results = filteredMessages.mapNotNull { message ->
            val channel = message.getChannel() ?: messageChannels[message.getChannelId()]
            channel?.let { it to message }
        }
        fetchMissingChannels(query, filteredMessages)
        val currentUserId = AmityCoreClient.getUserId()
        val memberMap = filteredMessages
            .filter { it.getChannel()?.getChannelType() == AmityChannel.Type.CONVERSATION }
            .associate { msg ->
                val otherMember = msg.getChannelMembers()
                    .firstOrNull { it.getUserId() != currentUserId }
                msg.getChannelId() to otherMember
            }
        _searchState.update { state ->
            state.copy(
                messages = results.map { it.second },
                indexToMessageMap = results.mapIndexed { i, pair -> i to pair.second }.toMap(),
                channels = results.map { it.first },
                channelMembers = state.channelMembers + memberMap,
                isLoading = status.isLoading && results.isEmpty(),
                isLoadingMore = status.isLoadingMore,
                hasNextPage = status.hasNextPage,
            )
        }
    }

    private fun fetchMissingChannels(query: String, messages: List<AmityMessage>) {
        val missingIds = messages
            .filter { it.getChannel() == null }
            .map { it.getChannelId() }
            .filter { it !in messageChannels && it !in requestedChannelIds }
            .distinct()
        if (missingIds.isEmpty()) return
        requestedChannelIds += missingIds
        AmityChatClient.newChannelRepository()
            .getChannels(missingIds)
            .firstElement()
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe({ channels ->
                channels.forEach { messageChannels[it.getChannelId()] = it }
                if (query == _searchState.value.lastValidSearchText) {
                    publishMessages(query)
                    fetchChannelMembers(channels.filter { it.getChannelType() == AmityChannel.Type.CONVERSATION })
                }
            }, {
                requestedChannelIds -= missingIds.toSet()
            })
    }

    private fun fetchChannelMembers(channels: List<AmityChannel>) {
        val currentUserId = AmityCoreClient.getUserId()
        channels
            .filter { it.getChannelType() == AmityChannel.Type.CONVERSATION }
            .forEach { channel ->
                AmityChatClient.newChannelRepository()
                    .membership(channel.getChannelId())
                    .getMembersFromCache()
                    .firstElement()
                    .subscribeOn(Schedulers.io())
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribe({ members ->
                        val otherMember = members.firstOrNull { it.getUserId() != currentUserId }
                        _searchState.update { state ->
                            state.copy(
                                channelMembers = state.channelMembers + (channel.getChannelId() to otherMember)
                            )
                        }
                    }, {
                        _searchState.update { state ->
                            state.copy(
                                channelMembers = state.channelMembers + (channel.getChannelId() to null)
                            )
                        }
                    })
            }
    }

    companion object {
        private const val PAGE_SIZE = 20
    }
}
