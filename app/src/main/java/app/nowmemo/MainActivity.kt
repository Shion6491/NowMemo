package app.nowmemo

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var listLayout: LinearLayout
    private lateinit var status: TextView
    private var todos: MutableList<Todo> = mutableListOf()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        todos = TodoStore.load(this)

        val title = TextView(this).apply {
            text = TodoStore.title()
            textSize = 24f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
        }
        val input = EditText(this).apply {
            hint = "今日終わらせることを追加"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
        }
        val add = Button(this).apply {
            text = "追加"
            setOnClickListener {
                val text = input.text.toString().trim()
                if (text.isNotEmpty()) {
                    todos.add(Todo(text, false))
                    input.text.clear()
                    persistAndRender()
                }
            }
        }
        listLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val show = Button(this).apply {
            text = "Now Barに表示"
            setOnClickListener {
                TodoStore.notifyNowBar(this@MainActivity)
                updateStatus()
                Toast.makeText(this@MainActivity, "ロック画面で確認してみて", Toast.LENGTH_SHORT).show()
            }
        }
        val clearDone = Button(this).apply {
            text = "完了済みを消す"
            setOnClickListener {
                todos.removeAll { it.done }
                persistAndRender()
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
        status = TextView(this).apply { setTextColor(Color.LTGRAY) }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(56, 72, 56, 56)
            setBackgroundColor(Color.parseColor("#101016"))
            addView(title)
            addView(input)
            addView(add)
            addView(listLayout)
            addView(show)
            addView(clearDone)
            addView(settings)
            addView(status)
        }
        setContentView(ScrollView(this).apply { addView(root) })

        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        render()
        updateStatus()
    }

    override fun onResume() {
        super.onResume()
        todos = TodoStore.load(this)
        render()
        updateStatus()
    }

    private fun persistAndRender() {
        TodoStore.save(this, todos)
        TodoStore.notifyNowBar(this)
        render()
    }

    private fun render() {
        if (!::listLayout.isInitialized) return
        listLayout.removeAllViews()
        todos.forEachIndexed { index, todo ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(24, 16, 24, 16)
                setBackgroundColor(Color.parseColor("#1A1A22"))
            }
            val check = CheckBox(this).apply {
                isChecked = todo.done
                setOnCheckedChangeListener { _, checked ->
                    todos[index] = todos[index].copy(done = checked)
                    persistAndRender()
                }
            }
            val label = TextView(this).apply {
                text = todo.text
                textSize = 17f
                setTextColor(if (todo.done) Color.GRAY else Color.WHITE)
                if (todo.done) paintFlags = paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val delete = Button(this).apply {
                text = "✕"
                setOnClickListener {
                    todos.removeAt(index)
                    persistAndRender()
                }
            }
            row.addView(check)
            row.addView(label)
            row.addView(delete)
            listLayout.addView(row)
        }
        val remaining = todos.count { !it.done }
        status.text = "残り${remaining}件"
    }

    private fun updateStatus() {
        val nm = getSystemService(NotificationManager::class.java)
        val remaining = todos.count { !it.done }
        status.text = "残り${remaining}件 / canPostPromotedNotifications: ${nm.canPostPromotedNotifications()}"
    }
}
