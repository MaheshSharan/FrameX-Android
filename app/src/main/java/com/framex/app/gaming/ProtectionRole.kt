package com.framex.app.gaming

import androidx.annotation.StringRes
import com.framex.app.R

/**
 * A role the user has chosen an app for. The app holding it is never suspended, because
 * suspending it would break the phone feature the user picked it for.
 */
enum class ProtectionRole(@StringRes val labelRes: Int) {
    SMS(R.string.protection_role_sms),
    DIALER(R.string.protection_role_dialer),
    HOME(R.string.protection_role_home),
    BROWSER(R.string.protection_role_browser),
    ASSISTANT(R.string.protection_role_assistant),
    KEYBOARD(R.string.protection_role_keyboard),
    ACCESSIBILITY(R.string.protection_role_accessibility),
    AUTOFILL(R.string.protection_role_autofill),
    VPN(R.string.protection_role_vpn)
}
