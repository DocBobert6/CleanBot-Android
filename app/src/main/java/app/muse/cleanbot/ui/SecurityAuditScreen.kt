package app.muse.cleanbot.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import app.muse.cleanbot.AppViewModel
import app.muse.cleanbot.data.Phase

/**
 * Security audit — a guided in-app checklist. Canta does not do this,
 * so the app walks the user through Settings itself. Findings go to the
 * top of the review table.
 *
 * The app never changes a security setting for convenience, and it never
 * enters passwords, PINs, or bank data for the user.
 */
@Composable
fun SecurityAuditScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scan by viewModel.scan.collectAsState()
    var checked by remember { mutableStateOf(setOf<String>()) }

    val checks = listOf(
        "device_admins" to "Device admins — who can wipe or lock this phone?",
        "device_owner" to "Device / profile owner — is any other owner set?",
        "accessibility" to "Accessibility services — which apps can read the screen?",
        "notification_listeners" to "Notification listeners — which apps can read notifications?",
        "overlay" to "Overlay permission — which apps can draw over other apps?",
        "install_unknown" to "Install unknown apps — which apps may install other apps?",
        "usage_access" to "Usage access — which apps can see what you open?",
        "sideloaded" to "Sideloaded apps — check each app's installer in the scan",
        "vpn" to "VPN, always-on VPN, and private DNS",
        "user_certs" to "User CA certificates — any certificate you did not install?",
        "default_apps" to "Default apps and roles — browser, SMS, dialer, launcher",
        "play_protect" to "Play Protect — is it on?",
        "patch_level" to "Security patch level — check Settings > Security",
    )

    fun openSettings(action: String) {
        runCatching {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    ScreenColumn(modifier) {
        PhaseHeading(
            "Security audit",
            "Walk through each item in Settings and tick it off. Anything " +
                "that looks wrong is flagged at the top of the review table. " +
                "This app never changes a security setting for you.",
        )
        for ((id, title) in checks) {
            CheckRow(
                title,
                detail = when (id) {
                    "device_admins" -> "Settings > Security > Device admin apps"
                    "device_owner" -> "Settings > Security > Device admin apps, and check for a work profile"
                    "accessibility" -> "Settings > Accessibility — look for apps you do not recognise"
                    "notification_listeners" -> "Settings > Notifications > Device and app notifications > special access"
                    "overlay" -> "Settings > Apps > Special app access > Display over other apps"
                    "install_unknown" -> "Settings > Apps > Special app access > Install unknown apps"
                    "usage_access" -> "Settings > Apps > Special app access > Usage access"
                    "sideloaded" -> "Compare each app's installer in the scan list"
                    "vpn" -> "Settings > Network > VPN, and Settings > Network > Private DNS"
                    "user_certs" -> "Settings > Security > Encryption and credentials > User credentials"
                    "default_apps" -> "Settings > Apps > Default apps"
                    "play_protect" -> "Play Store > profile > Play Protect"
                    "patch_level" -> "Settings > Security > Security update"
                    else -> ""
                },
                checked = id in checked,
                onChange = { on ->
                    checked = if (on) checked + id else checked - id
                },
            )
        }
        Button(
            onClick = { openSettings(Settings.ACTION_SECURITY_SETTINGS) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Open security settings") }

        PhaseHeading(
            "Stalkerware signs to look for",
            "Apps with no launcher icon that hold accessibility or admin " +
                "rights. Fake system names that are not system packages: " +
                "\"System Service\", \"Update Service\", \"Wi-Fi\", " +
                "\"Sync Services\", \"Battery Optimizer\". Cleaners, boosters, " +
                "free VPNs, and flashlight apps holding many permissions. " +
                "Anything matching these signs is flagged at the top of the review table.",
        )
        scan?.packages?.filter { it.isDangerous }?.let { dangerous ->
            if (dangerous.isEmpty()) {
                Text("No flagged packages in this scan.")
            } else {
                for (pkg in dangerous) {
                    WarningCard("${pkg.label} (${pkg.packageName})\n${pkg.reason}")
                }
            }
        } ?: Text("Run the scan first to see flagged packages here.")

        NavRow(
            viewModel = viewModel,
            onNext = { viewModel.goTo(Phase.REVIEW) },
            nextLabel = "Continue to review",
            previous = Phase.SCAN,
        )
    }
}
