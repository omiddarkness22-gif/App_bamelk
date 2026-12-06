package com.example.ui.components

import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.drawable.GradientDrawable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.Property
import com.example.data.PropertyLocation
import com.example.data.PropertyType
import com.example.data.TransactionType
import com.example.util.PersianFormatters
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.io.File

private const val DEZFUL_LAT = 32.3811
private const val DEZFUL_LNG = 48.4058

private fun ensureOsmConfigured(context: Context) {
    val config = Configuration.getInstance()
    config.userAgentValue = context.packageName
    config.osmdroidBasePath = File(context.cacheDir, "osmdroid")
    config.osmdroidTileCache = File(context.cacheDir, "osmdroid/tiles")
    config.load(context, context.getSharedPreferences("osmdroid_prefs", Context.MODE_PRIVATE))
}

private fun createPinDrawable(context: Context, colorHex: Int): GradientDrawable {
    val density = context.resources.displayMetrics.density
    val sizePx = (24 * density).toInt()
    return GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setSize(sizePx, sizePx)
        setColor(colorHex)
        setStroke((3 * density).toInt(), AndroidColor.WHITE)
    }
}

@Composable
fun OsmMapPickerView(
    location: PropertyLocation?,
    onLocationChange: ((PropertyLocation?) -> Unit)? = null,
    readOnly: Boolean = false,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(220.dp)
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val mapView = remember {
        ensureOsmConfigured(context)
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(14.5)
            val center = location?.let { GeoPoint(it.lat, it.lng) } ?: GeoPoint(DEZFUL_LAT, DEZFUL_LNG)
            controller.setCenter(center)
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .testTag("osm_map_picker")
    ) {
        AndroidView(
            factory = { mapView },
            update = { view ->
                view.overlays.clear()
                if (!readOnly && onLocationChange != null) {
                    view.overlays.add(
                        MapEventsOverlay(object : MapEventsReceiver {
                            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                                if (p != null) {
                                    onLocationChange(PropertyLocation(p.latitude, p.longitude))
                                }
                                return true
                            }

                            override fun longPressHelper(p: GeoPoint?): Boolean = false
                        })
                    )
                }
                location?.let { loc ->
                    val point = GeoPoint(loc.lat, loc.lng)
                    val marker = Marker(view).apply {
                        position = point
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        icon = createPinDrawable(context, 0xFF4F46E5.toInt())
                        title = "موقعیت ملک"
                    }
                    view.overlays.add(marker)
                    view.controller.animateTo(point)
                }
                view.invalidate()
            },
            modifier = Modifier.fillMaxSize()
        )

        if (!readOnly && onLocationChange != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (location == null) "برای ثبت موقعیت روی نقشه بزنید" else "موقعیت ثبت شد",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                if (location != null) {
                    FilledTonalButton(
                        onClick = { onLocationChange(null) },
                        modifier = Modifier.testTag("clear_map_location_button")
                    ) {
                        Icon(Icons.Default.LocationOff, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("پاک کردن")
                    }
                }
            }
        }
    }
}

@Composable
fun OsmMultiPropertyMapView(
    properties: List<Property>,
    onPropertyClick: (Property) -> Unit,
    modifier: Modifier = Modifier.fillMaxSize()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val mapView = remember {
        ensureOsmConfigured(context)
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(13.5)
            controller.setCenter(GeoPoint(DEZFUL_LAT, DEZFUL_LNG))
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    AndroidView(
        factory = { mapView },
        update = { view ->
            view.overlays.clear()
            properties.forEach { prop ->
                val loc = prop.location ?: return@forEach
                val colorHex = when (prop.type) {
                    PropertyType.VILLA -> 0xFF10B981.toInt()
                    PropertyType.APARTMENT -> 0xFF3B82F6.toInt()
                    PropertyType.LAND -> 0xFFF59E0B.toInt()
                    PropertyType.SHOP -> 0xFF8B5CF6.toInt()
                }
                val marker = Marker(view).apply {
                    position = GeoPoint(loc.lat, loc.lng)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = createPinDrawable(context, colorHex)
                    title = prop.title
                    snippet = if (prop.transactionType == TransactionType.SALE) {
                        PersianFormatters.formatShortCurrency(prop.price)
                    } else {
                        "رهن ${PersianFormatters.formatShortCurrency(prop.deposit)}"
                    }
                    setOnMarkerClickListener { _, _ ->
                        onPropertyClick(prop)
                        true
                    }
                }
                view.overlays.add(marker)
            }
            view.invalidate()
        },
        modifier = modifier.testTag("osm_multi_property_map")
    )
}
