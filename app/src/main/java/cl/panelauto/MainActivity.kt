package cl.panelauto

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import cl.panelauto.core.Arrow
import cl.panelauto.core.RoadFile
import cl.panelauto.core.RoadMatcher
import cl.panelauto.core.SpeedFilter
import cl.panelauto.core.SunCalc
import cl.panelauto.core.TurnLanes
import cl.panelauto.core.Way
import cl.panelauto.data.DataDownloader
import cl.panelauto.media.MediaControl
import cl.panelauto.ui.IconButton
import cl.panelauto.ui.MiniMapView
import cl.panelauto.ui.Palette
import cl.panelauto.ui.RoadView
import cl.panelauto.ui.SpeedView
import java.util.concurrent.Executors

class MainActivity : Activity(), LocationListener {
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()

    private lateinit var road: RoadView
    private lateinit var speedView: SpeedView
    private lateinit var miniMap: MiniMapView
    private lateinit var fullMap: MiniMapView
    private lateinit var titleText: TextView
    private lateinit var artistText: TextView
    private lateinit var musicLabel: TextView
    private lateinit var permButton: TextView
    private lateinit var root: FrameLayout
    private lateinit var leftCol: LinearLayout
    private lateinit var rightCol: LinearLayout
    private lateinit var bar: LinearLayout
    private val iconButtons = ArrayList<IconButton>()
    private val barLabels = ArrayList<TextView>()

    private lateinit var media: MediaControl
    private lateinit var downloader: DataDownloader
    @Volatile private var roads: RoadFile? = null

    private val speedFilter = SpeedFilter()
    private var lastBearing = 0f
    private var lastLat = -33.45
    private var lastLon = -70.66
    private var lastFixMs = 0L
    private var night: Boolean? = null
    private var palette = Palette.NIGHT

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        media = MediaControl(this) { title, artist -> main.post { showSong(title, artist) } }
        downloader = DataDownloader(this)
        buildUi()
        applyPalette(Palette.NIGHT)
    }

    // ---------- Interfaz ----------

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)

    private fun buildUi() {
        root = FrameLayout(this)
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        // Izquierda: música
        leftCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14f).toInt(), dp(10f).toInt(), dp(10f).toInt(), dp(10f).toInt())
        }
        musicLabel = TextView(this).apply { text = "MÚSICA"; setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f); letterSpacing = 0.1f }
        titleText = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f); typeface = Typeface.DEFAULT_BOLD
            maxLines = 2; ellipsize = TextUtils.TruncateAt.END
        }
        artistText = TextView(this).apply { setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f); maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        for ((icon, action) in listOf(
            IconButton.Icon.PREV to { media.previous() },
            IconButton.Icon.PLAY_PAUSE to { media.playPause() },
            IconButton.Icon.NEXT to { media.next() },
        )) {
            val b = IconButton(this, icon).apply { setOnClickListener { action() } }
            iconButtons.add(b)
            controls.addView(b, LinearLayout.LayoutParams(0, dp(72f).toInt(), 1f))
        }
        permButton = TextView(this).apply {
            text = "Permitir ver canción"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(10f).toInt(), dp(8f).toInt(), dp(10f).toInt(), dp(8f).toInt())
            gravity = Gravity.CENTER
            setOnClickListener { try { startActivity(media.permissionIntent()) } catch (_: Exception) {} }
        }
        leftCol.addView(musicLabel)
        leftCol.addView(titleText, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6f).toInt() })
        leftCol.addView(artistText)
        leftCol.addView(controls, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14f).toInt() })
        leftCol.addView(permButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10f).toInt() })

        // Centro: carretera
        road = RoadView(this)

        // Derecha: velocidad + mini mapa
        rightCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        speedView = SpeedView(this)
        miniMap = MiniMapView(this, radiusM = 180.0).apply { setOnClickListener { fullMap.visibility = View.VISIBLE } }
        rightCol.addView(speedView, LinearLayout.LayoutParams(-1, 0, 0.42f))
        rightCol.addView(miniMap, LinearLayout.LayoutParams(-1, 0, 0.58f).apply {
            val m = dp(8f).toInt(); setMargins(m, 0, m, m)
        })

        top.addView(leftCol, LinearLayout.LayoutParams(0, -1, 0.25f))
        top.addView(road, LinearLayout.LayoutParams(0, -1, 0.45f))
        top.addView(rightCol, LinearLayout.LayoutParams(0, -1, 0.30f))

        // Abajo: accesos directos
        bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        buildShortcuts()

        column.addView(top, LinearLayout.LayoutParams(-1, 0, 1f))
        column.addView(bar, LinearLayout.LayoutParams(-1, dp(84f).toInt()))
        root.addView(column, FrameLayout.LayoutParams(-1, -1))

        fullMap = MiniMapView(this, radiusM = 600.0).apply {
            visibility = View.GONE
            setOnClickListener { visibility = View.GONE }
        }
        root.addView(fullMap, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        showSong("", "")
    }

    private data class Shortcut(val label: String, val intent: Intent, val icon: android.graphics.drawable.Drawable?)

    private fun buildShortcuts() {
        val wanted = listOf("youtube", "radio", "screen mirroring", "maps", "bluetooth", "música")
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = try { packageManager.queryIntentActivities(launcher, 0) } catch (_: Exception) { emptyList() }
        val found = ArrayList<Shortcut>()
        for (w in wanted) {
            val ri = apps.firstOrNull { it.loadLabel(packageManager).toString().lowercase() == w && it.activityInfo.packageName != packageName }
                ?: apps.firstOrNull { it.loadLabel(packageManager).toString().lowercase().startsWith(w) && it.activityInfo.packageName != packageName }
                ?: continue
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(ri.activityInfo.packageName, ri.activityInfo.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            found.add(Shortcut(ri.loadLabel(packageManager).toString(), intent, ri.loadIcon(packageManager)))
        }
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        found.add(Shortcut("Inicio", home, null))
        for (s in found) {
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                isClickable = true
                setOnClickListener { try { startActivity(s.intent) } catch (_: Exception) {} }
            }
            if (s.icon != null) item.addView(ImageView(this).apply { setImageDrawable(s.icon) }, LinearLayout.LayoutParams(dp(40f).toInt(), dp(40f).toInt()))
            val t = TextView(this).apply {
                text = s.label; setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f); setPadding(dp(8f).toInt(), 0, 0, 0)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            }
            barLabels.add(t)
            item.addView(t)
            bar.addView(item, LinearLayout.LayoutParams(0, -1, 1f))
        }
    }

    private fun applyPalette(p: Palette) {
        palette = p
        root.setBackgroundColor(p.bg)
        leftCol.setBackgroundColor(p.panel)
        rightCol.setBackgroundColor(p.panel)
        bar.setBackgroundColor(p.panel)
        road.palette = p; speedView.palette = p; miniMap.palette = p; fullMap.palette = p
        iconButtons.forEach { it.palette = p }
        musicLabel.setTextColor(p.dim); titleText.setTextColor(p.text); artistText.setTextColor(p.dim)
        barLabels.forEach { it.setTextColor(p.text) }
        permButton.setTextColor(Color.WHITE)
        permButton.background = GradientDrawable().apply { setColor(p.accent); cornerRadius = dp(10f) }
    }

    private fun showSong(title: String, artist: String) {
        titleText.text = title.ifEmpty { "Bluetooth" }
        artistText.text = artist
        permButton.visibility = if (media.hasPermission()) View.GONE else View.VISIBLE
    }

    // ---------- Ciclo de vida ----------

    override fun onResume() {
        super.onResume()
        media.stop(); media.start()
        startGps()
        main.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        main.removeCallbacks(ticker)
        try { (getSystemService(Context.LOCATION_SERVICE) as LocationManager).removeUpdates(this) } catch (_: Exception) {}
    }

    override fun onDestroy() {
        media.stop()
        worker.shutdownNow()
        roads?.close()
        super.onDestroy()
    }

    override fun onBackPressed() {
        if (fullMap.visibility == View.VISIBLE) fullMap.visibility = View.GONE else super.onBackPressed()
    }

    /** Cada 2 s: estado de la descarga del mapa, modo noche y pérdida de GPS. */
    private val ticker = object : Runnable {
        override fun run() {
            if (roads == null) checkData()
            val isNight = SunCalc.isNight(lastLat, lastLon, System.currentTimeMillis())
            if (isNight != night) { night = isNight; applyPalette(if (isNight) Palette.NIGHT else Palette.DAY) }
            if (lastFixMs != 0L && System.currentTimeMillis() - lastFixMs > 5000) {
                speedView.set(speedFilter.update(null), 0)
                road.setState(TurnLanes.parse("", 0), 0)
            }
            main.postDelayed(this, 2000)
        }
    }

    private fun checkData() {
        val msg = try {
            when (val s = downloader.poll()) {
                is DataDownloader.State.Ready -> {
                    val f = downloader.file
                    worker.execute {
                        try { roads = RoadFile(f) } catch (e: Exception) {
                            f.delete(); main.post { setMapMessage("Mapa dañado, descargando de nuevo…") }
                        }
                    }
                    null
                }
                is DataDownloader.State.Downloading -> "Descargando mapa de Chile… ${s.percent}%"
                is DataDownloader.State.Failed -> { downloader.retry(); "Sin internet: el mapa se descargará al conectar" }
            }
        } catch (e: Exception) { "No se pudo descargar el mapa" }
        setMapMessage(msg)
    }

    private fun setMapMessage(m: String?) { miniMap.message = m; fullMap.message = m }

    // ---------- GPS ----------

    private fun startGps() {
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 1)
            return
        }
        try {
            val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this)
            lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let { lastLat = it.latitude; lastLon = it.longitude }
        } catch (e: Exception) {
            setMapMessage("GPS no disponible")
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startGps()
        else setMapMessage("Permite la ubicación para ver tu posición")
    }

    override fun onLocationChanged(loc: Location) {
        lastFixMs = System.currentTimeMillis()
        lastLat = loc.latitude; lastLon = loc.longitude
        val kmh = speedFilter.update(if (loc.hasSpeed()) loc.speed else null)
        if (loc.hasBearing() && (kmh ?: 0) >= 5) lastBearing = loc.bearing
        val bearing = lastBearing
        val moving = (kmh ?: 0) >= 5
        val lat = loc.latitude; val lon = loc.longitude
        worker.execute {
            val rf = roads
            val ways: List<Way> = try { rf?.waysNear((lat * 1e6).toInt(), (lon * 1e6).toInt()) ?: emptyList() } catch (_: Exception) { emptyList() }
            val match = RoadMatcher.match(ways, lat, lon, if (moving) bearing else null)
            val w = match?.way
            val lanes: List<Set<Arrow>> = if (w != null) TurnLanes.parse(w.turnLanes, w.lanes) else TurnLanes.parse("", 0)
            main.post {
                speedView.set(kmh, w?.maxspeed ?: 0)
                road.setState(lanes, kmh ?: 0)
                miniMap.setData(ways, lat, lon, bearing, w?.name.orEmpty())
                fullMap.setData(ways, lat, lon, bearing, w?.name.orEmpty())
            }
        }
    }

    @Deprecated("Requerido en API < 29")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) { setMapMessage("Activa el GPS") }
}
