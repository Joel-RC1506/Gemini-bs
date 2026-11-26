package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.GpsPoint
import com.example.data.model.MapBounds
import com.example.data.model.TransitRoute
import com.example.ui.theme.CapacityLow
import com.example.ui.theme.CardBorder
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MapBlockBg
import com.example.ui.theme.MapLandBg
import com.example.ui.theme.MapParkBg
import com.example.ui.theme.MapRoadWhite
import com.example.ui.theme.MapWaterBg
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.Terracotta
import com.example.ui.theme.UserLocationBlue
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.Dash
import com.google.android.gms.maps.model.Gap
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import kotlin.math.roundToInt

@Composable
fun TransitMapCanvas(
    routes: List<TransitRoute>,
    selectedRouteId: String,
    hasLocationPermission: Boolean,
    currentGpsLocation: GpsPoint?,
    onSelectRoute: (String) -> Unit,
    onRequestLocationOrRecenter: () -> Unit,
    onReportClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasMapsApiKey = remember {
        BuildConfig.MAPS_API_KEY.isNotBlank() && BuildConfig.MAPS_API_KEY != "MY_MAPS_API_KEY"
    }
    if (hasMapsApiKey) {
        GooglePlatformTransitMap(
            routes = routes,
            selectedRouteId = selectedRouteId,
            hasLocationPermission = hasLocationPermission,
            currentGpsLocation = currentGpsLocation,
            onSelectRoute = onSelectRoute,
            onRequestLocationOrRecenter = onRequestLocationOrRecenter,
            onReportClick = onReportClick,
            modifier = modifier,
        )
        return
    }

    var zoom by remember { mutableFloatStateOf(1.0f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val pulseTransition = rememberInfiniteTransition(label = "gps_pulse")
    val pulseRadius by pulseTransition.animateFloat(
        initialValue = 14f,
        targetValue = 26f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_radius",
    )

    val userAnchor = remember(currentGpsLocation) {
        if (currentGpsLocation != null && MapBounds.isWithinCdmxViewport(currentGpsLocation.lat, currentGpsLocation.lng)) {
            val pt = MapBounds.toNormalizedPoint(currentGpsLocation.lat, currentGpsLocation.lng)
            Offset(pt.x, pt.y)
        } else {
            Offset(0.54f, 0.50f)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(276.dp)
            .clipToBounds()
            .background(MapLandBg)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val maxPan = 140f * zoom
                    panOffset = Offset(
                        x = (panOffset.x + dragAmount.x).coerceIn(-maxPan, maxPan),
                        y = (panOffset.y + dragAmount.y).coerceIn(-maxPan, maxPan),
                    )
                }
            }
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        fun toScreen(nx: Float, ny: Float): Offset {
            val cx = widthPx / 2f
            val cy = heightPx / 2f
            val rawX = nx * widthPx
            val rawY = ny * heightPx
            return Offset(
                x = cx + (rawX - cx) * zoom + panOffset.x,
                y = cy + (rawY - cy) * zoom + panOffset.y,
            )
        }

        // Vector street grid, parks, and transit routes
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle city blocks
            val cols = 9
            val rows = 7
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val nx = (c + 0.12f) / cols
                    val ny = (r + 0.14f) / rows
                    val topLeft = toScreen(nx, ny)
                    val blockW = (widthPx / cols) * 0.72f * zoom
                    val blockH = (heightPx / rows) * 0.68f * zoom
                    drawRoundRect(
                        color = MapBlockBg,
                        topLeft = topLeft,
                        size = Size(blockW, blockH),
                        cornerRadius = CornerRadius(6f * zoom, 6f * zoom),
                    )
                }
            }

            // Bosque de Chapultepec green zone (bottom-left)
            val parkTopLeft = toScreen(-0.02f, 0.58f)
            drawRoundRect(
                color = MapParkBg,
                topLeft = parkTopLeft,
                size = Size(widthPx * 0.34f * zoom, heightPx * 0.45f * zoom),
                cornerRadius = CornerRadius(24f * zoom, 24f * zoom),
            )

            // Small river / canal accent on right
            val canalPath = Path().apply {
                val p1 = toScreen(0.84f, -0.05f)
                val p2 = toScreen(0.76f, 0.50f)
                val p3 = toScreen(0.80f, 1.05f)
                moveTo(p1.x, p1.y)
                lineTo(p2.x, p2.y)
                lineTo(p3.x, p3.y)
            }
            drawPath(
                path = canalPath,
                color = MapWaterBg,
                style = Stroke(width = 16f * zoom, cap = StrokeCap.Round),
            )

            // Major white avenues (Paseo de la Reforma & Insurgentes)
            val reformaStart = toScreen(0.0f, 0.72f)
            val reformaMid = toScreen(0.54f, 0.34f)
            val reformaEnd = toScreen(0.95f, 0.0f)
            drawLine(MapRoadWhite, reformaStart, reformaMid, strokeWidth = 14f * zoom, cap = StrokeCap.Round)
            drawLine(MapRoadWhite, reformaMid, reformaEnd, strokeWidth = 14f * zoom, cap = StrokeCap.Round)

            val insurgentesStart = toScreen(0.49f, 0.0f)
            val insurgentesEnd = toScreen(0.41f, 1.0f)
            drawLine(MapRoadWhite, insurgentesStart, insurgentesEnd, strokeWidth = 12f * zoom, cap = StrokeCap.Round)

            val chapultepecStart = toScreen(0.0f, 0.46f)
            val chapultepecEnd = toScreen(1.0f, 0.58f)
            drawLine(MapRoadWhite, chapultepecStart, chapultepecEnd, strokeWidth = 9f * zoom, cap = StrokeCap.Round)

            // Draw non-selected routes first, then selected route on top
            val orderedRoutes = routes.sortedBy { it.id == selectedRouteId }
            orderedRoutes.forEach { route ->
                if (route.pathPoints.size >= 2) {
                    val isSelected = route.id == selectedRouteId
                    val path = Path().apply {
                        val first = toScreen(route.pathPoints.first().x, route.pathPoints.first().y)
                        moveTo(first.x, first.y)
                        route.pathPoints.drop(1).forEach { pt ->
                            val screen = toScreen(pt.x, pt.y)
                            lineTo(screen.x, screen.y)
                        }
                    }
                    val routeColor = Color(route.badgeColorHex).copy(alpha = if (isSelected) 0.95f else 0.65f)
                    val strokeWidth = if (isSelected) 8.5f * zoom else 4.5f * zoom
                    val effect = if (route.isDashed) {
                        PathEffect.dashPathEffect(floatArrayOf(14f * zoom, 10f * zoom), 0f)
                    } else {
                        null
                    }
                    if (isSelected) {
                        drawPath(
                            path = path,
                            color = SurfaceWhite,
                            style = Stroke(
                                width = strokeWidth + 5f * zoom,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                                pathEffect = effect,
                            ),
                        )
                    }
                    drawPath(
                        path = path,
                        color = routeColor,
                        style = Stroke(
                            width = strokeWidth,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = effect,
                        ),
                    )
                }
            }

            // Draw stops for selected route
            val selectedRoute = routes.firstOrNull { it.id == selectedRouteId }
            selectedRoute?.stops?.forEach { stop ->
                val center = toScreen(stop.x, stop.y)
                drawCircle(
                    color = Color(selectedRoute.badgeColorHex),
                    radius = 7f * zoom,
                    center = center,
                )
                drawCircle(
                    color = SurfaceWhite,
                    radius = 4.2f * zoom,
                    center = center,
                )
            }

            // User blue location halo & dot
            val userPos = toScreen(userAnchor.x, userAnchor.y)
            drawCircle(
                color = UserLocationBlue.copy(alpha = 0.16f),
                radius = pulseRadius * zoom,
                center = userPos,
            )
            drawCircle(
                color = SurfaceWhite,
                radius = 9.5f * zoom,
                center = userPos,
            )
            drawCircle(
                color = UserLocationBlue,
                radius = 6f * zoom,
                center = userPos,
            )
        }

        // Map district & street labels
        MapAreaLabel("JUÁREZ", toScreen(0.62f, 0.08f))
        MapAreaLabel("Paseo de la Reforma", toScreen(0.58f, 0.28f))
        MapAreaLabel("ROMA NORTE", toScreen(0.62f, 0.90f))
        MapAreaLabel("BOSQUE DE CHAPULTEPEC", toScreen(0.06f, 0.87f))

        // Tappable route badges placed along their midpoints
        routes.take(4).forEach { route ->
            val anchor = route.stops.getOrNull(route.stops.size / 2)
                ?: route.pathPoints.getOrNull(route.pathPoints.size / 2)?.let {
                    com.example.data.model.TransitStop("", "", it.x, it.y, it.lat, it.lng)
                }
            if (anchor != null) {
                val pos = toScreen(anchor.x, anchor.y)
                val isSelected = route.id == selectedRouteId
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SurfaceWhite,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) Color(route.badgeColorHex) else CardBorder,
                    ),
                    shadowElevation = if (isSelected) 4.dp else 2.dp,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (pos.x - 36).roundToInt(),
                                y = (pos.y - 26).roundToInt(),
                            )
                        }
                        .clickable { onSelectRoute(route.id) }
                        .testTag("map_badge_${route.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(route.badgeColorHex)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DirectionsBus,
                                contentDescription = null,
                                tint = SurfaceWhite,
                                modifier = Modifier.size(10.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = route.code,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = InkPrimary,
                        )
                    }
                }
            }
        }

        // Destination check pin for selected route
        val selectedRoute = routes.firstOrNull { it.id == selectedRouteId }
        val destStop = selectedRoute?.stops?.lastOrNull()
        if (destStop != null) {
            val destPos = toScreen(destStop.x, destStop.y)
            Surface(
                shape = CircleShape,
                color = ForestGreen,
                shadowElevation = 3.dp,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (destPos.x - 18).roundToInt(),
                            y = (destPos.y - 44).roundToInt(),
                        )
                    }
                    .size(24.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = destStop.name,
                        tint = SurfaceWhite,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }

        // Top-left zone pill
        Surface(
            shape = RoundedCornerShape(50),
            color = SurfaceWhite.copy(alpha = 0.96f),
            shadowElevation = 3.dp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(CapacityLow)
                )
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = "Explorando Cuauhtémoc",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Top-right GPS status pill
        Surface(
            shape = RoundedCornerShape(50),
            color = SurfaceWhite.copy(alpha = 0.96f),
            shadowElevation = 3.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .clickable { onRequestLocationOrRecenter() }
                .testTag("map_gps_status_pill"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasLocationPermission) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(CapacityLow)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = if (hasLocationPermission) "GPS activo" else "Activar GPS",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hasLocationPermission) ForestGreen else InkPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Right-side Zoom controls
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = SurfaceWhite.copy(alpha = 0.97f),
            shadowElevation = 4.dp,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = { zoom = (zoom + 0.25f).coerceAtMost(2.0f) },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("map_zoom_in"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.cd_zoom_in),
                        tint = InkPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .width(28.dp)
                        .height(1.dp)
                        .background(CardBorder)
                )
                IconButton(
                    onClick = {
                        zoom = (zoom - 0.25f).coerceAtLeast(0.85f)
                        if (zoom <= 1.0f) panOffset = Offset.Zero
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("map_zoom_out"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Remove,
                        contentDescription = stringResource(R.string.cd_zoom_out),
                        tint = InkPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // Bottom-left Recenter button
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = SurfaceWhite.copy(alpha = 0.97f),
            shadowElevation = 4.dp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
                .size(48.dp)
                .testTag("map_recenter_button"),
            onClick = {
                zoom = 1.0f
                panOffset = Offset.Zero
                onRequestLocationOrRecenter()
            },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.NearMe,
                    contentDescription = stringResource(R.string.cd_recenter_map),
                    tint = InkPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Bottom-right Terracotta CTA pill
        Surface(
            shape = RoundedCornerShape(50),
            color = Terracotta,
            shadowElevation = 5.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
                .testTag("map_report_button"),
            onClick = onReportClick,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    tint = InkPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.report_route_cta),
                    style = MaterialTheme.typography.labelLarge,
                    color = InkPrimary,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun MapAreaLabel(text: String, offset: Offset) {
    Text(
        text = text,
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        color = InkSecondary.copy(alpha = 0.78f),
        modifier = Modifier.offset {
            IntOffset(offset.x.roundToInt(), offset.y.roundToInt())
        },
    )
}

@Composable
private fun GooglePlatformTransitMap(
    routes: List<TransitRoute>,
    selectedRouteId: String,
    hasLocationPermission: Boolean,
    currentGpsLocation: GpsPoint?,
    onSelectRoute: (String) -> Unit,
    onRequestLocationOrRecenter: () -> Unit,
    onReportClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val defaultCdmx = remember { LatLng(19.4285, -99.1615) }
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(defaultCdmx, 13.5f)
    }
    val selectedRoute = routes.firstOrNull { it.id == selectedRouteId }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(276.dp)
            .clipToBounds()
    ) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = MapProperties(isMyLocationEnabled = hasLocationPermission),
            uiSettings = MapUiSettings(
                zoomControlsEnabled = false,
                myLocationButtonEnabled = false,
                mapToolbarEnabled = false,
            ),
        ) {
            routes.forEach { route ->
                val isSelected = route.id == selectedRouteId
                val points = route.pathPoints.map { LatLng(it.lat, it.lng) }
                if (points.size >= 2) {
                    Polyline(
                        points = points,
                        color = Color(route.badgeColorHex).copy(alpha = if (isSelected) 1f else 0.55f),
                        width = if (isSelected) 12f else 6f,
                        pattern = if (route.isDashed) listOf(Dash(20f), Gap(12f)) else null,
                        clickable = true,
                        onClick = { onSelectRoute(route.id) },
                    )
                }
            }

            selectedRoute?.stops?.forEach { stop ->
                Marker(
                    state = MarkerState(position = LatLng(stop.lat, stop.lng)),
                    title = stop.name,
                    snippet = "Ruta ${selectedRoute.code} · ${selectedRoute.formattedPrice}",
                )
            }
        }

        // Top-left zone pill
        Surface(
            shape = RoundedCornerShape(50),
            color = SurfaceWhite.copy(alpha = 0.96f),
            shadowElevation = 3.dp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(CapacityLow)
                )
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = "Google Maps · Cuauhtémoc",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Top-right GPS status pill
        Surface(
            shape = RoundedCornerShape(50),
            color = SurfaceWhite.copy(alpha = 0.96f),
            shadowElevation = 3.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .clickable { onRequestLocationOrRecenter() }
                .testTag("map_gps_status_pill"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasLocationPermission) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(CapacityLow)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = if (hasLocationPermission) "GPS activo" else "Activar GPS",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hasLocationPermission) ForestGreen else InkPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Right-side Zoom controls
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = SurfaceWhite.copy(alpha = 0.97f),
            shadowElevation = 4.dp,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = { scope.launch { cameraPositionState.animate(CameraUpdateFactory.zoomIn()) } },
                    modifier = Modifier.size(44.dp).testTag("map_zoom_in"),
                ) {
                    Icon(Icons.Filled.Add, stringResource(R.string.cd_zoom_in), tint = InkPrimary, modifier = Modifier.size(20.dp))
                }
                Box(modifier = Modifier.width(28.dp).height(1.dp).background(CardBorder))
                IconButton(
                    onClick = { scope.launch { cameraPositionState.animate(CameraUpdateFactory.zoomOut()) } },
                    modifier = Modifier.size(44.dp).testTag("map_zoom_out"),
                ) {
                    Icon(Icons.Filled.Remove, stringResource(R.string.cd_zoom_out), tint = InkPrimary, modifier = Modifier.size(20.dp))
                }
            }
        }

        // Bottom-left Recenter button
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = SurfaceWhite.copy(alpha = 0.97f),
            shadowElevation = 4.dp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
                .size(48.dp)
                .testTag("map_recenter_button"),
            onClick = {
                onRequestLocationOrRecenter()
                val target = currentGpsLocation?.let { LatLng(it.lat, it.lng) } ?: defaultCdmx
                scope.launch {
                    cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(target, 14f))
                }
            },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.NearMe, stringResource(R.string.cd_recenter_map), tint = InkPrimary, modifier = Modifier.size(20.dp))
            }
        }

        // Bottom-right Terracotta CTA pill
        Surface(
            shape = RoundedCornerShape(50),
            color = Terracotta,
            shadowElevation = 5.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
                .testTag("map_report_button"),
            onClick = onReportClick,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.report_route_cta),
                    style = MaterialTheme.typography.labelLarge,
                    color = InkPrimary,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
