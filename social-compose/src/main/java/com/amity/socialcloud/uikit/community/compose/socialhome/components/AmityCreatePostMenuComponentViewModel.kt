package com.amity.socialcloud.uikit.community.compose.socialhome.components

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.amity.socialcloud.sdk.api.core.AmityCoreClient
import com.amity.socialcloud.sdk.api.social.AmitySocialClient
import com.amity.socialcloud.sdk.helper.core.coroutines.asFlow
import com.amity.socialcloud.sdk.model.core.permission.AmityPermission
import com.amity.socialcloud.uikit.common.base.AmityBaseViewModel
import com.amity.socialcloud.uikit.common.utils.isSignedIn
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.disposables.CompositeDisposable
import io.reactivex.rxjava3.schedulers.Schedulers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch

class AmityCreatePostMenuComponentViewModel : AmityBaseViewModel() {

    private val _uiState = MutableStateFlow(UiState())
    val uiState = _uiState.asStateFlow()

    private val disposables = CompositeDisposable()

    init {
        checkStoryPermissions()
        checkEventPermissions()
    }

    private fun checkStoryPermissions() {
        // Story shows only when the network allows all users to create stories,
        // as on iOS. A story manager still creates stories from the community page.
        AmitySocialClient.getSettings()
            .map { it.getStorySettings().isAllowAllUserToCreateStory() }
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .doOnNext { shouldShow ->
                _uiState.value = _uiState.value.copy(canCreateStory = shouldShow)
            }
            .doOnError { }
            .subscribe()
            .let(disposables::add)
    }

    private fun checkEventPermissions() {
        if (!AmityCoreClient.isSignedIn()) {
            _uiState.value = _uiState.value.copy(canCreateEvent = false)
        } else {
            AmityCoreClient.hasPermission(AmityPermission.CREATE_EVENT)
                .atGlobal()
                .check()
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .doOnNext {
                    _uiState.value = _uiState.value.copy(canCreateEvent = it)
                }
                .subscribe()
                .let(::addDisposable)
        }
    }

    override fun onCleared() {
        super.onCleared()
        disposables.clear()
    }

    data class UiState (
        val canCreateStory: Boolean = false,
        val canCreateEvent: Boolean = false
    )
}
