package com.hyouka.clock

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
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
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast

private val MUTED = Color.rgb(150, 150, 150)
private val LINE = Color.rgb(41, 41, 41)
private val DAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

class MainActivity : Activity() {
    private var tab = 0
    private lateinit var content: FrameLayout
    private lateinit var title: TextView
    private lateinit var tabs: List<TextView>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tab = savedInstanceState?.getInt("tab") ?: 0
        title = text("", 29f).apply { setPadding(dp(26), dp(16), dp(20), dp(10)) }
        content = FrameLayout(this)
        tabs = listOf("Clock", "Alarm").mapIndexed { index, name ->
            text(name, 15f).apply {
                gravity = Gravity.CENTER
                setOnClickListener { tab = index; render() }
            }
        }
        val bar = LinearLayout(this).apply {
            tabs.forEach { addView(it, LinearLayout.LayoutParams(0, dp(72), 1f)) }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            fitsSystemWindows = true
            addView(title)
            addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(bar)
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
        tabs.forEachIndexed { index, view ->
            view.setTextColor(if (index == tab) Color.WHITE else MUTED)
            view.typeface = if (index == tab) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        content.removeAllViews()
        content.addView(if (tab == 0) clockView() else alarmsView())
    }

    private fun clockView() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        addView(clock("h:mm", 82f).apply { typeface = Typeface.create("sans-serif-light", Typeface.NORMAL) })
        addView(clock("EEEE, MMM d", 17f))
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
                addView(text("No alarms\nTap the + button to add an alarm", 18f).apply { gravity = Gravity.CENTER })
            }
            val add = text("+", 32f).apply {
                gravity = Gravity.CENTER
                includeFontPadding = false
                setTextColor(Color.BLACK)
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
        addView(Switch(context).apply {
            isChecked = alarm.enabled
            val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
            thumbTintList = ColorStateList(states, intArrayOf(Color.WHITE, MUTED))
            trackTintList = ColorStateList(states, intArrayOf(Color.WHITE, MUTED))
            setOnCheckedChangeListener { _, on -> update(alarm, alarm.copy(enabled = on)) }
        })
        setOnClickListener { edit(alarm) }
        setOnLongClickListener {
            AlertDialog.Builder(context).setTitle("Delete alarm?")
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

        val time = text(format(hour, minute), 48f).apply { gravity = Gravity.CENTER }
        time.setOnClickListener {
            TimePickerDialog(this, { _, h, m ->
                hour = h
                minute = m
                time.text = format(h, m)
            }, hour, minute, false).show()
        }
        val name = EditText(this).apply {
            setText(old?.label.orEmpty())
            hint = "Alarm name (optional)"
            isSingleLine = true
            filters = arrayOf(InputFilter.LengthFilter(40))
        }
        val week = LinearLayout(this)
        DAYS.forEachIndexed { index, dayName ->
            val day = index + 1
            val chip = text(dayName.take(1), 14f).apply {
                gravity = Gravity.CENTER
                contentDescription = dayName
            }
            fun paint() {
                val chosen = day in days
                chip.isSelected = chosen
                chip.setTextColor(if (chosen) Color.BLACK else Color.WHITE)
                chip.background = circle(if (chosen) Color.WHITE else LINE)
            }
            paint()
            chip.setOnClickListener {
                if (!days.remove(day)) days.add(day)
                paint()
            }
            val cell = FrameLayout(this)
            cell.addView(chip, FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER))
            week.addView(cell, LinearLayout.LayoutParams(0, dp(44), 1f))
        }
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(time)
            addView(name)
            addView(week)
        }
        AlertDialog.Builder(this)
            .setTitle(if (old == null) "New alarm" else "Edit alarm")
            .setView(ScrollView(this).apply { addView(form) })
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val id = old?.id ?: (System.currentTimeMillis() * 1000 % 9000000 + 1).toInt()
                val label = name.text.toString().trim()
                update(old, Alarm(id, hour, minute, label, days.sorted(), old?.enabled ?: true))
            }
            .show()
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

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun format(hour: Int, minute: Int): String {
        val h = if (hour % 12 == 0) 12 else hour % 12
        return "$h:${minute.toString().padStart(2, '0')} ${if (hour < 12) "AM" else "PM"}"
    }

    private fun repeatText(days: List<Int>) = when (days.size) {
        0 -> "Once"
        7 -> "Every day"
        else -> days.sorted().joinToString(" · ") { DAYS[it - 1] }
    }
}
