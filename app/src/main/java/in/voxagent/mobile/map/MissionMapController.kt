package `in`.voxagent.mobile.map

import android.content.Context
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.Lifecycle
import com.vox.theme.VoxColors
import com.vox.theme.VoxLightColors
import `in`.voxagent.mobile.map.scene.SceneRenderer
import `in`.voxagent.mobile.map.scene.SceneSource
import `in`.voxagent.mobile.net.LiveHub
import `in`.voxagent.mobile.usesCore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillExtrusionLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.Point

internal class MissionMapController(
    private val context: Context,
    private val token: () -> String?,
    private var isDark: Boolean = true,
    private val home: Boolean = false,
) {

    init {
        MapLibre.getInstance(context)
    }

    val mapView =
        MapView(
                context,
                org.maplibre.android.maps.MapLibreMapOptions.createFromAttributes(context)
                    .textureMode(true),
            )
            .apply {
                setBackgroundColor((if (isDark) VoxColors.Map else VoxLightColors.Map).toArgb())

                onCreate(null)
            }

    private val mapDeferred = CompletableDeferred<MapLibreMap>()

    private var resumed = false
    private var rotating = false
    private var destroyed = false
    private var located = false
    private var homeCenter: LatLng = DEFAULT_LOCATION
    private var orbit: OrbitController? = null
    private var sceneRenderer: SceneRenderer? = null
    private var sceneActive = false
    private val sceneSource = if (home || usesCore) null else SceneSource(token, LiveHub.get(token))
    private var sceneJob: Job? = null
    @Volatile private var callActive = false
    @Volatile private var voxSpeaking = false
    private var mapRef: MapLibreMap? = null

    fun start() {
        mapView.getMapAsync { map ->
            if (destroyed) return@getMapAsync
            mapRef = map

            map.uiSettings.isCompassEnabled = false
            map.uiSettings.isLogoEnabled = false
            map.uiSettings.isAttributionEnabled = !home

            map.moveCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(homeCenter)
                        .zoom(MAP_ZOOM)
                        .tilt(MAP_PITCH)
                        .bearing(MAP_BEARING)
                        .build()
                )
            )

            map.setStyle(Style.Builder().fromUri(STYLE_URL)) { style ->
                if (destroyed) return@setStyle
                applyMissionControlLook(style, isDark, home)
                add3dBuildings(style, isDark)
                addHighlightLayer(style)
                addYouLayer(style)

                if (located) updateMarker(map, homeCenter)
                if (sceneSource == null) return@setStyle
                val renderer =
                    SceneRenderer(
                        map,
                        mapView,
                        onActiveChange = { active ->
                            sceneActive = active
                            if (active) {
                                map.setLatLngBoundsForCameraTarget(null)
                                map.setMinZoomPreference(10.0)
                                map.setMaxZoomPreference(19.0)
                            } else {
                                applyHome(map, homeCenter)
                            }
                        },
                        onCamera = { orbit?.pause(3_600_000) },
                    )
                renderer.ensure(style)
                sceneRenderer = renderer
                renderer.setHome(homeCenter)
                sceneJob =
                    CoroutineScope(Dispatchers.Main).launch {
                        sceneSource.scenes.collect { renderer.apply(it) }
                    }
                sceneSource.start()
            }

            val o =
                OrbitController(
                    map,
                    { if (sceneActive) null else homeCenter },
                    { now -> paintReaction(now) },
                    { if (callActive) 0.35 else 1.0 },
                )
            orbit = o
            updateRotation()
            map.addOnCameraMoveStartedListener { reason ->
                if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                    rotating = false
                    o.stop()
                    onGesture?.invoke()
                }
            }
            mapDeferred.complete(map)
        }
    }

    var onGesture: (() -> Unit)? = null

    fun setRotation(enabled: Boolean) {
        rotating = enabled && android.animation.ValueAnimator.areAnimatorsEnabled()
        if (rotating) mapRef?.let { applyHome(it, homeCenter) }
        updateRotation()
    }

    private fun updateRotation() {
        if (rotating && resumed) orbit?.start() else orbit?.stop()
    }

    suspend fun applyLocation(granted: Boolean) {
        val map = mapDeferred.await()
        val loc =
            try {
                resolveLocation(context, granted)
            } catch (_: SecurityException) {
                null
            }
        if (destroyed) return
        located = loc != null
        homeCenter = loc ?: DEFAULT_LOCATION
        if (sceneActive) return
        applyHome(map, homeCenter)
    }

    fun setReaction(callActive: Boolean, voxSpeaking: Boolean) {
        this.callActive = callActive
        this.voxSpeaking = voxSpeaking
    }

    fun setTheme(isDark: Boolean) {
        if (this.isDark == isDark) return
        this.isDark = isDark
        mapView.setBackgroundColor((if (isDark) VoxColors.Map else VoxLightColors.Map).toArgb())
        mapRef?.style?.let { style -> updateMissionTheme(style, isDark, home) }
    }

    private fun paintReaction(nowMs: Long) {
        if (home) return
        val style = mapRef?.style ?: return
        val you = style.getLayer(YOU_LAYER) as? CircleLayer
        val pulse = if (voxSpeaking) ((nowMs % 900L) / 900f) else 0f
        you?.setProperties(
            PropertyFactory.circleRadius(if (callActive) 7f + 3f else 7f),
            PropertyFactory.circleStrokeWidth(2f + pulse * 10f),
            PropertyFactory.circleStrokeOpacity(1f - pulse),
        )
        (style.getLayer(HIGHLIGHT_LAYER) as? FillExtrusionLayer)?.setProperties(
            PropertyFactory.fillExtrusionOpacity(
                if (voxSpeaking) (0.85f + 0.15f * kotlin.math.sin(nowMs / 220f)) else 1f
            )
        )
    }

    private fun updateMarker(map: MapLibreMap, loc: LatLng) {
        val source = map.style?.getSource(YOU_SOURCE) as? GeoJsonSource ?: return
        if (located)
            source.setGeoJson(Feature.fromGeometry(Point.fromLngLat(loc.longitude, loc.latitude)))
        else source.setGeoJson(org.maplibre.geojson.FeatureCollection.fromFeatures(emptyList()))
    }

    private fun applyHome(map: MapLibreMap, loc: LatLng) {
        updateMarker(map, loc)
        orbit?.pause(1900)
        map.easeCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder()
                    .target(loc)
                    .zoom(MAP_ZOOM)
                    .tilt(MAP_PITCH)
                    .bearing(map.cameraPosition.bearing)
                    .build()
            ),
            1800,
        )

        sceneRenderer?.setHome(loc)
    }

    fun onLifecycle(event: Lifecycle.Event) {
        when (event) {
            Lifecycle.Event.ON_START -> mapView.onStart()
            Lifecycle.Event.ON_RESUME -> {
                mapView.onResume()
                resumed = true
                updateRotation()
            }
            Lifecycle.Event.ON_PAUSE -> {
                resumed = false
                updateRotation()
                mapView.onPause()
            }
            Lifecycle.Event.ON_STOP -> mapView.onStop()
            else -> {}
        }
    }

    fun destroy() {
        destroyed = true
        sceneJob?.cancel()
        sceneSource?.stop()
        sceneRenderer?.destroy()
        orbit?.stop()
        mapView.onDestroy()
    }
}
