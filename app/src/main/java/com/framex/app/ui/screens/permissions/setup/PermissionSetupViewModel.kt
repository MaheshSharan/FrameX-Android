package com.framex.app.ui.screens.permissions.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.framex.app.permissions.AppPermission
import com.framex.app.permissions.PermissionGrantRepository
import com.framex.app.permissions.PermissionsManager
import com.framex.app.privilege.PrivilegeManager
import com.framex.app.ui.screens.permissions.toItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PermissionSetupViewModel @Inject constructor(
    private val permissions: PermissionsManager,
    private val privilegeManager: PrivilegeManager,
    private val granter: PermissionGrantRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PermissionSetupUiState())
    val uiState: StateFlow<PermissionSetupUiState> = _uiState.asStateFlow()

    init {
        combine(permissions.status, privilegeManager.isReady) { status, ready -> status to ready }
            .onEach { (status, ready) -> onStatus(status, ready) }
            .launchIn(viewModelScope)
    }

    fun open() {
        val rows = permissions.status.value.filterValues { granted -> !granted }.keys.map { permission ->
            SetupRow(
                permission = permission,
                titleRes = permission.toItem(false).titleRes,
                selected = permission !in SensitivePermissions
            )
        }
        _uiState.update { it.copy(rows = rows, isOpen = true, isRunning = false, isFinished = false) }
    }

    fun close() {
        if (!_uiState.value.isRunning) _uiState.update { it.copy(isOpen = false) }
    }

    fun toggle(permission: AppPermission) {
        updateRow(permission) { it.copy(selected = !it.selected) }
    }

    fun selectAll() {
        _uiState.update { state -> state.copy(rows = state.rows.map { it.copy(selected = true) }) }
    }

    /** One permission at a time, so one refusal never hides another. */
    fun grantSelected() {
        if (_uiState.value.isRunning) return
        _uiState.update { it.copy(isRunning = true) }
        viewModelScope.launch {
            for (row in _uiState.value.rows.filter { it.selected }) {
                updateRow(row.permission) { it.copy(progress = GrantProgress.WORKING) }
                val granted = privilegeManager.isReady.value && granter.grant(row.permission)
                val progress = if (granted) GrantProgress.GRANTED else GrantProgress.NEEDS_USER
                updateRow(row.permission) { it.copy(progress = progress) }
            }
            permissions.refresh()
            _uiState.update { it.copy(isRunning = false, isFinished = true) }
        }
    }

    /** A grant made by hand in system settings shows up in the open list too. */
    private fun onStatus(status: Map<AppPermission, Boolean>, ready: Boolean) {
        _uiState.update { state ->
            state.copy(
                isAvailable = ready && status.containsValue(false),
                rows = state.rows.map { row ->
                    if (state.isFinished && status[row.permission] == true) {
                        row.copy(progress = GrantProgress.GRANTED)
                    } else {
                        row
                    }
                }
            )
        }
    }

    private fun updateRow(permission: AppPermission, change: (SetupRow) -> SetupRow) {
        _uiState.update { state ->
            state.copy(rows = state.rows.map { if (it.permission == permission) change(it) else it })
        }
    }
}
