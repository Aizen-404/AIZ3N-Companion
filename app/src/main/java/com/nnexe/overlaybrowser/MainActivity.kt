package com.nnexe.overlaybrowser

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import kotlin.math.roundToInt

class MainActivity : Activity() {
    private lateinit var prefs: Prefs
    private lateinit var permOverlay: TextView
    private lateinit var btnPermOverlay: Button
    private lateinit var permNotif: TextView
    private lateinit var btnPermNotif: Button
    private lateinit var targetEndpoint: EditText
    private var requestingPermission = false
    private var pickingFile = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)

        permOverlay = findViewById(R.id.perm_overlay)
        btnPermOverlay = findViewById(R.id.btn_perm_overlay)
        permNotif = findViewById(R.id.perm_notif)
        btnPermNotif = findViewById(R.id.btn_perm_notif)
        targetEndpoint = findViewById(R.id.home_url)

        applyAizenTheme(findViewById(android.R.id.content))
        targetEndpoint.hint = "${Prefs.DEFAULT_HOST}:${Prefs.DEFAULT_PORT}"
        targetEndpoint.setText("${prefs.host}:${prefs.port}")

        findViewById<Button>(R.id.btn_start).apply {
            text = "START AIZ3N"
            setOnClickListener { startOverlay() }
        }
        findViewById<Button>(R.id.btn_stop).apply {
            text = "STOP CORE"
            setOnClickListener { OverlayService.stop(this@MainActivity) }
        }
        btnPermOverlay.setOnClickListener {
            requestingPermission = true
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        btnPermNotif.setOnClickListener {
            if (Build.VERSION.SDK_INT >= 33) {
                requestingPermission = true
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
            }
        }
        findViewById<Button>(R.id.btn_save_home).apply {
            text = "SAVE ENDPOINT"
            setOnClickListener { saveEndpoint() }
        }

        val opacityValue = findViewById<TextView>(R.id.opacity_value)
        val opacitySeek = findViewById<SeekBar>(R.id.opacity_seek)
        opacitySeek.progress = (prefs.opacity * 100).roundToInt()
        opacityValue.text = getString(R.string.percent, opacitySeek.progress)
        opacitySeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                opacityValue.text = getString(R.string.percent, progress)
                if (fromUser) {
                    prefs.opacity = progress / 100f
                    OverlayService.refresh(this@MainActivity)
                }
            }
            override fun onStartTrackingTouch(bar: SeekBar) = Unit
            override fun onStopTrackingTouch(bar: SeekBar) = Unit
        })

        handlePickerIntent(intent)
    }

    private fun saveEndpoint() {
        val raw = targetEndpoint.text.toString().trim()
        val split = raw.lastIndexOf(':')
        val host = if (split > 0) raw.substring(0, split).trim() else raw
        val port = if (split > 0) raw.substring(split + 1).trim().toIntOrNull() else Prefs.DEFAULT_PORT
        if (host.isBlank() || port == null || port !in 1..65535) {
            Toast.makeText(this, "Enter a valid host and port", Toast.LENGTH_SHORT).show()
            return
        }
        prefs.host = host
        prefs.port = port
        targetEndpoint.setText("${prefs.host}:${prefs.port}")
        Toast.makeText(this, "Endpoint saved", Toast.LENGTH_SHORT).show()
    }

    private fun applyAizenTheme(view: View) {
        view.setBackgroundColor(C_BG)
        styleTree(view)
    }

    private fun styleTree(view: View) {
        when (view) {
            is Button -> {
                view.setTextColor(Color.WHITE)
                view.textSize = 13f
                view.isAllCaps = false
                view.background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(C_PURPLE_DARK, C_PURPLE)
                ).apply {
                    cornerRadius = dp(12).toFloat()
                    setStroke(dp(1), C_PURPLE_EDGE)
                }
                view.setPadding(dp(16), dp(11), dp(16), dp(11))
            }
            is EditText -> {
                view.setTextColor(C_TEXT)
                view.setHintTextColor(C_MUTED)
                view.background = GradientDrawable().apply {
                    setColor(C_PANEL)
                    cornerRadius = dp(10).toFloat()
                    setStroke(dp(1), C_BORDER)
                }
                view.setPadding(dp(12), dp(10), dp(12), dp(10))
            }
            is TextView -> {
                view.setTextColor(C_TEXT)
                view.textSize = view.textSize / resources.displayMetrics.scaledDensity
            }
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) styleTree(view.getChildAt(i))
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handlePickerIntent(intent)
    }

    private fun handlePickerIntent(source: Intent?) {
        if (source?.action != ACTION_PICK_FILE) return
        requestingPermission = true
        pickingFile = true
        try {
            val picker = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            startActivityForResult(picker, REQ_FILE)
        } catch (_: Exception) {
            requestingPermission = false
            pickingFile = false
            sendPickedFile(null)
            finishAndRemoveTask()
        }
    }

    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_FILE) return
        val uri = if (resultCode == RESULT_OK) data?.data else null
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) { }
        }
        sendPickedFile(uri)
        requestingPermission = false
        pickingFile = false
        finishAndRemoveTask()
    }

    private fun sendPickedFile(uri: Uri?) {
        sendBroadcast(Intent(ACTION_FILE_PICKED).setPackage(packageName).putExtra(EXTRA_FILE_URI, uri?.toString()))
    }

    override fun onResume() {
        super.onResume()
        if (!pickingFile) requestingPermission = false
        refresh()
    }

    override fun onStop() {
        super.onStop()
        if (OverlayService.isRunning && !requestingPermission && !isChangingConfigurations) finishAndRemoveTask()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        requestingPermission = false
        if (requestCode == REQ_NOTIF && grantResults.firstOrNull() != PackageManager.PERMISSION_GRANTED &&
            Build.VERSION.SDK_INT >= 33 && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
            requestingPermission = true
            startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
        }
        refresh()
    }

    private fun startOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, R.string.no_overlay_permission, Toast.LENGTH_LONG).show()
            btnPermOverlay.performClick()
            return
        }
        OverlayService.show(this)
        finishAndRemoveTask()
    }

    private fun refresh() {
        val overlayOk = Settings.canDrawOverlays(this)
        permOverlay.setText(if (overlayOk) R.string.perm_overlay_ok else R.string.perm_overlay_missing)
        btnPermOverlay.visibility = if (overlayOk) View.GONE else View.VISIBLE
        val notifOk = Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        permNotif.setText(if (notifOk) R.string.perm_notif_ok else R.string.perm_notif_missing)
        btnPermNotif.visibility = if (notifOk) View.GONE else View.VISIBLE
    }

    companion object {
        const val ACTION_PICK_FILE = "com.nnexe.overlaybrowser.PICK_AGENT_FILE"
        const val ACTION_FILE_PICKED = "com.nnexe.overlaybrowser.AGENT_FILE_PICKED"
        const val EXTRA_FILE_URI = "agent_file_uri"
        private const val REQ_NOTIF = 1
        private const val REQ_FILE = 3
        private const val C_BG = 0xFF090910.toInt()
        private const val C_PANEL = 0xFF15121F.toInt()
        private const val C_BORDER = 0xFF302442.toInt()
        private const val C_TEXT = 0xFFF1ECFA.toInt()
        private const val C_MUTED = 0xFF958BA8.toInt()
        private const val C_PURPLE = 0xFF853BFA.toInt()
        private const val C_PURPLE_DARK = 0xFF5120A8.toInt()
        private const val C_PURPLE_EDGE = 0xFF9B5CFF.toInt()
    }
}
