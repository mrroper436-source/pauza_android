package com.pauza.app

import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import java.util.Locale

class MainActivity : Activity() {
    private var startMinute = 1350
    private var endMinute = 420
    private var enabled = false
    private val selectedApps = mutableSetOf<String>()

    private lateinit var message: EditText
    private lateinit var usageStatus: TextView
    private lateinit var overlayStatus: TextView
    private lateinit var selectedCount: TextView
    private lateinit var selectedIcons: LinearLayout
    private lateinit var startButton: TextView
    private lateinit var endButton: TextView
    private lateinit var enableCheck: CheckBox

    private val pageColor = Color.rgb(246, 245, 250)
    private val inkColor = Color.rgb(35, 33, 42)
    private val mutedColor = Color.rgb(112, 108, 121)
    private val accentColor = Color.rgb(103, 80, 164)
    private val greenColor = Color.rgb(40, 125, 85)
    private val redColor = Color.rgb(190, 65, 65)

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int = 20, stroke: Int = 0): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (stroke != 0) setStroke(dp(1), stroke)
        }

    private fun label(text: String, size: Float = 14f, color: Int = mutedColor, bold: Boolean = false) =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }

    private fun space(height: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(height))
    }

    private fun action(text: String, primary: Boolean = false, onClick: () -> Unit) =
        TextView(this).apply {
            this.text = text
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(if (primary) Color.WHITE else accentColor)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(if (primary) accentColor else Color.rgb(242, 239, 249), 15)
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(18), dp(18), dp(18))
        background = rounded(Color.WHITE, 22, Color.rgb(235, 232, 241))
        elevation = dp(1).toFloat()
    }

    private fun addCard(body: LinearLayout, view: View) {
        body.addView(view, LinearLayout.LayoutParams(-1, -2))
        body.addView(space(14))
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.statusBarColor = pageColor
        window.navigationBarColor = Color.WHITE
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        startMinute = Schedule.start(this)
        endMinute = Schedule.end(this)
        enabled = Schedule.enabled(this)
        selectedApps.addAll(Schedule.packages(this))

        val scroll = ScrollView(this).apply {
            setBackgroundColor(pageColor)
            isFillViewport = true
            clipToPadding = false
        }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(30))
        }
        scroll.addView(body)
        if (Build.VERSION.SDK_INT >= 35) {
            scroll.setOnApplyWindowInsetsListener { view, windowInsets ->
                val bars = windowInsets.getInsets(android.view.WindowInsets.Type.systemBars())
                view.setPadding(0, bars.top, 0, bars.bottom)
                windowInsets
            }
        }

        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        brand.addView(TextView(this).apply {
            text = "◷"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = rounded(accentColor, 16)
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        val brandText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }
        brandText.addView(label("ПАУЗА", 12f, accentColor, true))
        brandText.addView(label("Контроль времени в приложениях", 13f, mutedColor))
        brand.addView(brandText)
        body.addView(brand)
        body.addView(space(20))
        body.addView(TextView(this).apply {
            text = "Верни себе\nсвоё время"
            textSize = 31f
            setTextColor(inkColor)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setLineSpacing(dp(1).toFloat(), 1f)
        })
        body.addView(space(8))
        body.addView(label("Выбери приложения и задай часы, когда им пора отдохнуть.", 15f))
        body.addView(space(22))

        val scheduleCard = card()
        scheduleCard.addView(label("РАСПИСАНИЕ", 12f, accentColor, true))
        scheduleCard.addView(space(12))
        val timeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        startButton = TextView(this).apply {
            textSize = 21f
            setTextColor(inkColor)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = rounded(Color.rgb(247, 246, 250), 15)
            gravity = Gravity.CENTER
            setOnClickListener { chooseTime(true) }
        }
        endButton = TextView(this).apply {
            textSize = 21f
            setTextColor(inkColor)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = rounded(Color.rgb(247, 246, 250), 15)
            gravity = Gravity.CENTER
            setOnClickListener { chooseTime(false) }
        }
        val startTile = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        startTile.addView(label("НАЧАЛО", 11f, mutedColor, true))
        startTile.addView(space(5))
        startTile.addView(startButton, LinearLayout.LayoutParams(-1, -2))
        val endTile = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        endTile.addView(label("ОКОНЧАНИЕ", 11f, mutedColor, true))
        endTile.addView(space(5))
        endTile.addView(endButton, LinearLayout.LayoutParams(-1, -2))
        timeRow.addView(startTile, LinearLayout.LayoutParams(0, -2, 1f))
        timeRow.addView(View(this), LinearLayout.LayoutParams(dp(10), 1))
        timeRow.addView(endTile, LinearLayout.LayoutParams(0, -2, 1f))
        scheduleCard.addView(timeRow)
        scheduleCard.addView(space(10))
        scheduleCard.addView(label("Можно задавать ночной интервал, например 22:30–07:00.", 12f))
        addCard(body, scheduleCard)

        val appsCard = card()
        appsCard.addView(label("ПРИЛОЖЕНИЯ И ИГРЫ", 12f, accentColor, true))
        appsCard.addView(space(6))
        selectedCount = label("", 15f, inkColor, true)
        appsCard.addView(selectedCount)
        appsCard.addView(space(12))
        selectedIcons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        appsCard.addView(selectedIcons)
        appsCard.addView(space(12))
        appsCard.addView(action("Выбрать приложения  ›") { chooseApps() })
        addCard(body, appsCard)

        val messageCard = card()
        messageCard.addView(label("ТЕКСТ ПРЕДУПРЕЖДЕНИЯ", 12f, accentColor, true))
        messageCard.addView(space(8))
        message = EditText(this).apply {
            hint = "Например: Пора сделать перерыв. Вернись позже."
            textSize = 15f
            setTextColor(inkColor)
            setHintTextColor(Color.rgb(155, 151, 164))
            minLines = 3
            gravity = Gravity.TOP
            setPadding(dp(14), dp(13), dp(14), dp(13))
            background = rounded(Color.rgb(249, 248, 251), 15, Color.rgb(235, 232, 241))
            setText(Schedule.message(this@MainActivity))
        }
        messageCard.addView(message, LinearLayout.LayoutParams(-1, -2))
        addCard(body, messageCard)

        val enabledCard = card()
        enableCheck = CheckBox(this).apply {
            text = "Включить блокировку по расписанию"
            textSize = 15f
            setTextColor(inkColor)
            buttonTintList = android.content.res.ColorStateList.valueOf(accentColor)
            isChecked = enabled
            setOnCheckedChangeListener { _, checked -> enabled = checked }
        }
        enabledCard.addView(enableCheck)
        enabledCard.addView(space(4))
        enabledCard.addView(label("Пауза будет срабатывать автоматически в заданное время.", 12f))
        addCard(body, enabledCard)

        val permissionsCard = card()
        permissionsCard.addView(label("НАСТРОЙКА ДОСТУПОВ", 12f, accentColor, true))
        permissionsCard.addView(space(6))
        permissionsCard.addView(label("Нужно один раз разрешить Android видеть активное приложение и показывать предупреждение поверх него.", 13f))
        permissionsCard.addView(space(14))
        usageStatus = label("", 14f, redColor, true)
        overlayStatus = label("", 14f, redColor, true)
        permissionsCard.addView(usageStatus)
        permissionsCard.addView(space(7))
        permissionsCard.addView(overlayStatus)
        permissionsCard.addView(space(14))
        permissionsCard.addView(action("1. Разблокировать системные доступы") {
            showRestrictedSettingsGuide()
        })
        permissionsCard.addView(space(8))
        permissionsCard.addView(action("2. Доступ к статистике приложений") {
            openUsageSettings()
        })
        permissionsCard.addView(space(8))
        permissionsCard.addView(action("3. Разрешить показ поверх окон") {
            openOverlaySettings()
        })
        addCard(body, permissionsCard)

        body.addView(action("СОХРАНИТЬ И ЗАПУСТИТЬ ПАУЗУ", true) { saveAndStart() })
        body.addView(space(12))
        body.addView(label("Настройки хранятся на телефоне. Служба специальных возможностей не используется.", 12f))
        setContentView(scroll)
        refresh()
    }

    override fun onResume() {
        super.onResume()
        if (::usageStatus.isInitialized) {
            refresh()
            if (Schedule.enabled(this) && Schedule.packages(this).isNotEmpty() &&
                hasUsageAccess() && Settings.canDrawOverlays(this) &&
                hasNotificationPermission()) {
                startMonitor()
            }
        }
    }

    private val notificationRequestCode = 204

    private fun hasNotificationPermission(): Boolean {
        return Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    private fun requestNotificationPermissionThenStart() {
        if (Build.VERSION.SDK_INT >= 33 && !hasNotificationPermission()) {
            requestPermissions(
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                notificationRequestCode
            )
            return
        }
        startMonitor()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == notificationRequestCode) {
            if (hasNotificationPermission()) {
                startMonitor()
            } else {
                Toast.makeText(
                    this,
                    "Разреши уведомления для «Паузы» в настройках Android, иначе статус работы не будет виден.",
                    Toast.LENGTH_LONG
                ).show()
                try {
                    startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(
                        Settings.EXTRA_APP_PACKAGE, packageName
                    ))
                } catch (_: Exception) { openAppInfo() }
            }
        }
    }

    private fun hasUsageAccess(): Boolean {
        return try {
            val ops = getSystemService(APP_OPS_SERVICE) as android.app.AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= 29) {
                ops.unsafeCheckOpNoThrow(
                    "android:get_usage_stats", android.os.Process.myUid(), packageName
                )
            } else {
                @Suppress("DEPRECATION")
                ops.checkOpNoThrow(
                    "android:get_usage_stats", android.os.Process.myUid(), packageName
                )
            }
            mode == android.app.AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) { false }
    }

    private fun refresh() {
        startButton.text = String.format(Locale.getDefault(), "%02d:%02d",
            startMinute / 60, startMinute % 60)
        endButton.text = String.format(Locale.getDefault(), "%02d:%02d",
            endMinute / 60, endMinute % 60)
        val usage = hasUsageAccess()
        val overlay = Settings.canDrawOverlays(this)
        usageStatus.text = "● Статистика использования: " + if (usage) "разрешена" else "не разрешена"
        usageStatus.setTextColor(if (usage) greenColor else redColor)
        overlayStatus.text = "● Показ поверх окон: " + if (overlay) "разрешён" else "не разрешён"
        overlayStatus.setTextColor(if (overlay) greenColor else redColor)
        selectedCount.text = "Выбрано приложений: " + selectedApps.size
        refreshSelectedIcons()
    }

    private fun refreshSelectedIcons() {
        if (!::selectedIcons.isInitialized) return
        selectedIcons.removeAllViews()
        if (selectedApps.isEmpty()) {
            selectedIcons.addView(label("Пока ничего не выбрано", 13f))
            return
        }
        val packages = selectedApps.toList()
        packages.take(7).forEach { pkg ->
            try {
                val image = ImageView(this).apply {
                    setImageDrawable(packageManager.getApplicationIcon(pkg))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setPadding(dp(2), dp(2), dp(2), dp(2))
                    background = rounded(Color.rgb(247, 246, 250), 12)
                }
                val lp = LinearLayout.LayoutParams(dp(40), dp(40))
                lp.marginEnd = dp(7)
                selectedIcons.addView(image, lp)
            } catch (_: Exception) { }
        }
        if (packages.size > 7) {
            selectedIcons.addView(label("+" + (packages.size - 7), 13f, accentColor, true))
        }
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
        val apps = packageManager.queryIntentActivities(launcher, 0)
            .mapNotNull { it.activityInfo?.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != packageName &&
                (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 &&
                (it.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0 }
            .sortedBy { packageManager.getApplicationLabel(it).toString().lowercase(Locale.getDefault()) }

        val installedPackages = apps.map { it.packageName }.toSet()
        selectedApps.retainAll(installedPackages)

        val draftSelected = selectedApps.toMutableSet()
        val filtered = apps.toMutableList()
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(6), dp(18), dp(4))
        }
        val search = EditText(this).apply {
            hint = "Поиск по названию"
            setSingleLine(true)
            textSize = 15f
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = rounded(Color.rgb(247, 246, 250), 14, Color.rgb(235, 232, 241))
        }
        content.addView(search, LinearLayout.LayoutParams(-1, -2))
        content.addView(space(10))
        val count = label("Выбрано: " + draftSelected.size, 13f, accentColor, true)
        content.addView(count)
        content.addView(space(6))
        val list = ListView(this).apply {
            divider = null
            dividerHeight = 0
            cacheColorHint = Color.TRANSPARENT
            choiceMode = ListView.CHOICE_MODE_NONE
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val adapter = object : BaseAdapter() {
            override fun getCount() = filtered.size
            override fun getItem(position: Int) = filtered[position]
            override fun getItemId(position: Int) = filtered[position].packageName.hashCode().toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val app = filtered[position]
                val checked = draftSelected.contains(app.packageName)
                val row = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(10), dp(7), dp(10), dp(7))
                    background = rounded(if (checked) Color.rgb(244, 240, 251) else Color.WHITE, 14)
                    minimumHeight = dp(60)
                }
                val icon = ImageView(this@MainActivity).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    try { setImageDrawable(packageManager.getApplicationIcon(app)) }
                    catch (_: Exception) { setImageResource(android.R.drawable.sym_def_app_icon) }
                }
                row.addView(icon, LinearLayout.LayoutParams(dp(42), dp(42)))
                val name = packageManager.getApplicationLabel(app).toString()
                val title = TextView(this@MainActivity).apply {
                    text = name
                    textSize = 15f
                    setTextColor(inkColor)
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setPadding(dp(12), 0, dp(6), 0)
                }
                row.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
                val check = CheckBox(this@MainActivity).apply {
                    isChecked = checked
                    isClickable = false
                    isFocusable = false
                    buttonTintList = android.content.res.ColorStateList.valueOf(accentColor)
                }
                row.addView(check)
                return row
            }
        }
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ ->
            val pkg = filtered[position].packageName
            if (draftSelected.contains(pkg)) draftSelected.remove(pkg) else draftSelected.add(pkg)
            count.text = "Выбрано: " + draftSelected.size
            adapter.notifyDataSetChanged()
        }
        content.addView(list, LinearLayout.LayoutParams(-1, dp(430)))
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, countBefore: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, countAfter: Int) {
                val query = s?.toString()?.trim()?.lowercase(Locale.getDefault()).orEmpty()
                filtered.clear()
                filtered.addAll(apps.filter {
                    packageManager.getApplicationLabel(it).toString()
                        .lowercase(Locale.getDefault()).contains(query)
                })
                adapter.notifyDataSetChanged()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        AlertDialog.Builder(this)
            .setTitle("Приложения и игры")
            .setView(content)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Готово") { _, _ ->
                selectedApps.clear()
                selectedApps.addAll(draftSelected)
                refresh()
            }
            .show()
    }

    private fun showRestrictedSettingsGuide() {
        AlertDialog.Builder(this)
            .setTitle("Снимите ограничение Android")
            .setMessage(
                "Android блокирует специальные доступы у приложения, установленного из APK. " +
                "Это защита системы, а не сбой приложения.\n\n" +
                "1. На странице сведений о «Паузе» нажмите ⋮ вверху справа.\n" +
                "2. Выберите «Разрешить ограниченные настройки» и подтвердите PIN/биометрию.\n" +
                "3. Вернитесь сюда и включите доступ к статистике и показ поверх окон.\n\n" +
                "Доступ не включается автоматически — вы сами подтверждаете каждый переключатель."
            )
            .setNegativeButton("Позже", null)
            .setPositiveButton("Открыть сведения о приложении") { _, _ -> openAppInfo() }
            .show()
    }

    private fun openAppInfo() {
        try {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + packageName)))
        } catch (_: Exception) {
            Toast.makeText(this, "Откройте настройки приложения «Пауза» вручную.", Toast.LENGTH_LONG).show()
        }
    }

    private fun openUsageSettings() {
        try {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        } catch (_: Exception) {
            Toast.makeText(this, "Не удалось открыть настройки статистики.", Toast.LENGTH_LONG).show()
        }
    }

    private fun openOverlaySettings() {
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + packageName)))
        } catch (_: Exception) {
            Toast.makeText(this, "Не удалось открыть настройки показа поверх окон.", Toast.LENGTH_LONG).show()
        }
    }

    private fun saveAndStart() {
        Schedule.save(this, startMinute, endMinute, enabled, selectedApps, message.text.toString())
        if (!enabled) {
            stopService(Intent(this, UsageMonitorService::class.java))
            Toast.makeText(this, "Расписание сохранено и выключено.", Toast.LENGTH_SHORT).show()
        } else if (selectedApps.isEmpty()) {
            Toast.makeText(this, "Сначала выбери хотя бы одно приложение.", Toast.LENGTH_LONG).show()
            return
        } else if (!hasUsageAccess()) {
            if (Build.VERSION.SDK_INT >= 33) showRestrictedSettingsGuide() else openUsageSettings()
            Toast.makeText(this, "Сначала разреши доступ к статистике приложений.", Toast.LENGTH_LONG).show()
        } else if (!Settings.canDrawOverlays(this)) {
            if (Build.VERSION.SDK_INT >= 33) showRestrictedSettingsGuide() else openOverlaySettings()
            Toast.makeText(this, "Нужно разрешить показ поверх других окон.", Toast.LENGTH_LONG).show()
        } else {
            requestNotificationPermissionThenStart()
        }
        refresh()
    }

    private fun startMonitor() {
        if (!hasUsageAccess() || !Settings.canDrawOverlays(this) || !hasNotificationPermission()) return
        try {
            val intent = Intent(this, UsageMonitorService::class.java)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
            ScheduleReceiver.schedule(this)
        } catch (e: Exception) {
            Toast.makeText(this, "Не удалось запустить мониторинг: " + e.message, Toast.LENGTH_LONG).show()
        }
    }
}
