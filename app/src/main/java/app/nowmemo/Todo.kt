package app.nowmemo

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class Todo(val text: String, val done: Boolean)

object TodoStore {
    fun load(ctx: Context): MutableList<Todo> {
        val raw = ctx.getSharedPreferences("memo", Context.MODE_PRIVATE)
            .getString("todos", "") ?: ""
        return raw.lineSequence().filter { it.length > 2 }
            .map { Todo(it.substring(2), it[0] == '1') }.toMutableList()
    }

    fun save(ctx: Context, todos: List<Todo>) {
        ctx.getSharedPreferences("memo", Context.MODE_PRIVATE).edit()
            .putString("todos", todos.joinToString("\n") { (if (it.done) "1|" else "0|") + it.text })
            .apply()
        TodoWidget.updateAll(ctx)
    }

    fun title(): String {
        val date = LocalDate.now()
            .format(DateTimeFormatter.ofPattern("M月d日(E)", Locale.JAPANESE))
        return "$date 今日終わらせること"
    }

    fun notifyNowBar(ctx: Context) {
        val todos = load(ctx)
        val remaining = todos.filter { !it.done }
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (remaining.isEmpty()) {
            nm.cancel(NOTIF_ID)
            return
        }
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "NowMemo", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val openIntent = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val completeIntent = PendingIntent.getBroadcast(
            ctx, 1, Intent(ctx, CompleteReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = remaining.joinToString("\n") { "・${it.text}" }
        val notification = Notification.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_memo)
            .setContentTitle("${title()}（残り${remaining.size}件）")
            .setContentText("残り${remaining.size}件：${remaining.first().text}")
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setOngoing(true)
            .addExtras(android.os.Bundle().apply {
                putBoolean("android.requestPromotedOngoing", true)
            })
            .setShortCriticalText("残り${remaining.size}件")
            .setContentIntent(openIntent)
            .addAction(Notification.Action.Builder(null, "先頭を完了", completeIntent).build())
            .setOnlyAlertOnce(true)
            .build()
        nm.notify(NOTIF_ID, notification)
    }

    const val CHANNEL_ID = "nowmemo"
    const val NOTIF_ID = 1001
}

class CompleteReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val todos = TodoStore.load(ctx)
        val idx = todos.indexOfFirst { !it.done }
        if (idx >= 0) todos[idx] = todos[idx].copy(done = true)
        TodoStore.save(ctx, todos)
        TodoStore.notifyNowBar(ctx)
    }
}

class TodoWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(ctx, mgr, it) }
    }

    companion object {
        fun updateAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            mgr.getAppWidgetIds(ComponentName(ctx, TodoWidget::class.java))
                .forEach { update(ctx, mgr, it) }
        }

        private fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val todos = TodoStore.load(ctx)
            val remaining = todos.filter { !it.done }
            val views = RemoteViews(ctx.packageName, R.layout.widget_todo)
            views.setTextViewText(
                R.id.widget_title,
                "${TodoStore.title()}（残り${remaining.size}件）"
            )
            views.setTextViewText(
                R.id.widget_body,
                if (remaining.isEmpty()) "全部終わった 🎉"
                else remaining.joinToString("\n") { "・${it.text}" }
            )
            val pi = PendingIntent.getActivity(
                ctx, 0, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pi)
            mgr.updateAppWidget(id, views)
        }
    }
}
