package `in`.voxagent.mobile.map

import androidx.compose.ui.graphics.toArgb
import com.vox.theme.VoxColors as Dark
import com.vox.theme.VoxLightColors as Light
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.BackgroundLayer
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillExtrusionLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.Layer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.light.Position
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.VectorSource
import org.maplibre.geojson.FeatureCollection

internal fun applyMissionControlLook(style: Style, isDark: Boolean = true, home: Boolean = false) {
    try {
        style.light?.let { light ->
            light.color = "#eff2ee"
            light.intensity = if (isDark) 0.5f else 0.12f
            light.anchor = "viewport"
            light.position = Position.fromPosition(1.15f, 210f, 30f)
        }
    } catch (_: Exception) {}

    val bgColor = (if (isDark) Dark.Map else Light.Map).toArgb()
    val waterColor = (if (isDark) Dark.MapWater else Light.MapWater).toArgb()
    val landColor = (if (isDark) Dark.MapLand else Light.MapLand).toArgb()
    val roadColor = (if (isDark) Dark.MapRoad else Light.MapRoad).toArgb()

    for (layer: Layer in style.layers) {
        if (layer.id == BUILDINGS_LAYER) continue
        val id = layer.id.lowercase()
        when (layer) {
            is BackgroundLayer -> layer.setProperties(PropertyFactory.backgroundColor(bgColor))
            is FillLayer ->
                when {
                    "building" in id ->
                        layer.setProperties(PropertyFactory.visibility(Property.NONE))
                    "water" in id -> layer.setProperties(PropertyFactory.fillColor(waterColor))
                    "land" in id || "park" in id || "landcover" in id || "landuse" in id ->
                        layer.setProperties(PropertyFactory.fillColor(landColor))
                }
            is LineLayer ->
                when {
                    "building" in id ->
                        layer.setProperties(PropertyFactory.visibility(Property.NONE))
                    "road" in id ||
                        "highway" in id ||
                        "railway" in id ||
                        "street" in id ||
                        "path" in id ||
                        "bridge" in id ||
                        "tunnel" in id ->
                        layer.setProperties(
                            PropertyFactory.lineColor(roadColor),
                            PropertyFactory.lineOpacity(if (isDark) 0.85f else 0.42f),
                        )
                }
            is FillExtrusionLayer ->
                if ("building" in id) {
                    layer.setProperties(PropertyFactory.visibility(Property.NONE))
                }
            is SymbolLayer ->
                if (home) layer.setProperties(PropertyFactory.visibility(Property.NONE))
            else -> {}
        }
    }
}

internal fun findBuildingSource(style: Style): String? {
    val vectorSources = style.sources.filterIsInstance<VectorSource>()
    return vectorSources
        .firstOrNull { "openmaptiles" in it.id || "protomaps" in it.id || it.id == "composite" }
        ?.id ?: vectorSources.firstOrNull()?.id
}

internal fun extrusionBeforeId(style: Style): String? {
    val layers = style.layers
    val lastLine = layers.indexOfLast { it is LineLayer }
    return layers.drop(lastLine + 1).firstOrNull { it is SymbolLayer }?.id
}

internal fun heightExpression(): Expression =
    Expression.interpolate(
        Expression.linear(),
        Expression.zoom(),
        Expression.stop(14, Expression.literal(0)),
        Expression.stop(
            14.2,
            Expression.coalesce(
                Expression.get("render_height"),
                Expression.get("height"),
                Expression.literal(12),
            ),
        ),
    )

internal fun baseExpression(): Expression =
    Expression.coalesce(
        Expression.get("render_min_height"),
        Expression.get("min_height"),
        Expression.literal(0),
    )

internal fun addExtrusionLayer(
    style: Style,
    id: String,
    sourceId: String,
    sourceLayer: String?,
    color: Int,
    verticalGradient: Boolean = false,
) {
    if (style.getLayer(id) != null) return
    val layer = FillExtrusionLayer(id, sourceId)
    if (sourceLayer != null) layer.setSourceLayer(sourceLayer)
    layer.setMinZoom(14f)
    layer.setProperties(
        PropertyFactory.fillExtrusionColor(color),
        PropertyFactory.fillExtrusionHeight(heightExpression()),
        PropertyFactory.fillExtrusionBase(baseExpression()),
        PropertyFactory.fillExtrusionOpacity(1f),
        PropertyFactory.fillExtrusionVerticalGradient(verticalGradient),
    )
    val beforeId = extrusionBeforeId(style)
    if (beforeId != null) style.addLayerBelow(layer, beforeId) else style.addLayer(layer)
}

internal fun add3dBuildings(style: Style, isDark: Boolean = true) {
    if (style.getLayer(BUILDINGS_LAYER) != null) return
    val sourceId = findBuildingSource(style) ?: return
    val buildingColor = (if (isDark) Dark.MapBuilding else Light.MapBuilding).toArgb()
    addExtrusionLayer(
        style = style,
        id = BUILDINGS_LAYER,
        sourceId = sourceId,
        sourceLayer = "building",
        color = buildingColor,
        verticalGradient = true,
    )
}

internal fun updateMissionTheme(style: Style, isDark: Boolean, home: Boolean = false) {
    applyMissionControlLook(style, isDark, home)
    val buildingLayer = style.getLayer(BUILDINGS_LAYER) as? FillExtrusionLayer
    buildingLayer?.setProperties(
        PropertyFactory.fillExtrusionColor(
            (if (isDark) Dark.MapBuilding else Light.MapBuilding).toArgb()
        ),
        PropertyFactory.fillExtrusionVerticalGradient(true),
    )
}

internal fun addHighlightLayer(style: Style) {
    if (style.getSource(HIGHLIGHT_SOURCE) == null) {
        style.addSource(
            GeoJsonSource(HIGHLIGHT_SOURCE, FeatureCollection.fromFeatures(emptyList()))
        )
    }
    addExtrusionLayer(style, HIGHLIGHT_LAYER, HIGHLIGHT_SOURCE, null, Dark.Primary.toArgb())
}

internal fun addYouLayer(style: Style) {
    if (style.getSource(YOU_SOURCE) == null) {
        style.addSource(GeoJsonSource(YOU_SOURCE, FeatureCollection.fromFeatures(emptyList())))
    }
    if (style.getLayer(YOU_LAYER) != null) return
    val layer = CircleLayer(YOU_LAYER, YOU_SOURCE)
    layer.setProperties(
        PropertyFactory.circleRadius(7f),
        PropertyFactory.circleColor(Dark.Primary.toArgb()),
        PropertyFactory.circleStrokeWidth(2f),
        PropertyFactory.circleStrokeColor("#ffffff"),
        PropertyFactory.circlePitchAlignment(Property.CIRCLE_PITCH_ALIGNMENT_MAP),
    )
    style.addLayer(layer)
}
