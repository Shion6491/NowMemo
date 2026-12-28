package app.nowmemo

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var edit: EditText
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("memo", MODE_PRIVATE)

        edit = EditText(this).apply {
            hint = "メモを入力"
            setText(prefs.getString("text", ""))
            minLines = 3
            gravity = Gravity.TOP
        }
        status = TextView(this)
        val show = Button(this).apply {
            text = "Now Barに表示"
            setOnClickListener { showMemo() }
        }
        val hide = Button(this).apply {
            text = "非表示"
            setOnClickListener {
                getSystemService(NotificationManager::class.java).cancel(NOTIF_ID)
                updateStatus()
            }
        }
        val settings = Button(this).apply {
            text = "Live通知の設定を開く"
            setOnClickListener {
                runCatching {
                    startActivity(
                        Intent("android.settings.MANAGE_APP_PROMOTED_NOTIFICATIONS")
                            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                    )
                }.onFailure {
                    startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                    )
                }
            }
        }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
            addView(edit)
            addView(show)
            addView(hide)
            addView(settings)
            addView(status)
        }
        setContentView(layout)

        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        updateStatus()
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun updateStatus() {
        val nm = getSystemService(NotificationManager::class.java)
        status.text = "canPostPromotedNotifications: ${nm.canPostPromotedNotifications()}"
    }

    private fun showMemo() {
        val text = edit.text.toString().trim()
        if (text.isEmpty()) {
            Toast.makeText(this, "メモが空だよ", Toast.LENGTH_SHORT).show()
            return
        }
        getSharedPreferences("memo", MODE_PRIVATE).edit().putString("text", text).apply()

        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "NowMemo", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = text.lineSequence().first().take(40)
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_memo)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setOngoing(true)
            .addExtras(android.os.Bundle().apply {
                putBoolean("android.requestPromotedOngoing", true)
            })
            .setShortCriticalText(title.take(12))
            .setContentIntent(openIntent)
            .setOnlyAlertOnce(true)
            .build()
        nm.notify(NOTIF_ID, notification)
        updateStatus()
        Toast.makeText(this, "表示した。ロック画面で確認してみて", Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val CHANNEL_ID = "nowmemo"
        private const val NOTIF_ID = 1001
    }
}
