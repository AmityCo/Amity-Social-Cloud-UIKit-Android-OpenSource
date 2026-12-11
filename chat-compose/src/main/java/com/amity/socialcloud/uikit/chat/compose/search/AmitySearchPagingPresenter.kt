package com.amity.socialcloud.uikit.chat.compose.search

import androidx.paging.AsyncPagingDataDiffer
import androidx.paging.CombinedLoadStates
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListUpdateCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Reads SDK search paging data outside a LazyColumn, so the search page can keep its list state.
 * The SDK sends the server token for each next page (PDT-7995). This matches the iOS search page,
 * which observes the SDK collection and calls nextPage().
 */
internal class AmitySearchPagingPresenter<T : Any>(
    scope: CoroutineScope,
    pagingData: Flow<PagingData<T>>,
    sameItem: (T, T) -> Boolean,
    private val onUpdate: (items: List<T>, state: PagingStatus) -> Unit,
) {

    data class PagingStatus(
        val isLoading: Boolean,
        val isLoadingMore: Boolean,
        val hasNextPage: Boolean,
        val hasError: Boolean,
    )

    private val differ = AsyncPagingDataDiffer(
        diffCallback = object : DiffUtil.ItemCallback<T>() {
            override fun areItemsTheSame(oldItem: T, newItem: T) = sameItem(oldItem, newItem)

            @Suppress("DiffUtilEquals")
            override fun areContentsTheSame(oldItem: T, newItem: T) = oldItem == newItem
        },
        updateCallback = NoOpListUpdateCallback,
        mainDispatcher = Dispatchers.Main,
        workerDispatcher = Dispatchers.Default,
    )

    private val jobs = mutableListOf<Job>()
    private var loadStates: CombinedLoadStates? = null

    init {
        jobs += scope.launch { pagingData.collectLatest { differ.submitData(it) } }
        jobs += scope.launch { differ.onPagesUpdatedFlow.collect { publish() } }
        jobs += scope.launch { differ.loadStateFlow.collect { loadStates = it; publish() } }
    }

    /** Loads the next page when one exists. Reading the last item makes Paging send the next token. */
    fun loadMore() {
        if (differ.itemCount > 0 && status().hasNextPage) {
            differ.getItem(differ.itemCount - 1)
        }
    }

    fun cancel() {
        jobs.forEach { it.cancel() }
        jobs.clear()
    }

    private fun status(): PagingStatus {
        val states = loadStates
        val refresh = states?.refresh
        val append = states?.append
        return PagingStatus(
            isLoading = refresh == null || refresh is LoadState.Loading,
            isLoadingMore = append is LoadState.Loading,
            hasNextPage = append is LoadState.NotLoading && !append.endOfPaginationReached,
            hasError = refresh is LoadState.Error || append is LoadState.Error,
        )
    }

    private fun publish() {
        onUpdate(differ.snapshot().items, status())
    }

    private object NoOpListUpdateCallback : ListUpdateCallback {
        override fun onInserted(position: Int, count: Int) = Unit
        override fun onRemoved(position: Int, count: Int) = Unit
        override fun onMoved(fromPosition: Int, toPosition: Int) = Unit
        override fun onChanged(position: Int, count: Int, payload: Any?) = Unit
    }
}
