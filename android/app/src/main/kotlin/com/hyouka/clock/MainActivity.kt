package com.hyouka.clock

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.app.NotificationManager
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputFilter
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ImageView
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast

private val MUTED = Color.rgb(150, 150, 150)
private val LINE = Color.rgb(41, 41, 41)
private val PANEL = Color.rgb(16, 16, 16)
private val DAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

class MainActivity : Activity() {
    private var tab = 0
    private lateinit var content: FrameLayout
    private lateinit var title: TextView
    private lateinit var count: TextView
    private lateinit var tabs: List<Triple<ImageView, TextView, View>>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tab = savedInstanceState?.getInt("tab") ?: 0
        title = text("", 29f).apply {
            typeface = medium()
            letterSpacing = -0.024f
        }
        count = text("", 14f).apply { setTextColor(MUTED) }
        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(26), dp(16), dp(20), dp(10))
            addView(title, LinearLayout.LayoutParams(0, -2, 1f))
            addView(count)
        }
        content = FrameLayout(this)
        val bar = LinearLayout(this).apply { setPadding(dp(25), dp(8), dp(25), dp(6)) }
        val items = listOf("Clock" to R.drawable.ic_time, "Alarm" to R.drawable.ic_alarm)
        fun space() = bar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        tabs = items.mapIndexed { index, (name, res) ->
            val icon = ImageView(this).apply { setImageResource(res) }
            val label = text(name, 12f)
            val line = View(this).apply { background = box(Color.WHITE, 2) }
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                addView(icon, LinearLayout.LayoutParams(dp(25), dp(25)))
                addView(label, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(5) })
                addView(View(context), LinearLayout.LayoutParams(1, 0, 1f))
                addView(line, LinearLayout.LayoutParams(dp(28), dp(2)))
                setOnClickListener { tab = index; render() }
            }
            space()
            bar.addView(item, LinearLayout.LayoutParams(dp(92), -1))
            Triple(icon, label, line)
        }
        space()
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            fitsSystemWindows = true
            addView(header)
            addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(bar, LinearLayout.LayoutParams(-1, dp(82)))
        })
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 4102)
        }
        restoreAlarms()
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("tab", tab)
        super.onSaveInstanceState(outState)
    }

    private fun restoreAlarms() {
        val enabled = AlarmStore.load(this).filter { it.enabled }
        if (enabled.isEmpty()) return
        if (!ClockAlarmScheduler.canScheduleExactAlarms(this)) {
            toast("Enable exact alarm access for Clock in Android settings.")
            return
        }
        enabled.forEach { a ->
            runCatching { ClockAlarmScheduler.scheduleAlarm(this, a.id, a.hour, a.minute, a.days, a.label) }
        }
    }

    private fun render() {
        title.text = if (tab == 0) "Clock" else "Alarm"
        tabs.forEachIndexed { index, (icon, label, line) ->
            val color = if (index == tab) Color.WHITE else MUTED
            icon.setColorFilter(color)
            label.setTextColor(color)
            label.typeface = if (index == tab) medium() else Typeface.DEFAULT
            line.visibility = if (index == tab) View.VISIBLE else View.INVISIBLE
        }
        val total = AlarmStore.load(this).size
        count.text = if (tab == 1 && total > 0) total.toString() else ""
        content.removeAllViews()
        content.addView(if (tab == 0) clockView() else alarmsView())
    }

    private fun clockView() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(0, 0, 0, dp(18))
        addView(clock("h:mm", 82f).apply {
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            letterSpacing = -0.043f
            fontFeatureSettings = "tnum"
        })
        addView(clock("EEEE, MMM d", 17f).apply { setPadding(0, dp(18), 0, 0) })
    }

    private fun clock(pattern: String, size: Float) = TextClock(this).apply {
        format12Hour = pattern
        format24Hour = pattern
        textSize = size
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
    }

    private fun alarmsView(): View {
        val alarms = AlarmStore.load(this)
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(10), dp(20), dp(100))
        }
        alarms.forEach { alarm ->
            val params = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }
            list.addView(row(alarm), params)
        }
        return FrameLayout(this).apply {
            addView(ScrollView(context).apply { addView(list) })
            if (alarms.isEmpty()) {
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(0, 0, 0, dp(40))
                    addView(ImageView(context).apply { setImageResource(R.drawable.ic_alarm) }, LinearLayout.LayoutParams(dp(78), dp(78)))
                    addView(text("No alarms", 24f).apply { gravity = Gravity.CENTER; typeface = medium(); setPadding(0, dp(24), 0, dp(12)) })
                    addView(text("Tap the + button to add an alarm", 14f).apply { gravity = Gravity.CENTER; setTextColor(MUTED) })
                })
            }
            val add = ImageView(context).apply {
                setImageResource(R.drawable.ic_add)
                setColorFilter(Color.BLACK)
                setPadding(dp(16), dp(16), dp(16), dp(16))
                background = circle(Color.WHITE)
                contentDescription = "Add alarm"
                setOnClickListener { edit(null) }
            }
            addView(add, FrameLayout.LayoutParams(dp(62), dp(62), Gravity.BOTTOM or Gravity.END).apply {
                setMargins(0, 0, dp(24), dp(25))
            })
        }
    }

    private fun row(alarm: Alarm) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(18), dp(12), dp(10), dp(12))
        background = GradientDrawable().apply {
            cornerRadius = dp(18).toFloat()
            setStroke(dp(1), LINE)
        }
        val color = if (alarm.enabled) Color.WHITE else MUTED
        val info = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(text(format(alarm.hour, alarm.minute), 36f).apply { setTextColor(color) })
            if (alarm.label.isNotEmpty()) addView(text(alarm.label, 14f).apply { setTextColor(color) })
            addView(text(repeatText(alarm.days), 12f).apply { setTextColor(MUTED) })
        }
        addView(info, LinearLayout.LayoutParams(0, -2, 1f))
        addView(toggle(alarm.enabled) { update(alarm, alarm.copy(enabled = !alarm.enabled)) })
        setOnClickListener { edit(alarm) }
        setOnLongClickListener {
            AlertDialog.Builder(context, R.style.ClockDialog).setTitle("Delete alarm?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete") { _, _ -> update(alarm, null) }
                .show()
            true
        }
    }

    private fun edit(old: Alarm?) {
        val now = java.util.Calendar.getInstance()
        var hour = old?.hour ?: now.get(java.util.Calendar.HOUR_OF_DAY)
        var minute = old?.minute ?: now.get(java.util.Calendar.MINUTE)
        val days = old?.days.orEmpty().toMutableSet()

        val time = text(format(hour, minute), 52f).apply {
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            setPadding(0, dp(12), 0, dp(12))
        }
        time.setOnClickListener {
            TimePickerDialog(this, R.style.ClockDialog, { _, h, m ->
                hour = h
                minute = m
                time.text = format(h, m)
            }, hour, minute, false).show()
        }
        val name = EditText(this).apply {
            setText(old?.label.orEmpty())
            hint = "Alarm name (optional)"
            setTextColor(Color.WHITE)
            setHintTextColor(MUTED)
            isSingleLine = true
            filters = arrayOf(InputFilter.LengthFilter(40))
            background = box(Color.BLACK, 14, LINE)
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        val summary = text("", 12f).apply { setTextColor(MUTED) }
        val week = LinearLayout(this).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR }
        listOf(6, 7, 1, 2, 3, 4, 5).forEachIndexed { index, day ->
            val dayName = DAYS[day - 1]
            val chip = text(dayName.take(1), 14f).apply {
                gravity = Gravity.CENTER
                typeface = medium()
                contentDescription = dayName
            }
            fun paint() {
                val chosen = day in days
                chip.isSelected = chosen
                chip.setTextColor(if (chosen) Color.BLACK else Color.WHITE)
                chip.background = circle(if (chosen) Color.WHITE else Color.BLACK).apply {
                    setStroke(dp(1), if (chosen) Color.WHITE else LINE)
                }
                summary.text = repeatText(days.toList())
            }
            paint()
            chip.setOnClickListener {
                if (!days.remove(day)) days.add(day)
                paint()
            }
            // Equal gaps between circles, flush with both edges.
            if (index > 0) week.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
            week.addView(chip, LinearLayout.LayoutParams(dp(38), dp(38)))
        }
        val dialog = Dialog(this, R.style.ClockDialog)
        val save = text(if (old == null) "Save alarm" else "Save changes", 14f).apply {
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.BLACK)
            background = box(Color.WHITE, 16)
            setOnClickListener {
                val id = old?.id ?: (System.currentTimeMillis() * 1000 % 9000000 + 1).toInt()
                val label = name.text.toString().trim()
                update(old, Alarm(id, hour, minute, label, days.sorted(), old?.enabled ?: true))
                dialog.dismiss()
            }
        }
        fun top(margin: Int, height: Int = -2, width: Int = -1) =
            LinearLayout.LayoutParams(width, height).apply { topMargin = dp(margin) }
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(16), dp(24), dp(24))
            addView(View(context).apply { background = box(MUTED, 2) },
                top(0, dp(4), dp(32)).apply { gravity = Gravity.CENTER_HORIZONTAL })
            addView(text(if (old == null) "New alarm" else "Edit alarm", 24f).apply { typeface = medium() }, top(22))
            addView(time, top(18))
            addView(name, top(16))
            addView(text("Repeat", 13f).apply { setTextColor(MUTED) }, top(16))
            addView(week, top(12))
            addView(summary, top(8))
            addView(save, top(24, dp(52)))
        }
        val sheet = ScrollView(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.BLACK)
                setStroke(dp(1), LINE)
                val r = dp(24).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            }
            addView(form)
        }
        dialog.setContentView(sheet)
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setGravity(Gravity.BOTTOM)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        dialog.show()
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    /** Replaces [old] with [new]; a null [new] deletes the alarm. */
    private fun update(old: Alarm?, new: Alarm?) {
        val id = old?.id ?: new?.id ?: return
        ClockAlarmScheduler.cancelAlarm(this, id)
        val alarms = AlarmStore.load(this).filter { it.id != id } + listOfNotNull(new)
        AlarmStore.save(this, alarms)
        if (new?.enabled == true) schedule(new)
        content.post { render() }
    }

    private fun schedule(alarm: Alarm) {
        if (!ClockAlarmScheduler.canScheduleExactAlarms(this)) {
            toast("Enable exact alarm access for Clock, then save the alarm again.")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) openSettings(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            return
        }
        try {
            ClockAlarmScheduler.scheduleAlarm(this, alarm.id, alarm.hour, alarm.minute, alarm.days, alarm.label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                !getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
            ) {
                openSettings(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
            }
        } catch (_: Exception) {
            toast("Could not schedule alarm. Check Android alarm permissions.")
        }
    }

    private fun openSettings(action: String) = startActivity(Intent(action, Uri.parse("package:$packageName")))

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    private fun text(value: String, size: Float) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(Color.WHITE)
    }

    private fun circle(color: Int) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
    }

    private fun medium() = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    private fun box(color: Int, radius: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    private fun toggle(on: Boolean, onTap: () -> Unit) = FrameLayout(this).apply {
        layoutParams = LinearLayout.LayoutParams(dp(52), dp(32))
        background = box(if (on) Color.WHITE else Color.rgb(48, 48, 48), 16, LINE)
        val size = dp(if (on) 24 else 16)
        val thumb = View(context).apply { background = circle(if (on) Color.BLACK else MUTED) }
        addView(thumb, FrameLayout.LayoutParams(size, size, Gravity.CENTER_VERTICAL or if (on) Gravity.RIGHT else Gravity.LEFT).apply {
            setMargins(dp(if (on) 4 else 8), 0, dp(if (on) 4 else 8), 0)
        })
        contentDescription = if (on) "Alarm on" else "Alarm off"
        setOnClickListener { onTap() }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun format(hour: Int, minute: Int): String {
        val h = if (hour % 12 == 0) 12 else hour % 12
        return "$h:${minute.toString().padStart(2, '0')} ${if (hour < 12) "AM" else "PM"}"
    }

    private fun repeatText(days: List<Int>) = when (days.size) {
        0 -> "Once"
        7 -> "Every day"
        else -> days.sortedBy { (it + 1) % 7 }.joinToString(" · ") { DAYS[it - 1] }
    }
}
