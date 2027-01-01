package com.example.mytvboard

import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.json.JSONObject
import java.net.URL
import java.util.concurrent.Executors
import kotlin.math.roundToInt

data class AppInfo(
    val label: String,
    val packageName: String,
    val icon: Drawable,
    val priority: Int = 999,
    val isSystemSettings: Boolean = false
)

class MainActivity : AppCompatActivity() {

    private lateinit var weatherIcon: TextView
    private lateinit var weatherTemp: TextView
    private lateinit var weatherDesc: TextView
    private lateinit var appRecyclerView: RecyclerView

    private val handler = Handler(Looper.getMainLooper())
    private val updateIntervalMs = 30 * 60 * 1000L

    private val favoriteKeywords = listOf(
        "youtube", "smarttube", "netflix", "disney", "bahamut",
        "iqiyi", "litv", "4gtv", "linetv", "kktv",
        "hamivideo", "myvideo", "friday", "spotify", "plex",
        "kodi", "downloader", "file", "sendfiles"
    )

    private val hiddenKeywords = listOf(
        "android.tv.settings", "vending", "googlequicksearchbox",
        "inputmethod", "screensaver", "feedback", "backdrop"
    )

    private val weatherRunnable = object : Runnable {
        override fun run() {
            fetchLocationAndWeather()
            handler.postDelayed(this, updateIntervalMs)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_main)
        hideSystemUI()

        weatherIcon = findViewById(R.id.weatherIcon)
        weatherTemp = findViewById(R.id.weatherTemp)
        weatherDesc = findViewById(R.id.weatherDesc)
        appRecyclerView = findViewById(R.id.appRecyclerView)

        setupAppList()
        handler.post(weatherRunnable)
    }

    private fun setupAppList() {
        val pm = packageManager
        val appMap = LinkedHashMap<String, AppInfo>()

        fun getPriority(pkg: String, label: String): Int {
            val target = "${pkg.lowercase()} ${label.lowercase()}"
            val idx = favoriteKeywords.indexOfFirst { target.contains(it) }
            return if (idx != -1) idx else 500
        }

        fun shouldHide(pkg: String): Boolean {
            if (pkg == packageName) return true
            val lowerPkg = pkg.lowercase()
            return hiddenKeywords.any { lowerPkg.contains(it) }
        }

        val tvIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        }
        for (info in pm.queryIntentActivities(tvIntent, 0)) {
            val pkg = info.activityInfo.packageName
            if (!shouldHide(pkg)) {
                val label = info.loadLabel(pm).toString()
                val icon = info.activityInfo.loadBanner(pm) ?: info.loadIcon(pm)
                appMap[pkg] = AppInfo(label, pkg, icon, getPriority(pkg, label))
            }
        }

        val mobileIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        for (info in pm.queryIntentActivities(mobileIntent, 0)) {
            val pkg = info.activityInfo.packageName
            if (!shouldHide(pkg) && !appMap.containsKey(pkg)) {
                val label = info.loadLabel(pm).toString()
                appMap[pkg] = AppInfo(label, pkg, info.loadIcon(pm), getPriority(pkg, label))
            }
        }

        val sortedApps = appMap.values
            .sortedWith(compareBy({ it.priority }, { it.label }))
            .take(12)
            .toMutableList()

        val settingsIcon = ContextCompat.getDrawable(this, android.R.drawable.ic_menu_manage)!!
        sortedApps.add(
            AppInfo(
                label = "電視設定",
                packageName = "settings",
                icon = settingsIcon,
                priority = 999,
                isSystemSettings = true
            )
        )

        appRecyclerView.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        appRecyclerView.adapter = AppAdapter(sortedApps) { app ->
            if (app.isSystemSettings) {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } else {
                val launchIntent = pm.getLeanbackLaunchIntentForPackage(app.packageName)
                    ?: pm.getLaunchIntentForPackage(app.packageName)
                launchIntent?.let { startActivity(it) }
            }
        }

        appRecyclerView.post {
            appRecyclerView.findViewHolderForAdapterPosition(0)?.itemView?.requestFocus()
        }
    }

    private fun fetchLocationAndWeather() {
        Executors.newSingleThreadExecutor().execute {
            try {
                var city = "高雄市"
                var lat = 22.6273
                var lon = 120.3014

                try {
                    val geoJson = JSONObject(URL("https://ipwho.is").readText())
                    if (geoJson.optBoolean("success", false)) {
                        city = geoJson.optString("city", city)
                        lat = geoJson.optDouble("latitude", lat)
                        lon = geoJson.optDouble("longitude", lon)
                    }
                } catch (_: Exception) { }

                val weatherUrl = "https://open-meteo.com"
                val weatherJson = JSONObject(URL(weatherUrl).readText()).getJSONObject("current")
                val temp = weatherJson.getDouble("temperature_2m").roundToInt()
                val code = weatherJson.getInt("weather_code")
                val (icon, desc) = parseWeatherCode(code)

                runOnUiThread {
                    weatherIcon.text = icon
                    weatherTemp.text = "${temp}°C"
                    weatherDesc.text = "$city · $desc"
                }
            } catch (e: Exception) {
                runOnUiThread {
                    weatherDesc.text = "網路連線異常"
                }
            }
        }
    }

    private fun parseWeatherCode(code: Int): Pair<String, String> {
        return when (code) {
            0 -> "☀️" to "晴朗"
            1, 2 -> "⛅" to "晴時多雲"
            3 -> "☁️" to "陰天"
            45, 48 -> "🌫️" to "有霧"
            51, 53, 55, 61, 63, 65 -> "🌧️" to "下雨"
            80, 81, 82 -> "🌦️" to "陣雨"
            95, 96, 99 -> "⛈️" to "雷雨"
            else -> "🌤️" to "多雲"
        }
    }

    private fun hideSystemUI() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_FULLSCREEN
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(weatherRunnable)
    }
}

class AppAdapter(
    private val apps: List<AppInfo>,
    private val onClick: (AppInfo) -> Unit
) : RecyclerView.Adapter<AppAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.appIcon)
        val name: TextView = view.findViewById(R.id.appName)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val app = apps[position]
        holder.name.text = app.label
        holder.icon.setImageDrawable(app.icon)

        holder.itemView.setOnFocusChangeListener { v, hasFocus ->
            val scale = if (hasFocus) 1.08f else 1.0f
            v.animate().scaleX(scale).scaleY(scale).setDuration(150).start()
        }

        holder.itemView.setOnClickListener { onClick(app) }
    }

    override fun getItemCount() = apps.size
}
