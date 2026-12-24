package com.framex.app.ui.screens.permissions.setup

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.framex.app.permissions.AppPermission

enum class GrantProgress { WAITING, WORKING, GRANTED, NEEDS_USER }

@Immutable
data class SetupRow(
    val permission: AppPermission,
    @StringRes val titleRes: Int,
    val selected: Boolean,
    val progress: GrantProgress = GrantProgress.WAITING
)

@Immutable
data class PermissionSetupUiState(
    /** True while something is missing and the privileged backend can grant it. */
    val isAvailable: Boolean = false,
    val rows: List<SetupRow> = emptyList(),
    val isOpen: Boolean = false,
    val isRunning: Boolean = false,
    val isFinished: Boolean = false
) {
    val selectedCount: Int get() = rows.count { it.selected }
}

/** Android treats these as sensitive, so they start unticked. */
val SensitivePermissions = setOf(AppPermission.NOTIF_LISTENER, AppPermission.ACCESSIBILITY)
