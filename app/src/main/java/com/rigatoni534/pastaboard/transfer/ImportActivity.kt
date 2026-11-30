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
 * Receives your data from stable Pastaboard (see [DataTransfer]). Only an app signed with the same
 * key can use it, and it asks before replacing anything. Afterwards the app restarts so everything
 * loads the copied data.
 */
class ImportActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent?.data
        // callingPackage is only known because the sender uses startActivityForResult.
        if (intent?.action != DataTransfer.ActionImport || uri == null || !DataTransfer.isTrustedCaller(this, callingPackage)) {
            setResult(RESULT_CANCELED)
            finish()
            return
        }
        if (savedInstanceState != null) return // the dialog is already up
        val name = getString(R.string.app_name)
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Copy your Pastaboard data?")
            .setMessage(
                "This replaces $name's settings, themes, learned words and touch data, stats, clipboard history and modules " +
                    "with the ones from Pastaboard. $name restarts afterwards.",
            )
            .setPositiveButton("Copy") { _, _ -> import(uri) }
            .setNegativeButton("Cancel") { _, _ -> cancel() }
            .setOnCancelListener { cancel() }
            .show()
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
