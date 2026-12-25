package com.framex.app.testing

import com.framex.app.privilege.BackendState
import com.framex.app.privilege.PrivilegeBackend
import com.framex.app.privilege.PrivilegeMode
import com.framex.app.privilege.PrivilegedOutcome
import com.framex.app.privilege.SuspendOutcome
import com.framex.app.privilege.root.RootShell
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** A backend whose commands really run, in a local shell, in place of Shizuku. */
internal class ShellPrivilegeBackend(private val shell: RootShell) : PrivilegeBackend {

    override val mode: PrivilegeMode = PrivilegeMode.SHIZUKU

    private val _state = MutableStateFlow<BackendState>(BackendState.Idle)
    override val state: StateFlow<BackendState> = _state

    /** Failure injection: a non-null answer (or a throw) replaces running the command. */
    @Volatile
    var intercept: ((String) -> PrivilegedOutcome?)? = null

    override fun start() {
        _state.value = BackendState.Connected
    }

    override fun stop() {
        _state.value = BackendState.Idle
    }

    override fun refresh() = Unit

    override suspend fun requestAccess() = Unit

    override suspend fun exec(command: String, timeoutMs: Long): PrivilegedOutcome =
        intercept?.invoke(command) ?: shell.exec(command, timeoutMs)

    override suspend fun readCpuTelemetry(): PrivilegedOutcome =
        PrivilegedOutcome.NonZeroExit(PrivilegedOutcome.EXIT_UNAVAILABLE, "")

    override suspend fun readThermalTemperatures(): PrivilegedOutcome = readCpuTelemetry()

    override suspend fun suspendPackages(packages: List<String>, suspended: Boolean): SuspendOutcome? =
        SuspendOutcome(emptyList(), packages.size)
}
