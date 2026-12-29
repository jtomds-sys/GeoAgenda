package com.geoagenda.app.ui.main

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon

@SuppressLint("ClickableViewAccessibility")
@Composable
fun OsmMapPicker(
    latitude: Double,
    longitude: Double,
    radiusMeters: Float,
    cameraMoveToken: Int = 0,
    modifier: Modifier = Modifier,
    onLocationSelected: (Double, Double) -> Unit
) {
    var lastAppliedToken by remember { mutableIntStateOf(-1) }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                isHorizontalMapRepetitionEnabled = false
                isVerticalMapRepetitionEnabled = false
                controller.setZoom(16.0)
                controller.setCenter(GeoPoint(latitude, longitude))

                // Impede que ScrollView/Dialog pais roubem o gesto de arrastar ou zoom com 2 dedos
                setOnTouchListener { v, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN,
                        MotionEvent.ACTION_POINTER_DOWN,
                        MotionEvent.ACTION_MOVE -> {
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                        }
                        MotionEvent.ACTION_UP,
                        MotionEvent.ACTION_CANCEL -> {
                            v.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                    }
                    false
                }
            }
        },
        update = { mapView ->
            val point = GeoPoint(latitude, longitude)

            // Só move a câmera quando há uma ação explícita (busca ou GPS atual),
            // evitando brigar com o usuário enquanto ele arrasta o mapa manualmente.
            if (lastAppliedToken != cameraMoveToken) {
                lastAppliedToken = cameraMoveToken
                mapView.controller.animateTo(point)
            }

            mapView.overlays.clear()

            val tapReceiver = object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                    if (p != null) {
                        onLocationSelected(p.latitude, p.longitude)
                    }
                    return true
                }

                override fun longPressHelper(p: GeoPoint?): Boolean = false
            }
            mapView.overlays.add(MapEventsOverlay(tapReceiver))

            val circle = Polygon(mapView).apply {
                points = Polygon.pointsAsCircle(point, radiusMeters.toDouble())
                fillPaint.color = Color.argb(45, 25, 118, 210)
                outlinePaint.color = Color.rgb(25, 118, 210)
                outlinePaint.strokeWidth = 3f
                outlinePaint.style = Paint.Style.STROKE
            }
            mapView.overlays.add(circle)

            val marker = Marker(mapView).apply {
                position = point
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = "Loja selecionada"
            }
            mapView.overlays.add(marker)

            mapView.invalidate()
        }
    )
}
