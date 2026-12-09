package com.rigatoni534.pastaboard.transfer

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.rigatoni534.pastaboard.R
import kotlinx.coroutines.launch

/**
 * Receives your data from stable Pastaboard (see [DataTransfer]). It always asks before replacing
 * anything, and warns when the sender isn't verified Pastaboard (a different key, a fork, or an
 * app it can't identify), while still letting you copy if you trust it. Afterwards the app restarts so everything
 * loads the copied data.
 */
class ImportActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent?.data
        if (intent?.action != DataTransfer.ActionImport || uri == null) {
            setResult(RESULT_CANCELED)
            finish()
            return
        }
        if (savedInstanceState != null) return // the dialog is already up
        val name = getString(R.string.app_name)
        // callingPackage is only known because the sender uses startActivityForResult.
        val caller = callingPackage
        val from = caller?.let { DataTransfer.appName(this, it) } ?: "an unknown app"
        val replaces = "This replaces $name's settings, themes, learned words and touch data, stats, clipboard history " +
            "and modules with the ones from $from. $name restarts afterwards."
        // Anything can be copied in, but unless it's verified Pastaboard, say so plainly first.
        val (title, message, button) = when (DataTransfer.checkSender(this, caller)) {
            DataTransfer.Sender.Verified -> Triple("Copy your data from $from?", replaces, "Copy")
            DataTransfer.Sender.DifferentKey -> Triple(
                "Signing key doesn't match",
                "$from ($caller) isn't signed with the same key as $name. That's normal for test builds and builds " +
                    "you or someone else made yourselves, but it could also be a fake copy of Pastaboard.\n\n" +
                    "Only copy if you trust where you got it.\n\n$replaces",
                "Copy anyway",
            )
            DataTransfer.Sender.NotPastaboard -> Triple(
                "This isn't Pastaboard",
                "$from ($caller) isn't Pastaboard, and isn't signed with the same key as $name. It may be a fork of " +
                    "Pastaboard, but any app can send data here.\n\nOnly copy if you trust this app.\n\n$replaces",
                "Copy anyway",
            )
            DataTransfer.Sender.Unknown -> Triple(
                "Unknown app",
                "$name can't tell which app sent this data, so it can't check it's really Pastaboard.\n\n" +
                    "Only copy if you just started this yourself and trust the app you started it from.\n\n$replaces",
                "Copy anyway",
            )
        }
        val dialog = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(button) { _, _ -> import(uri) }
            .setNegativeButton("Cancel") { _, _ -> cancel() }
            .setOnCancelListener { cancel() }
            .show()
        // Ignore taps while another app draws over the dialog, so nothing can trick you into confirming.
        dialog.window?.decorView?.filterTouchesWhenObscured = true
    }

    private fun cancel() {
        setResult(RESULT_CANCELED)
        finish()
    }

    private fun import(uri: android.net.Uri) {
        lifecycleScope.launch {
            runCatching { DataTransfer.import(this@ImportActivity, uri) }
                .onSuccess {
                    setResult(RESULT_OK)
                    finish()
                    // Everything (settings, touch model, modules) is loaded fresh on the next start.
                    Handler(Looper.getMainLooper()).postDelayed({ Process.killProcess(Process.myPid()) }, 600)
                }
                .onFailure {
                    Toast.makeText(this@ImportActivity, "Couldn't copy your data: ${it.message}", Toast.LENGTH_LONG).show()
                    setResult(RESULT_FIRST_USER, Intent().putExtra("error", it.message))
                    finish()
                }
        }
    }
}
