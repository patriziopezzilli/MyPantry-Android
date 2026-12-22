package com.patriziopezzilli.mypantry.services

import android.content.Context
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.CloudError
import com.patriziopezzilli.mypantry.core.CloudSyncing
import com.patriziopezzilli.mypantry.core.PantryCode
import com.patriziopezzilli.mypantry.data.db.CategoryDao
import com.patriziopezzilli.mypantry.data.db.ShoppingListDao
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PantrySharingModel(
    private val context: Context,
    private val cloud: CloudSyncing,
    private val sync: SyncEngine,
    private val categoryDao: CategoryDao,
    private val shoppingListDao: ShoppingListDao,
    private val analytics: AnalyticsService
) {
    sealed class InviteOutcome {
        data class OfferJoin(val code: String) : InviteOutcome()
        data object AlreadyMember : InviteOutcome()
        data object LeaveFirst : InviteOutcome()
    }

    private val _pantryCode = MutableStateFlow(sync.pantryCode)
    val pantryCodeFlow: StateFlow<String?> = _pantryCode.asStateFlow()
    val pantryCode: String? get() = _pantryCode.value

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    val isOnline: Boolean get() = pantryCode != null

    fun outcomeOfInvite(code: String): InviteOutcome {
        val current = pantryCode ?: return InviteOutcome.OfferJoin(code)
        return if (current == code) InviteOutcome.AlreadyMember else InviteOutcome.LeaveFirst
    }

    suspend fun hasLocalData(): Boolean =
        categoryDao.count() + shoppingListDao.count() > 0

    suspend fun createPantry(): Boolean = perform {
        val code = cloud.createPantry()
        sync.activate(code, SyncEngine.JoinMode.MERGE)
        _pantryCode.value = code
        analytics.trackPantryCreated()
    }

    suspend fun joinPantry(input: String, mode: SyncEngine.JoinMode, via: String = "code"): Boolean {
        val code = PantryCode.normalize(input)
        if (!PantryCode.isValid(code)) {
            _errorMessage.value = context.getString(R.string.invalid_code)
            analytics.trackJoinFailed("invalid_code")
            return false
        }
        var lastErr: Throwable? = null
        val joined = perform(onError = { lastErr = it }) {
            cloud.joinPantry(code)
            sync.activate(code, mode)
            _pantryCode.value = code
            analytics.trackPantryJoined(merged = mode == SyncEngine.JoinMode.MERGE, via = via)
        }
        if (!joined) analytics.trackJoinFailed(reasonFor(lastErr))
        return joined
    }

    suspend fun leavePantry() {
        val code = pantryCode ?: return
        _isBusy.value = true
        cloud.leavePantry(code)
        sync.deactivate()
        _pantryCode.value = null
        _errorMessage.value = null
        _isBusy.value = false
        analytics.trackPantryLeft()
    }

    fun clearError() {
        _errorMessage.value = null
    }

    private suspend fun perform(
        onError: (Throwable) -> Unit = {},
        operation: suspend () -> Unit
    ): Boolean {
        _isBusy.value = true
        _errorMessage.value = null
        return try {
            operation()
            true
        } catch (e: Throwable) {
            onError(e)
            _errorMessage.value = messageFor(e)
            false
        } finally {
            _isBusy.value = false
        }
    }

    private fun reasonFor(error: Throwable?): String = when (error) {
        is CloudError.PantryNotFound -> "not_found"
        is CloudError.NotSignedIn -> "not_signed_in"
        is CloudError.CodeGenerationFailed -> "code_generation"
        is CloudError.Network -> "network"
        else -> "other"
    }

    private fun messageFor(error: Throwable): String = when (error) {
        is CloudError.PantryNotFound -> context.getString(R.string.invalid_code)
        is CloudError.NotSignedIn -> context.getString(R.string.auth_error)
        is CloudError.CodeGenerationFailed -> context.getString(R.string.create_error)
        else -> context.getString(R.string.network_error)
    }
}
