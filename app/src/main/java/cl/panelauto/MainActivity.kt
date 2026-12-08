package cl.panelauto

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import cl.panelauto.core.Arrow
import cl.panelauto.core.RoadFile
import cl.panelauto.core.RoadMatcher
import cl.panelauto.core.SpeedFilter
import cl.panelauto.core.SunCalc
import cl.panelauto.core.TurnLanes
import cl.panelauto.core.Way
import cl.panelauto.data.DataDownloader
import cl.panelauto.media.MediaControl
import cl.panelauto.media.NowPlaying
import cl.panelauto.ui.DockView
import cl.panelauto.ui.GaugeView
import cl.panelauto.ui.MiniMapView
import cl.panelauto.ui.MusicView
import cl.panelauto.ui.Palette
import cl.panelauto.ui.RoadView
import java.util.concurrent.Executors

class MainActivity : Activity(), LocationListener {
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()

    private lateinit var road: RoadView
    private lateinit var speedView: GaugeView
    private lateinit var miniMap: MiniMapView
    private lateinit var fullMap: MiniMapView
    private lateinit var musicView: MusicView
    private lateinit var dock: DockView
    private lateinit var root: FrameLayout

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
        media = MediaControl(this) { np -> main.post { musicView.setNowPlaying(np) } }
        downloader = DataDownloader(this)
        buildUi()
        applyPalette(Palette.NIGHT)
    }

    // ---------- Interfaz ----------

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)

    private fun buildUi() {
        root = FrameLayout(this)
        val gap = dp(12f).toInt()
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(gap, gap, gap, gap) }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        musicView = MusicView(this).apply {
            onPrev = { media.previous() }; onPlayPause = { media.playPause() }; onNext = { media.next() }
            onAskPermission = { try { startActivity(media.permissionIntent()) } catch (_: Exception) {} }
        }
        road = RoadView(this)
        val rightCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        speedView = GaugeView(this)
        miniMap = MiniMapView(this, radiusM = 180.0, big = false).apply { setOnClickListener { fullMap.visibility = View.VISIBLE } }
        rightCol.addView(speedView, LinearLayout.LayoutParams(-1, 0, 0.46f))
        rightCol.addView(miniMap, LinearLayout.LayoutParams(-1, 0, 0.54f).apply { topMargin = gap })

        top.addView(musicView, LinearLayout.LayoutParams(0, -1, 300f))
        top.addView(road, LinearLayout.LayoutParams(0, -1, 560f).apply { leftMargin = gap; rightMargin = gap })
        top.addView(rightCol, LinearLayout.LayoutParams(0, -1, 356f))

        dock = DockView(this)
        dock.items = buildShortcuts()

        column.addView(top, LinearLayout.LayoutParams(-1, 0, 1f))
        column.addView(dock, LinearLayout.LayoutParams(-1, dp(74f).toInt()).apply { topMargin = gap })
        root.addView(column, FrameLayout.LayoutParams(-1, -1))

        fullMap = MiniMapView(this, radiusM = 600.0, big = true).apply {
            visibility = View.GONE
            setOnClickListener { visibility = View.GONE }
        }
        root.addView(fullMap, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
    }

    private fun buildShortcuts(): List<DockView.Item> {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = try { packageManager.queryIntentActivities(launcher, 0) } catch (_: Exception) { emptyList() }
        fun find(names: List<String>) = names.firstNotNullOfOrNull { n ->
            apps.firstOrNull { it.activityInfo.packageName != packageName && it.loadLabel(packageManager).toString().lowercase() == n }
                ?: apps.firstOrNull { it.activityInfo.packageName != packageName && it.loadLabel(packageManager).toString().lowercase().startsWith(n) }
        }
        data class Spec(val label: String, val names: List<String>, val glyph: DockView.Glyph, val c1: Int, val c2: Int)
        val specs = listOf(
            Spec("YouTube", listOf("youtube"), DockView.Glyph.VIDEO, Color.rgb(255, 90, 95), Color.rgb(179, 18, 58)),
            Spec("Radio", listOf("radio", "airadio", "fm"), DockView.Glyph.RADIO, Color.rgb(255, 184, 77), Color.rgb(224, 102, 26)),
            Spec("Maps", listOf("maps", "mapas"), DockView.Glyph.MAP, Color.rgb(76, 208, 138), Color.rgb(20, 135, 90)),
            Spec("Teléfono", listOf("bluetooth", "teléfono", "telefono", "phone"), DockView.Glyph.PHONE, Color.rgb(90, 169, 255), Color.rgb(35, 80, 216)),
            Spec("Música", listOf("música", "musica", "music"), DockView.Glyph.MUSIC, Color.rgb(255, 111, 165), Color.rgb(161, 42, 140)),
        )
        val items = ArrayList<DockView.Item>()
        for (sp in specs) {
            val ri = find(sp.names) ?: continue
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(ri.activityInfo.packageName, ri.activityInfo.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            items.add(DockView.Item(sp.label, "Abrir", ri.loadIcon(packageManager), sp.glyph, sp.c1, sp.c2) {
                try { startActivity(intent) } catch (_: Exception) {}
            })
        }
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        items.add(DockView.Item("Inicio", "Pantalla radio", null, DockView.Glyph.HOME, Color.rgb(139, 151, 173), Color.rgb(62, 71, 89)) {
            try { startActivity(home) } catch (_: Exception) {}
        })
        return items
    }

    private fun applyPalette(p: Palette) {
        root.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(p.bgTop, p.bgBottom))
        road.palette = p; speedView.palette = p; miniMap.palette = p; fullMap.palette = p
        musicView.palette = p; dock.palette = p
    }

    // ---------- Ciclo de vida ----------

    override fun onResume() {
        super.onResume()
        media.stop(); media.start()
        musicView.hasPermission = media.hasPermission()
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
                is DataDownloader.State.Failed -> "Sin internet: reintentando la descarga del mapa cada minuto"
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
