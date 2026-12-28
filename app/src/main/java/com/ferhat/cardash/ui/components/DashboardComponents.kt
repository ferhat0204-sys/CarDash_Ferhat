package com.ferhat.cardash.ui.components

import android.net.Uri
import android.view.ViewGroup
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.ferhat.cardash.R
import com.ferhat.cardash.model.ActivePanel
import com.ferhat.cardash.model.DrivingSafety
import com.ferhat.cardash.model.LocationState
import com.ferhat.cardash.model.MediaState
import com.ferhat.cardash.model.RadioState
import com.ferhat.cardash.model.RadioStation
import com.ferhat.cardash.ui.theme.DashColors
import kotlinx.coroutines.delay
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun TopStatusBar(
    activePanel: ActivePanel,
    onSelectPanel: (ActivePanel) -> Unit,
    hasGpsFix: Boolean,
    isDrivingLocked: Boolean
) {
    var timeText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dateFmt = SimpleDateFormat("d MMM EEE", Locale.forLanguageTag("tr-TR"))
        while (true) {
            val now = Date()
            timeText = timeFmt.format(now)
            dateText = dateFmt.format(now)
            delay(1000L)
        }
    }

    Surface(
        color = DashColors.Surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, DashColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // VW armasi + baslik + saat
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.ic_vw_logo),
                    contentDescription = "VW",
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Volkswagen Taigo • F.Çatalkaya",
                        color = DashColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$timeText  •  $dateText",
                        color = DashColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            // Panel Secici Sekmeler
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PanelChip("Harita", Icons.Default.Map, activePanel == ActivePanel.MAP) {
                    onSelectPanel(ActivePanel.MAP)
                }
                PanelChip("Radyo", Icons.Default.Radio, activePanel == ActivePanel.RADIO) {
                    onSelectPanel(ActivePanel.RADIO)
                }
                PanelChip(
                    label = if (isDrivingLocked) "Video (Kilitli)" else "Video",
                    icon = if (isDrivingLocked) Icons.Default.Lock else Icons.Default.VideoLibrary,
                    selected = activePanel == ActivePanel.VIDEO
                ) {
                    onSelectPanel(ActivePanel.VIDEO)
                }
            }

            // Sag ust: Askot Grisi VW Taigo + GPS Durumu
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.vw_taigo_ascot_grey),
                    contentDescription = "VW Taigo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .height(38.dp)
                        .padding(end = 10.dp)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(
                            color = if (hasGpsFix) DashColors.Success.copy(alpha = 0.16f)
                            else DashColors.Warning.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50)
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.GpsFixed,
                        contentDescription = null,
                        tint = if (hasGpsFix) DashColors.Success else DashColors.Warning,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (hasGpsFix) "GPS Aktif" else "GPS Bekleniyor",
                        color = if (hasGpsFix) DashColors.Success else DashColors.Warning,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun PanelChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) DashColors.Primary else DashColors.SurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color(0xFF04131D) else DashColors.TextPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = if (selected) Color(0xFF04131D) else DashColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun SpeedometerCard(
    speedKmh: Float,
    maxSpeedKmh: Float = 0f,
    bearing: Float = 0f,
    altitudeMeters: Double = 0.0,
    hasGpsFix: Boolean = false,
    modifier: Modifier = Modifier
) {
    val maxSpeed = 200f
    val clamped = speedKmh.coerceIn(0f, maxSpeed)
    val animatedSpeed by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 320),
        label = "speed"
    )
    val wedgeColor = DashColors.Primary

    val dirLabel = remember(bearing) {
        val dirs = arrayOf("K", "KD", "D", "GD", "G", "GB", "B", "KB")
        val idx = (((bearing % 360f) + 360f) % 360f / 45f).roundToInt() % 8
        dirs[idx]
    }

    Surface(
        color = DashColors.Surface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, DashColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(DashColors.BackgroundCenter, DashColors.Surface, Color(0xFF060A0C))
                    )
                )
                .padding(10.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = minOf(size.width, size.height) * 0.45f
                val cx = size.width / 2f
                val cy = size.height / 2f
                val innerR = r * 0.56f
                val wedgeR = r * 0.88f

                // Dis koyu kadran dairesi
                drawCircle(color = Color(0xFF14191C), radius = r, center = Offset(cx, cy))
                drawCircle(
                    color = DashColors.Border,
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.5.dp.toPx())
                )

                // Buz mavisi dolgulu hiz dilimi
                val sweep = (animatedSpeed / maxSpeed) * 270f
                if (sweep > 0.5f) {
                    drawArc(
                        color = wedgeColor,
                        startAngle = 135f,
                        sweepAngle = sweep,
                        useCenter = true,
                        topLeft = Offset(cx - wedgeR, cy - wedgeR),
                        size = Size(wedgeR * 2f, wedgeR * 2f)
                    )
                }

                // Radyal ince/kalin cizgi skalasi (sari bolge ici LACIVERT)
                val labelPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    textAlign = android.graphics.Paint.Align.CENTER
                    typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD)
                    textSize = (r * 0.125f).coerceIn(18f, 30f)
                }
                for (i in 0..100) {
                    val tickSpeed = i * 2f
                    val insideYellow = tickSpeed <= animatedSpeed && animatedSpeed > 0.5f
                    val deg = 135f + (i / 100f) * 270f
                    val rad = Math.toRadians(deg.toDouble())
                    val isMajor = i % 10 == 0
                    val isMid = i % 5 == 0
                    val outer = r * 0.96f
                    val inner = when {
                        isMajor -> r * 0.84f
                        isMid -> r * 0.885f
                        else -> r * 0.915f
                    }
                    drawLine(
                        color = when {
                            insideYellow -> DashColors.NavyText
                            isMajor || isMid -> Color(0xFFDDE8EE)
                            else -> Color(0xFF8FA3AC)
                        },
                        start = Offset(
                            cx + (kotlin.math.cos(rad) * inner).toFloat(),
                            cy + (kotlin.math.sin(rad) * inner).toFloat()
                        ),
                        end = Offset(
                            cx + (kotlin.math.cos(rad) * outer).toFloat(),
                            cy + (kotlin.math.sin(rad) * outer).toFloat()
                        ),
                        strokeWidth = if (isMajor) 2.2.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    if (isMajor) {
                        val valKmh = i * 2
                        val lr = r * 0.72f
                        labelPaint.color = if (valKmh <= animatedSpeed && animatedSpeed > 0.5f) {
                            android.graphics.Color.parseColor("#0A1E5A")
                        } else {
                            android.graphics.Color.parseColor("#E6EFF3")
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            valKmh.toString(),
                            cx + (kotlin.math.cos(rad) * lr).toFloat(),
                            cy + (kotlin.math.sin(rad) * lr).toFloat() + labelPaint.textSize * 0.35f,
                            labelPaint
                        )
                    }
                }

                // Mat arduvaz-turkuaz orta disk
                drawCircle(color = DashColors.InnerDisc, radius = innerR, center = Offset(cx, cy))
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = animatedSpeed.roundToInt().toString(),
                    color = Color.White,
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "km/s",
                    color = Color(0xFFC4D4DA),
                    fontSize = 14.sp
                )
            }

            // Alt bilgi satiri: Yon + Rakim + Maks
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${bearing.roundToInt()}° $dirLabel",
                    color = DashColors.AccentOrange,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (hasGpsFix) "${altitudeMeters.roundToInt()} m" else "— m",
                    color = DashColors.TextSecondary,
                    fontSize = 11.sp
                )
                Text(
                    text = "MAX ${maxSpeedKmh.roundToInt()}",
                    color = DashColors.Primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun MediaControlCard(
    mediaState: MediaState,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onOpenPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = DashColors.Surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, DashColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(DashColors.SurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    if (mediaState.artwork != null) {
                        Image(
                            bitmap = mediaState.artwork.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = DashColors.Primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = mediaState.title,
                        color = DashColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = mediaState.artist,
                        color = DashColors.TextSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (mediaState.sourceApp.isNotBlank()) {
                        Text(
                            text = mediaState.sourceApp,
                            color = DashColors.Primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            if (!mediaState.hasPermission) {
                Button(
                    onClick = onOpenPermission,
                    colors = ButtonDefaults.buttonColors(containerColor = DashColors.SurfaceElevated),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Spotify/Müzik kontrolü için bildirim erişimi ver",
                        color = DashColors.Primary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPrev, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Default.SkipPrevious,
                            contentDescription = "Önceki",
                            tint = DashColors.TextPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Surface(
                        color = DashColors.Primary,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onPlayPause)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (mediaState.isPlaying) Icons.Default.Pause
                                else Icons.Default.PlayArrow,
                                contentDescription = "Oynat/Duraklat",
                                tint = Color(0xFF04131D),
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Default.SkipNext,
                            contentDescription = "Sonraki",
                            tint = DashColors.TextPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun QuickAppsRow(
    onOpenSpotify: () -> Unit,
    onOpenYouTubeMusic: () -> Unit,
    onOpenYouTube: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        QuickAppButton(
            label = "Spotify",
            color = DashColors.SpotifyGreen,
            onClick = onOpenSpotify,
            modifier = Modifier.weight(1f)
        )
        QuickAppButton(
            label = "YT Music",
            color = DashColors.YouTubeRed,
            onClick = onOpenYouTubeMusic,
            modifier = Modifier.weight(1f)
        )
        QuickAppButton(
            label = "YouTube",
            color = Color(0xFFEF4444),
            onClick = onOpenYouTube,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun QuickAppButton(
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = color.copy(alpha = 0.18f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = DashColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun OsmMapPanel(
    locationState: LocationState,
    modifier: Modifier = Modifier
) {
    var followGps by remember { mutableStateOf(true) }
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var markerRef by remember { mutableStateOf<Marker?>(null) }

    Surface(
        color = DashColors.Surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, DashColors.Border),
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(20.dp))
        ) {
            AndroidView(
                factory = { ctx ->
                    MapView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setTileSource(TileSourceFactory.MAPNIK)
                        setMultiTouchControls(true)
                        controller.setZoom(15.5)
                        controller.setCenter(
                            GeoPoint(locationState.latitude, locationState.longitude)
                        )
                        val marker = Marker(this).apply {
                            position = GeoPoint(locationState.latitude, locationState.longitude)
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            title = "Konum"
                        }
                        overlays.add(marker)
                        markerRef = marker
                        mapViewRef = this
                    }
                },
                update = { mapView ->
                    val point = GeoPoint(locationState.latitude, locationState.longitude)
                    markerRef?.position = point
                    if (followGps) {
                        mapView.controller.animateTo(point)
                    }
                    mapView.invalidate()
                },
                modifier = Modifier.fillMaxSize()
            )

            // Yeniden ortala butonu
            Surface(
                color = DashColors.Surface.copy(alpha = 0.92f),
                shape = CircleShape,
                border = BorderStroke(1.dp, DashColors.Border),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(14.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable {
                        followGps = true
                        mapViewRef?.controller?.animateTo(
                            GeoPoint(locationState.latitude, locationState.longitude)
                        )
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = "Konuma odaklan",
                        tint = if (followGps) DashColors.Primary else DashColors.TextPrimary
                    )
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            mapViewRef?.onDetach()
        }
    }
}

@Composable
fun RadioPanel(
    radioState: RadioState,
    onPlayStation: (RadioStation) -> Unit,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    val filteredStations = remember(radioState.stations, query) {
        if (query.isBlank()) radioState.stations
        else radioState.stations.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.tags.contains(query, ignoreCase = true)
        }
    }

    Surface(
        color = DashColors.Surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, DashColors.Border),
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = radioState.currentStation?.name ?: "Canlı Radyo",
                        color = DashColors.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            radioState.error != null -> radioState.error
                            radioState.isBuffering -> "Bağlanıyor..."
                            radioState.isPlaying -> "Çalıyor (radio-browser.info)"
                            else -> "Bir istasyon seçin"
                        },
                        color = if (radioState.error != null) DashColors.Danger
                        else DashColors.TextSecondary,
                        fontSize = 13.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (radioState.isBuffering) {
                        CircularProgressIndicator(
                            color = DashColors.Primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    IconButton(onClick = onTogglePlayPause) {
                        Icon(
                            imageVector = if (radioState.isPlaying) Icons.Default.Pause
                            else Icons.Default.PlayArrow,
                            contentDescription = "Oynat/Duraklat",
                            tint = DashColors.Primary
                        )
                    }
                    IconButton(onClick = onStop) {
                        Icon(
                            Icons.Default.Stop,
                            contentDescription = "Durdur",
                            tint = DashColors.TextSecondary
                        )
                    }
                    IconButton(onClick = onRefresh) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Listeyi yenile",
                            tint = DashColors.TextPrimary
                        )
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("İstasyon ara (ör. Radyo 7, Kral, TRT)", fontSize = 13.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredStations) { station ->
                    val isSelected = station.url == radioState.currentStation?.url
                    Surface(
                        color = if (isSelected) DashColors.Primary.copy(alpha = 0.16f)
                        else DashColors.SurfaceElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = if (isSelected) BorderStroke(1.dp, DashColors.Primary) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPlayStation(station) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isSelected && radioState.isPlaying)
                                    Icons.Default.PlayCircle else Icons.Default.Radio,
                                contentDescription = null,
                                tint = if (isSelected) DashColors.Primary else DashColors.TextSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = station.name,
                                    color = DashColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (station.tags.isNotBlank()) {
                                    Text(
                                        text = station.tags,
                                        color = DashColors.TextSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VideoPanel(
    speedKmh: Float,
    selectedVideoUri: Uri?,
    onPickLocalVideo: () -> Unit,
    onOpenYouTube: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isLocked = speedKmh >= DrivingSafety.VIDEO_LOCK_SPEED_KMH
    var streamUrl by remember { mutableStateOf("") }
    var activeUri by remember { mutableStateOf<Uri?>(selectedVideoUri) }

    LaunchedEffect(selectedVideoUri) {
        if (selectedVideoUri != null) activeUri = selectedVideoUri
    }

    val exoPlayer = remember {
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        ExoPlayer.Builder(context)
            .setAudioAttributes(attrs, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    LaunchedEffect(activeUri, isLocked) {
        if (isLocked) {
            exoPlayer.pause()
        } else if (activeUri != null) {
            exoPlayer.setMediaItem(MediaItem.fromUri(activeUri!!))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }
    }

    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    Surface(
        color = DashColors.Surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, DashColors.Border),
        modifier = modifier.fillMaxSize()
    ) {
        if (isLocked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = DashColors.Warning,
                        modifier = Modifier.size(56.dp)
                    )
                    Text(
                        text = "Sürüş Güvenliği Kilidi Aktif",
                        color = DashColors.TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Araç hareket halindeyken (${speedKmh.roundToInt()} km/s) video oynatma duraklatılır. Güvenli sürüş için araç durduğunda devam edebilirsiniz.",
                        color = DashColors.TextSecondary,
                        fontSize = 14.sp
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onPickLocalVideo,
                        colors = ButtonDefaults.buttonColors(containerColor = DashColors.Primary)
                    ) {
                        Icon(
                            Icons.Default.VideoFile,
                            contentDescription = null,
                            tint = Color(0xFF04131D),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Video Seç", color = Color(0xFF04131D), fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = onOpenYouTube,
                        colors = ButtonDefaults.buttonColors(containerColor = DashColors.YouTubeRed)
                    ) {
                        Text("YouTube Aç", color = Color.White, fontWeight = FontWeight.Bold)
                    }

                    OutlinedTextField(
                        value = streamUrl,
                        onValueChange = { streamUrl = it },
                        placeholder = { Text("MP4 / HLS (.m3u8) URL", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )

                    Button(
                        onClick = {
                            if (streamUrl.isNotBlank()) {
                                activeUri = Uri.parse(streamUrl.trim())
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DashColors.SurfaceElevated)
                    ) {
                        Text("Oynat", color = DashColors.TextPrimary)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    if (activeUri == null) {
                        Text(
                            text = "Cihazdan video seçin, HLS/MP4 bağlantısı girin veya YouTube'u açın.",
                            color = DashColors.TextSecondary,
                            fontSize = 14.sp
                        )
                    } else {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = exoPlayer
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}
