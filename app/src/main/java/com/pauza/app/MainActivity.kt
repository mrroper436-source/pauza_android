package com.pauza.app

import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.provider.Settings
import android.net.Uri
import android.view.View
import android.widget.*
import java.util.Locale

class MainActivity : Activity() {
    private var startMinute = 1350
    private var endMinute = 420
    private var enabled = false
    private val selectedApps = mutableSetOf<String>()
    private lateinit var message: EditText
    private lateinit var info: TextView
    private lateinit var startButton: Button
    private lateinit var endButton: Button
    private lateinit var enableCheck: CheckBox

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        startMinute = Schedule.start(this)
        endMinute = Schedule.end(this)
        enabled = Schedule.enabled(this)
        selectedApps.addAll(Schedule.packages(this))

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(18))
        }
        val scroll = ScrollView(this)
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(body)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        body.addView(TextView(this).apply { text = "Пауза"; textSize = 30f })
        body.addView(TextView(this).apply {
            text = "Блокировка выбранных приложений по местному времени"
            textSize = 14f
        })
        startButton = Button(this).apply { setOnClickListener { chooseTime(true) } }
        body.addView(startButton)
        endButton = Button(this).apply { setOnClickListener { chooseTime(false) } }
        body.addView(endButton)
        body.addView(Button(this).apply {
            text = "Выбрать приложения и игры"
            setOnClickListener { chooseApps() }
        })
        message = EditText(this).apply {
            hint = "Текст предупреждения"
            minLines = 2
            setText(Schedule.message(this@MainActivity))
        }
        body.addView(message)
        enableCheck = CheckBox(this).apply {
            text = "Включить блокировку по расписанию"
            isChecked = enabled
            setOnCheckedChangeListener { _, checked -> enabled = checked }
        }
        body.addView(enableCheck)
        body.addView(Button(this).apply {
            text = "Сохранить и запустить"
            setOnClickListener { saveAndStart() }
        })
        body.addView(Button(this).apply {
            text = "Разрешить доступ к статистике использования"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
        })
        body.addView(Button(this).apply {
            text = "Разрешить показ поверх других окон"
            setOnClickListener {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName"))
                )
            }
        })
        info = TextView(this).apply {
            textSize = 14f
            setPadding(0, dp(12), 0, 0)
        }
        body.addView(info)
        setContentView(root)
        refresh()
    }

    override fun onResume() {
        super.onResume()
        if (::info.isInitialized) refresh()
    }

    private fun hasUsageAccess(): Boolean {
        val ops = getSystemService(APP_OPS_SERVICE) as android.app.AppOpsManager
        val mode = if (android.os.Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(
                "android:get_usage_stats", android.os.Process.myUid(), packageName
            )
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(
                "android:get_usage_stats", android.os.Process.myUid(), packageName
            )
        }
        return mode == android.app.AppOpsManager.MODE_ALLOWED
    }

    private fun refresh() {
        startButton.text = String.format(Locale.getDefault(), "Начало: %02d:%02d",
            startMinute / 60, startMinute % 60)
        endButton.text = String.format(Locale.getDefault(), "Окончание: %02d:%02d",
            endMinute / 60, endMinute % 60)
        val usage = hasUsageAccess()
        val overlay = Settings.canDrawOverlays(this)
        info.text = "Выбрано приложений: ${selectedApps.size}\n" +
            "Доступ к статистике: ${if (usage) "разрешён" else "не разрешён"}\n" +
            "Показ поверх окон: ${if (overlay) "разрешён" else "не разрешён"}\n" +
            "Служба специальных возможностей не используется."
    }

    private fun chooseTime(isStart: Boolean) {
        val value = if (isStart) startMinute else endMinute
        TimePickerDialog(this, { _, hour, minute ->
            if (isStart) startMinute = hour * 60 + minute
            else endMinute = hour * 60 + minute
            refresh()
        }, value / 60, value % 60, true).show()
    }

    private fun chooseApps() {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val list = packageManager.queryIntentActivities(launcher, 0)
            .map { it.activityInfo.packageName }
            .distinct()
            .filter { it != packageName }
            .mapNotNull { name ->
                try {
                    val app = packageManager.getApplicationInfo(name, 0)
                    if ((app.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                        (app.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0) null
                    else app
                } catch (_: Exception) { null }
            }
            .sortedBy { packageManager.getApplicationLabel(it).toString().lowercase() }

        val labels = list.map { packageManager.getApplicationLabel(it).toString() }.toTypedArray()
        val checked = BooleanArray(list.size) { selectedApps.contains(list[it].packageName) }
        AlertDialog.Builder(this)
            .setTitle("Выберите приложения")
            .setMultiChoiceItems(labels, checked) { _, index, isChecked ->
                val pkg = list[index].packageName
                if (isChecked) selectedApps.add(pkg) else selectedApps.remove(pkg)
            }
            .setPositiveButton("Готово", null)
            .show()
    }

    private fun saveAndStart() {
        Schedule.save(this, startMinute, endMinute, enabled, selectedApps, message.text.toString())
        if (!enabled || selectedApps.isEmpty()) {
            stopService(Intent(this, UsageMonitorService::class.java))
            Toast.makeText(this, "Настройки сохранены", Toast.LENGTH_SHORT).show()
        } else if (!hasUsageAccess() || !Settings.canDrawOverlays(this)) {
            refresh()
            Toast.makeText(this,
                "Разреши оба доступа кнопками выше, затем снова нажми «Сохранить и запустить».",
                Toast.LENGTH_LONG).show()
        } else {
            try {
                startForegroundService(Intent(this, UsageMonitorService::class.java))
                Toast.makeText(this, "Защита запущена", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Не удалось запустить мониторинг: ${e.message}",
                    Toast.LENGTH_LONG).show()
            }
        }
        refresh()
    }
}