package com.framex.app.shizuku;

import com.framex.app.shizuku.CommandResult;
import com.framex.app.shizuku.SuspendResult;

interface ICommandRunner {
    // Explicit ids keep the remaining calls stable for a service that is still running.
    String executeCommand(String command) = 0;
    int executeCommandWithExitCode(String command) = 1;
    CommandResult executeCommandWithResult(String command) = 2;
    String readCpuTelemetry() = 4;
    String getThermalTemperatures() = 5;
    SuspendResult suspendPackages(in String[] packageNames, boolean suspended) = 6;
    void destroy() = 8;
}
