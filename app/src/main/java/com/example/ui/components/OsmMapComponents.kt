package com.example.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.io.File

private const val DEZFUL_LAT = 32.3811
private const val DEZFUL_LNG = 48.4058

private fun ensureOsmConfigured(context: Context) {
    val config = Configuration.getInstance()
    config.load(context, context.getSharedPreferences("osmdroid_prefs", Context.MODE_PRIVATE))
    config.userAgentValue = "BamelkRealEstate/1.0 (${context.packageName})"
    val baseDir = File(context.cacheDir, "osmdroid").apply { mkdirs() }
    val tileDir = File(baseDir, "tiles").apply { mkdirs() }
    config.osmdroidBasePath = baseDir
    config.osmdroidTileCache = tileDir
}

private class InteractiveOsmMapView(context: Context) : MapView(context) {
    override fun dispatchDraw(canvas: Canvas) {
        val saveCount = canvas.save()
        canvas.clipRect(scrollX, scrollY, scrollX + width, scrollY + height)
        super.dispatchDraw(canvas)
        canvas.restoreToCount(saveCount)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN,
            MotionEvent.ACTION_POINTER_DOWN,
            MotionEvent.ACTION_MOVE -> parent?.requestDisallowInterceptTouchEvent(true)
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
        }
        return super.dispatchTouchEvent(ev)
    }
}

private fun createInteractiveMapView(context: Context, initialCenter: GeoPoint, initialZoom: Double): MapView {
    ensureOsmConfigured(context)
    return InteractiveOsmMapView(context).apply {
        setTileSource(TileSourceFactory.MAPNIK)
        setMultiTouchControls(true)
        isTilesScaledToDpi = true
        isClickable = true
        isFocusable = true
        isFocusableInTouchMode = true
        zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
        isHorizontalMapRepetitionEnabled = false
        isVerticalMapRepetitionEnabled = false
        minZoomLevel = 3.0
        maxZoomLevel = 20.0
        controller.setZoom(initialZoom)
        controller.setCenter(initialCenter)
    }
}

private fun wrapClippedMapContainer(context: Context, mapView: MapView): FrameLayout {
    (mapView.parent as? ViewGroup)?.removeView(mapView)
    return FrameLayout(context).apply {
        clipChildren = true
        clipToPadding = true
        outlineProvider = ViewOutlineProvider.BOUNDS
        clipToOutline = true
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        addView(
            mapView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
    }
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
private fun MapZoomControls(
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onRecenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val buttonColors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
        FilledTonalIconButton(
            onClick = onZoomIn,
            colors = buttonColors,
            modifier = Modifier
                .size(48.dp)
                .testTag("map_zoom_in_button")
        ) {
            Icon(Icons.Default.Add, contentDescription = "بزرگ‌نمایی نقشه")
        }
        FilledTonalIconButton(
            onClick = onZoomOut,
            colors = buttonColors,
            modifier = Modifier
                .size(48.dp)
                .testTag("map_zoom_out_button")
        ) {
            Icon(Icons.Default.Remove, contentDescription = "کوچک‌نمایی نقشه")
        }
        FilledTonalIconButton(
            onClick = onRecenter,
            colors = buttonColors,
            modifier = Modifier
                .size(48.dp)
                .testTag("map_recenter_button")
        ) {
            Icon(Icons.Default.MyLocation, contentDescription = "بازگشت به مرکز نقشه")
        }
    }
}

@Composable
fun OsmMapPickerView(
    location: PropertyLocation?,
    onLocationChange: ((PropertyLocation?) -> Unit)? = null,
    readOnly: Boolean = false,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(240.dp)
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnLocationChange by rememberUpdatedState(onLocationChange)
    var lastRenderedLocation by remember { mutableStateOf<PropertyLocation?>(null) }
    var hasRenderedOnce by remember { mutableStateOf(false) }

    val mapView = remember {
        val initialCenter = location?.let { GeoPoint(it.lat, it.lng) } ?: GeoPoint(DEZFUL_LAT, DEZFUL_LNG)
        createInteractiveMapView(context, initialCenter, 14.5)
    }

    DisposableEffect(lifecycleOwner, mapView) {
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            mapView.onResume()
        }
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
            .border(1.25.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .testTag("osm_map_picker")
    ) {
        AndroidView(
            factory = { ctx -> wrapClippedMapContainer(ctx, mapView) },
            update = {
                val view = mapView
                if (!hasRenderedOnce || lastRenderedLocation != location) {
                    hasRenderedOnce = true
                    lastRenderedLocation = location
                    view.overlays.clear()
                    if (!readOnly) {
                        view.overlays.add(
                            MapEventsOverlay(object : MapEventsReceiver {
                                override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                                    if (p != null) {
                                        latestOnLocationChange?.invoke(PropertyLocation(p.latitude, p.longitude))
                                    }
                                    return true
                                }

                                override fun longPressHelper(p: GeoPoint?): Boolean = false
                            })
                        )
                    }
                    location?.let { loc ->
                        val marker = Marker(view).apply {
                            position = GeoPoint(loc.lat, loc.lng)
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            icon = createPinDrawable(context, 0xFF818CF8.toInt())
                            title = "موقعیت ملک"
                        }
                        view.overlays.add(marker)
                    }
                    view.invalidate()
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
        )

        MapZoomControls(
            onZoomIn = { mapView.controller.zoomIn() },
            onZoomOut = { mapView.controller.zoomOut() },
            onRecenter = {
                val target = location?.let { GeoPoint(it.lat, it.lng) } ?: GeoPoint(DEZFUL_LAT, DEZFUL_LNG)
                mapView.controller.animateTo(target, 14.5, 400L)
            },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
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
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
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
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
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
    val latestOnPropertyClick by rememberUpdatedState(onPropertyClick)
    var lastRenderedIds by remember { mutableStateOf<List<String>?>(null) }

    val mapView = remember {
        createInteractiveMapView(context, GeoPoint(DEZFUL_LAT, DEZFUL_LNG), 13.5)
    }

    DisposableEffect(lifecycleOwner, mapView) {
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            mapView.onResume()
        }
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

    Box(modifier = modifier.clipToBounds()) {
        AndroidView(
            factory = { ctx -> wrapClippedMapContainer(ctx, mapView) },
            update = {
                val view = mapView
                val currentIds = properties.map { "${it.id}:${it.location?.lat}:${it.location?.lng}:${it.type.name}" }
                if (lastRenderedIds != currentIds) {
                    lastRenderedIds = currentIds
                    view.overlays.clear()
                    properties.forEach { prop ->
                        val loc = prop.location ?: return@forEach
                        val colorHex = when (prop.type) {
                            PropertyType.VILLA -> 0xFF34D399.toInt()
                            PropertyType.APARTMENT -> 0xFF60A5FA.toInt()
                            PropertyType.LAND -> 0xFFFBBF24.toInt()
                            PropertyType.SHOP -> 0xFFA78BFA.toInt()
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
                                latestOnPropertyClick(prop)
                                true
                            }
                        }
                        view.overlays.add(marker)
                    }
                    view.invalidate()
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .testTag("osm_multi_property_map")
        )

        MapZoomControls(
            onZoomIn = { mapView.controller.zoomIn() },
            onZoomOut = { mapView.controller.zoomOut() },
            onRecenter = {
                mapView.controller.animateTo(GeoPoint(DEZFUL_LAT, DEZFUL_LNG), 13.5, 400L)
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(14.dp)
        )
    }
}
