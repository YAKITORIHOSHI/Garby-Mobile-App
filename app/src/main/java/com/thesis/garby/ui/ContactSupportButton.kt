package com.thesis.garby.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Email
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import com.thesis.garby.ui.glass.GlassButton
import com.thesis.garby.ui.glass.GlassButtonStyle

/**
 * "Contact Customer Support": opens the phone's email app, the one the user picked as default or
 * a choice of them, with a new email to [GarbySupport.address].
 */
@Composable
fun ContactSupportButton(
    modifier: Modifier = Modifier,
    style: GlassButtonStyle = GlassButtonStyle.Secondary
) {
    val context = LocalContext.current
    GlassButton(
        text = GarbySupport.label,
        onClick = { openSupportEmail(context) },
        modifier = modifier,
        style = style,
        icon = Icons.Rounded.Email
    )
}

private fun openSupportEmail(context: Context) {
    // SENDTO with a mailto link reaches email apps only; no chooser, so a default app opens at once.
    val email = Intent(Intent.ACTION_SENDTO, GarbySupport.mailto.toUri()).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(GarbySupport.address))
        putExtra(Intent.EXTRA_SUBJECT, GarbySupport.subject)
    }
    try {
        context.startActivity(email)
    } catch (_: ActivityNotFoundException) {
        // No email app on this phone: hand over the address instead.
        context.getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText("GARBY customer support", GarbySupport.address))
        Toast.makeText(
            context, "No email app found. ${GarbySupport.address} was copied.", Toast.LENGTH_LONG
        ).show()
    }
}
