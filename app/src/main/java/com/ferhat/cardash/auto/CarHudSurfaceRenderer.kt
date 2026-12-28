package com.ferhat.cardash.auto

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.Surface
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.core.content.ContextCompat
import com.ferhat.cardash.R
import com.ferhat.cardash.model.LocationState
import com.ferhat.cardash.model.MediaState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Volkswagen Taigo ozel dijital gosterge paneli (cluster) Android Auto HUD cizicisi:
 *  - Sol ust: VW armasi + "Volkswagen Taigo • F.Çatalkaya"
 *  - Sag ust: Askot grisi VW Taigo gorseli
 *  - Sol kadran (Hiz): Sari dolgu, yalnizca sari skala icindeki rakam ve cizgiler LACIVERT
 *  - Sag kadran (Saat): Lacivert dolgu, yalnizca lacivert skala icindeki rakam ve cizgiler SARI
 *  - Orta: Kayan yatay pusula cetveli + Pusula derecesi + GPS Rakim (m) + alt medya/radyo cubugu
 */
class CarHudSurfaceRenderer(
    private val carContext: CarContext
) : SurfaceCallback {

    private val handler = Handler(Looper.getMainLooper())
    private var surface: Surface? = null
    private var surfaceWidth = 0
    private var surfaceHeight = 0
    private var visibleArea: Rect? = null
    private var displayedSpeed = 0f
    private var displayedBearing = 0f
    private var bgShaderWidth = 0
    private var bgShaderHeight = 0

    private val carBitmap: Bitmap? = runCatching {
        BitmapFactory.decodeResource(carContext.resources, R.drawable.vw_taigo_ascot_grey)
    }.getOrNull()

    private val vwLogoBitmap: Bitmap? = runCatching {
        val drawable = ContextCompat.getDrawable(carContext, R.drawable.ic_vw_logo)
        drawable?.let {
            val size = 128
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            it.setBounds(0, 0, size, size)
            it.draw(c)
            bmp
        }
    }.getOrNull()

    @Volatile
    private var locationState = LocationState()

    @Volatile
    private var mediaState = MediaState()

    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val dateFmt = SimpleDateFormat("d MMM EEE", Locale.forLanguageTag("tr-TR"))

    // Renk sabitleri (onaylanan onizlemeye uygun)
    private val colorYellow = Color.parseColor("#FFD000")
    private val colorNavy = Color.parseColor("#0B2265")
    private val colorNavyText = Color.parseColor("#0A1E5A")
    private val colorWhite = Color.parseColor("#F1F5F9")
    private val colorTickLight = Color.parseColor("#DDE8EE")
    private val colorTickDim = Color.parseColor("#8FA3AC")

    // Boyalar
    private val bgPaint = Paint()
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val headerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F8FAFC")
        textAlign = Paint.Align.LEFT
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    }
    private val dialFacePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#14191C")
    }
    private val dialEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2A3B42")
        style = Paint.Style.STROKE
        strokeWidth = 2.2f
    }
    private val innerDiscPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4A6068")
    }
    private val innerDiscEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#243238")
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }
    private val yellowWedgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorYellow
        style = Paint.Style.FILL
    }
    private val navyWedgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorNavy
        style = Paint.Style.FILL
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
    }
    private val scaleNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    }
    private val bigValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    }
    private val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#C4D4DA")
        textAlign = Paint.Align.CENTER
    }
    private val smallValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorWhite
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val labelMutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#9EB0B8")
        textAlign = Paint.Align.CENTER
    }
    private val accentOrangePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E84D2B")
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val markerStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E84D2B")
        style = Paint.Style.STROKE
        strokeWidth = 4.5f
        strokeJoin = Paint.Join.ROUND
    }
    private val markerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#33E84D2B")
        style = Paint.Style.FILL
    }
    private val bottomBarTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2A353A")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val bottomBarFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CBE7F6")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val mediaPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#770E1619")
    }
    private val mediaTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }

    private val markerPath = Path()

    private val drawRunnable = object : Runnable {
        override fun run() {
            drawFrame()
            if (surface != null) {
                handler.postDelayed(this, FRAME_DELAY_MS)
            }
        }
    }

    fun register() {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(this)
    }

    fun unregister() {
        handler.removeCallbacks(drawRunnable)
        surface = null
    }

    fun updateLocation(state: LocationState) {
        locationState = state
    }

    fun updateMedia(state: MediaState) {
        mediaState = state
    }

    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        surface = surfaceContainer.surface
        surfaceWidth = surfaceContainer.width
        surfaceHeight = surfaceContainer.height
        handler.removeCallbacks(drawRunnable)
        handler.post(drawRunnable)
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        this.visibleArea = visibleArea
    }

    override fun onStableAreaChanged(stableArea: Rect) = Unit

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        handler.removeCallbacks(drawRunnable)
        surface = null
    }

    private fun drawFrame() {
        val currentSurface = surface ?: return
        if (!currentSurface.isValid || surfaceWidth <= 0 || surfaceHeight <= 0) return

        val targetSpeed = locationState.speedKmh.coerceIn(0f, MAX_SPEED)
        displayedSpeed += (targetSpeed - displayedSpeed) * 0.25f

        val targetBearing = normalizeAngle(locationState.bearing)
        var delta = targetBearing - displayedBearing
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        displayedBearing = normalizeAngle(displayedBearing + delta * 0.2f)

        val canvas = try {
            currentSurface.lockHardwareCanvas()
        } catch (_: Throwable) {
            try {
                currentSurface.lockCanvas(null)
            } catch (_: Throwable) {
                return
            }
        }

        try {
            renderCluster(canvas)
        } finally {
            runCatching { currentSurface.unlockCanvasAndPost(canvas) }
        }
    }

    private fun ensureBackgroundShader() {
        if (bgShaderWidth == surfaceWidth && bgShaderHeight == surfaceHeight) return
        bgShaderWidth = surfaceWidth
        bgShaderHeight = surfaceHeight
        val cx = surfaceWidth / 2f
        val cy = surfaceHeight * 0.54f
        val radius = (surfaceWidth * 0.62f).coerceAtLeast(surfaceHeight * 0.72f)
        bgPaint.shader = RadialGradient(
            cx,
            cy,
            radius,
            intArrayOf(
                Color.parseColor("#314A53"),
                Color.parseColor("#1A2A30"),
                Color.parseColor("#0B1114"),
                Color.parseColor("#030506")
            ),
            floatArrayOf(0f, 0.45f, 0.80f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    private fun renderCluster(canvas: Canvas) {
        ensureBackgroundShader()
        canvas.drawRect(0f, 0f, surfaceWidth.toFloat(), surfaceHeight.toFloat(), bgPaint)

        val safeLeft = (visibleArea?.left ?: 0).toFloat() + 20f
        val safeTop = (visibleArea?.top ?: 0).toFloat() + 10f
        val safeRight = (visibleArea?.right ?: surfaceWidth).toFloat() - 20f
        val safeBottom = (visibleArea?.bottom ?: surfaceHeight).toFloat() - 12f

        val availW = (safeRight - safeLeft).coerceAtLeast(320f)
        val availH = (safeBottom - safeTop).coerceAtLeast(200f)

        // Ust Baslik Seridi: Sol ust VW + yazi, sag ust Askot grisi VW Taigo
        val headerH = (availH * 0.22f).coerceIn(58f, 118f)
        drawTopHeader(canvas, safeLeft, safeTop, safeRight, headerH)

        // Kadranlar header altindaki ana alana ortalanir
        val bodyTop = safeTop + headerH * 0.84f
        val bodyH = (safeBottom - bodyTop).coerceAtLeast(150f)
        val centerY = bodyTop + bodyH * 0.49f

        val dialR = min(bodyH * 0.45f, availW * 0.19f).coerceAtLeast(62f)
        val leftCx = safeLeft + dialR + availW * 0.025f
        val rightCx = safeRight - dialR - availW * 0.025f

        val now = Date()
        drawSpeedDial(canvas, leftCx, centerY, dialR)
        drawClockDial(canvas, rightCx, centerY, dialR, now)

        val centerLeft = leftCx + dialR + 16f
        val centerRight = rightCx - dialR - 16f
        if (centerRight - centerLeft > 120f) {
            drawCompassCenter(canvas, centerLeft, centerRight, centerY, dialR)
            drawMediaPill(
                canvas,
                cx = (centerLeft + centerRight) / 2f,
                bottomY = safeBottom - 4f,
                maxWidth = (centerRight - centerLeft).coerceAtLeast(160f)
            )
        }
    }

    private fun drawTopHeader(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        headerH: Float
    ) {
        // Sol ust: VW armasi + "Volkswagen Taigo • F.Çatalkaya"
        val logoSize = (headerH * 0.56f).coerceIn(34f, 62f)
        val headerCenterY = top + headerH * 0.44f
        val logoLeft = left + 8f
        vwLogoBitmap?.let { bmp ->
            val dst = RectF(
                logoLeft,
                headerCenterY - logoSize / 2f,
                logoLeft + logoSize,
                headerCenterY + logoSize / 2f
            )
            canvas.drawBitmap(bmp, null, dst, bitmapPaint)
        }

        headerTitlePaint.textSize = (headerH * 0.28f).coerceIn(17f, 34f)
        val titleX = logoLeft + logoSize + 14f
        val titleY = headerCenterY + headerTitlePaint.textSize * 0.34f
        canvas.drawText("Volkswagen Taigo  •  F.Çatalkaya", titleX, titleY, headerTitlePaint)

        // Sag ust: Askot grisi VW Taigo gorseli
        carBitmap?.let { bmp ->
            val maxCarH = (headerH * 1.12f).coerceIn(66f, 140f)
            val aspect = bmp.width.toFloat() / bmp.height.toFloat()
            val carW = (maxCarH * aspect).coerceAtMost((right - left) * 0.32f)
            val carH = carW / aspect
            val carRight = right - 4f
            val carTop = top + 2f
            val dst = RectF(carRight - carW, carTop, carRight, carTop + carH)
            canvas.drawBitmap(bmp, null, dst, bitmapPaint)
        }
    }

    private fun drawSpeedDial(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        canvas.drawCircle(cx, cy, r, dialFacePaint)
        canvas.drawCircle(cx, cy, r, dialEdgePaint)

        val innerR = r * 0.56f
        val wedgeOuterR = r * 0.90f
        val sweepMax = 270f
        val startAngle = 135f
        val fraction = (displayedSpeed / MAX_SPEED).coerceIn(0f, 1f)
        val sweepAngle = fraction * sweepMax

        // Sari dolgu (hiz yukseldikce artar)
        if (sweepAngle > 0.5f) {
            val wedgeRect = RectF(cx - wedgeOuterR, cy - wedgeOuterR, cx + wedgeOuterR, cy + wedgeOuterR)
            canvas.drawArc(wedgeRect, startAngle, sweepAngle, true, yellowWedgePaint)
        }

        // Radyal cizgiler ve sayilar: sadece sari skala icindekiler LACIVERT
        val tickCount = 100
        for (i in 0..tickCount) {
            val tickSpeed = i * 2f
            val insideYellow = tickSpeed <= displayedSpeed && displayedSpeed > 0.5f
            val angleDeg = startAngle + (i.toFloat() / tickCount) * sweepMax
            val rad = Math.toRadians(angleDeg.toDouble())
            val isMajor = (i % 10 == 0)
            val isMid = (i % 5 == 0)
            val outer = r * 0.96f
            val inner = when {
                isMajor -> r * 0.845f
                isMid -> r * 0.885f
                else -> r * 0.915f
            }
            val x1 = cx + (cos(rad) * inner).toFloat()
            val y1 = cy + (sin(rad) * inner).toFloat()
            val x2 = cx + (cos(rad) * outer).toFloat()
            val y2 = cy + (sin(rad) * outer).toFloat()

            tickPaint.color = when {
                insideYellow -> colorNavyText
                isMajor || isMid -> colorTickLight
                else -> colorTickDim
            }
            tickPaint.strokeWidth = if (isMajor) 2.8f else 1.5f
            canvas.drawLine(x1, y1, x2, y2, tickPaint)

            if (isMajor) {
                val labelVal = i * 2
                val labelR = r * 0.72f
                val lx = cx + (cos(rad) * labelR).toFloat()
                val ly = cy + (sin(rad) * labelR).toFloat() + (r * 0.045f)
                scaleNumPaint.textSize = (r * 0.118f).coerceIn(10f, 21f)
                val labelInYellow = labelVal <= displayedSpeed && displayedSpeed > 0.5f
                scaleNumPaint.color = if (labelInYellow) colorNavyText else colorWhite
                canvas.drawText(labelVal.toString(), lx, ly, scaleNumPaint)
            }
        }

        // Orta mat arduvaz-turkuaz disk
        canvas.drawCircle(cx, cy, innerR, innerDiscPaint)
        canvas.drawCircle(cx, cy, innerR, innerDiscEdgePaint)

        // Buyuk dijital hiz
        bigValuePaint.textSize = (innerR * 0.95f).coerceIn(28f, 88f)
        canvas.drawText(
            displayedSpeed.roundToInt().toString(),
            cx,
            cy + bigValuePaint.textSize * 0.24f,
            bigValuePaint
        )
        unitPaint.textSize = (innerR * 0.28f).coerceIn(12f, 24f)
        canvas.drawText("km/s", cx, cy + innerR * 0.62f, unitPaint)

        // Alt kisim: Maksimum hiz + kavisli GPS sinyal bari
        smallValuePaint.textSize = (r * 0.125f).coerceIn(11f, 20f)
        canvas.drawText(
            "MAKS ${locationState.maxSpeedKmh.roundToInt()} km/s",
            cx,
            cy + r * 0.79f,
            smallValuePaint
        )

        val barR = r * 1.07f
        val barRect = RectF(cx - barR, cy - barR, cx + barR, cy + barR)
        val barStroke = (r * 0.042f).coerceIn(4f, 8f)
        bottomBarTrackPaint.strokeWidth = barStroke
        bottomBarFillPaint.strokeWidth = barStroke
        canvas.drawArc(barRect, 118f, 36f, false, bottomBarTrackPaint)
        if (locationState.hasGpsFix) {
            val accFrac = (1f - (locationState.accuracyMeters / 50f)).coerceIn(0.25f, 1f)
            canvas.drawArc(barRect, 118f, 36f * accFrac, false, bottomBarFillPaint)
        }
    }

    private fun drawClockDial(canvas: Canvas, cx: Float, cy: Float, r: Float, now: Date) {
        canvas.drawCircle(cx, cy, r, dialFacePaint)
        canvas.drawCircle(cx, cy, r, dialEdgePaint)

        val innerR = r * 0.58f
        val wedgeOuterR = r * 0.90f
        val cal = Calendar.getInstance().apply { time = now }
        val seconds = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f
        val sweepMax = 270f
        val startAngle = 135f
        val sweepAngle = (seconds / 60f) * sweepMax

        // Lacivert dolgu (saniye ilerledikce artar)
        if (sweepAngle > 0.5f) {
            val wedgeRect = RectF(cx - wedgeOuterR, cy - wedgeOuterR, cx + wedgeOuterR, cy + wedgeOuterR)
            canvas.drawArc(wedgeRect, startAngle, sweepAngle, true, navyWedgePaint)
        }

        // Radyal cizgiler ve sayilar: sadece lacivert skala icindekiler SARI
        for (i in 0..60) {
            val insideNavy = i <= seconds && seconds > 0.2f
            val angleDeg = startAngle + (i / 60f) * sweepMax
            val rad = Math.toRadians(angleDeg.toDouble())
            val isMajor = (i % 10 == 0)
            val isMid = (i % 5 == 0)
            val outer = r * 0.96f
            val inner = when {
                isMajor -> r * 0.845f
                isMid -> r * 0.885f
                else -> r * 0.915f
            }
            val x1 = cx + (cos(rad) * inner).toFloat()
            val y1 = cy + (sin(rad) * inner).toFloat()
            val x2 = cx + (cos(rad) * outer).toFloat()
            val y2 = cy + (sin(rad) * outer).toFloat()

            tickPaint.color = when {
                insideNavy -> colorYellow
                isMajor || isMid -> colorTickLight
                else -> colorTickDim
            }
            tickPaint.strokeWidth = if (isMajor) 2.8f else 1.5f
            canvas.drawLine(x1, y1, x2, y2, tickPaint)

            if (isMajor) {
                val labelR = r * 0.725f
                val lx = cx + (cos(rad) * labelR).toFloat()
                val ly = cy + (sin(rad) * labelR).toFloat() + (r * 0.045f)
                scaleNumPaint.textSize = (r * 0.118f).coerceIn(10f, 20f)
                scaleNumPaint.color = if (insideNavy) colorYellow else colorWhite
                canvas.drawText(String.format(Locale.US, "%02d", i), lx, ly, scaleNumPaint)
            }
        }

        canvas.drawCircle(cx, cy, innerR, innerDiscPaint)
        canvas.drawCircle(cx, cy, innerR, innerDiscEdgePaint)

        // Dijital Saat + Tarih
        bigValuePaint.textSize = (innerR * 0.60f).coerceIn(22f, 58f)
        canvas.drawText(
            timeFmt.format(now),
            cx,
            cy + bigValuePaint.textSize * 0.18f,
            bigValuePaint
        )
        unitPaint.textSize = (innerR * 0.25f).coerceIn(11f, 21f)
        canvas.drawText(dateFmt.format(now), cx, cy + innerR * 0.56f, unitPaint)

        val tripKm = locationState.tripDistanceMeters / 1000f
        smallValuePaint.textSize = (r * 0.125f).coerceIn(11f, 20f)
        canvas.drawText(
            String.format(Locale.forLanguageTag("tr-TR"), "YOL %.1f km", tripKm),
            cx,
            cy + r * 0.79f,
            smallValuePaint
        )

        val barR = r * 1.07f
        val barRect = RectF(cx - barR, cy - barR, cx + barR, cy + barR)
        val barStroke = (r * 0.042f).coerceIn(4f, 8f)
        bottomBarTrackPaint.strokeWidth = barStroke
        bottomBarFillPaint.strokeWidth = barStroke
        canvas.drawArc(barRect, 26f, 36f, false, bottomBarTrackPaint)
        val dayFrac = (cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)) / 1440f
        canvas.drawArc(barRect, 26f, 36f * dayFrac.coerceIn(0.05f, 1f), false, bottomBarFillPaint)
    }

    private fun drawCompassCenter(
        canvas: Canvas,
        left: Float,
        right: Float,
        cy: Float,
        dialR: Float
    ) {
        val cx = (left + right) / 2f
        val tapeW = (right - left) * 0.92f
        val halfTape = tapeW / 2f
        val degreesShown = 100f
        val pxPerDeg = tapeW / degreesShown
        val tapeY = cy - dialR * 0.02f
        val tickHalfH = (dialR * 0.13f).coerceIn(12f, 24f)

        val startDeg = (displayedBearing - degreesShown / 2f).roundToInt() - 2
        val endDeg = (displayedBearing + degreesShown / 2f).roundToInt() + 2

        val rulerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeCap = Paint.Cap.ROUND
        }
        val rulerLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = (dialR * 0.11f).coerceIn(11f, 18f)
        }

        for (deg in startDeg..endDeg) {
            if (deg % 3 != 0) continue
            val diff = deg - displayedBearing
            val x = cx + diff * pxPerDeg
            if (x < cx - halfTape || x > cx + halfTape) continue

            val edgeDist = abs(x - cx) / halfTape
            val alpha = ((1f - edgeDist * edgeDist) * 255f).toInt().coerceIn(0, 255)
            val norm = ((deg % 360) + 360) % 360

            val isMajor = norm % 30 == 0
            val isMid = norm % 15 == 0
            val h = when {
                isMajor -> tickHalfH
                isMid -> tickHalfH * 0.7f
                else -> tickHalfH * 0.45f
            }
            rulerPaint.alpha = alpha
            rulerPaint.strokeWidth = if (isMajor) 3.2f else 1.9f
            canvas.drawLine(x, tapeY - h, x, tapeY + h, rulerPaint)

            if (isMajor) {
                rulerLabelPaint.alpha = (alpha * 0.88f).toInt()
                canvas.drawText(norm.toString(), x, tapeY - tickHalfH - 11f, rulerLabelPaint)
            }
            val cardinal = exactTurkishCardinal(norm)
            if (cardinal != null) {
                rulerLabelPaint.alpha = (alpha * 0.92f).toInt()
                canvas.drawText(cardinal, x, tapeY + tickHalfH + rulerLabelPaint.textSize + 6f, rulerLabelPaint)
            }
        }

        val mw = (dialR * 0.055f).coerceIn(6f, 12f)
        val mhTop = tickHalfH * 1.45f
        val mhBot = tickHalfH * 1.25f
        markerPath.reset()
        markerPath.moveTo(cx, tapeY - mhTop)
        markerPath.lineTo(cx + mw, tapeY - mhTop + mw * 1.1f)
        markerPath.lineTo(cx + mw, tapeY + mhBot)
        markerPath.lineTo(cx - mw, tapeY + mhBot)
        markerPath.lineTo(cx - mw, tapeY - mhTop + mw * 1.1f)
        markerPath.close()
        canvas.drawPath(markerPath, markerFillPaint)
        canvas.drawPath(markerPath, markerStrokePaint)

        val statsY = tapeY + dialR * 0.48f
        val colOffset = (right - left) * 0.22f
        val titleSize = (dialR * 0.105f).coerceIn(11f, 16f)
        val valueSize = (dialR * 0.145f).coerceIn(14f, 25f)

        labelMutedPaint.textSize = titleSize
        smallValuePaint.textSize = valueSize
        accentOrangePaint.textSize = valueSize

        val pCx = cx - colOffset
        canvas.drawText("Pusula", pCx, statsY, labelMutedPaint)
        val degStr = "${displayedBearing.roundToInt()}° "
        val dirStr = turkishDirection(displayedBearing)
        val combinedW = smallValuePaint.measureText(degStr) + accentOrangePaint.measureText(dirStr)
        smallValuePaint.textAlign = Paint.Align.LEFT
        accentOrangePaint.textAlign = Paint.Align.LEFT
        val pStartX = pCx - combinedW / 2f
        val valY = statsY + valueSize * 1.35f
        canvas.drawText(degStr, pStartX, valY, smallValuePaint)
        canvas.drawText(
            dirStr,
            pStartX + smallValuePaint.measureText(degStr),
            valY,
            accentOrangePaint
        )

        val aCx = cx + colOffset
        canvas.drawText("Rakım", aCx, statsY, labelMutedPaint)
        val altStr = if (locationState.hasGpsFix) "${locationState.altitudeMeters.roundToInt()} " else "— "
        val altUnit = "m"
        val altW = smallValuePaint.measureText(altStr) + accentOrangePaint.measureText(altUnit)
        val aStartX = aCx - altW / 2f
        canvas.drawText(altStr, aStartX, valY, smallValuePaint)
        canvas.drawText(
            altUnit,
            aStartX + smallValuePaint.measureText(altStr),
            valY,
            accentOrangePaint
        )

        smallValuePaint.textAlign = Paint.Align.CENTER
        accentOrangePaint.textAlign = Paint.Align.CENTER
    }

    private fun drawMediaPill(canvas: Canvas, cx: Float, bottomY: Float, maxWidth: Float) {
        val pillH = 38f
        val text = when {
            mediaState.title.isNotBlank() &&
                mediaState.title != "Çalan medya yok" &&
                mediaState.title != "CarDash • Hazır" -> {
                val icon = if (mediaState.isPlaying) "♪ " else "❚❚ "
                val app = if (mediaState.sourceApp.isNotBlank()) "  •  ${mediaState.sourceApp}" else ""
                truncate(icon + mediaState.title + app, 44)
            }
            else -> "CarDash • Hazır"
        }

        mediaTextPaint.color = if (mediaState.isPlaying) colorYellow else Color.parseColor("#9EB0B8")
        mediaTextPaint.textSize = 17f
        val desiredW = (mediaTextPaint.measureText(text) + 46f).coerceIn(180f, maxWidth)
        val rect = RectF(cx - desiredW / 2f, bottomY - pillH, cx + desiredW / 2f, bottomY)
        canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, mediaPillPaint)
        canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, dialEdgePaint)
        canvas.drawText(text, cx, rect.centerY() + 6f, mediaTextPaint)
    }

    private fun normalizeAngle(angle: Float): Float {
        var a = angle % 360f
        if (a < 0f) a += 360f
        return a
    }

    private fun exactTurkishCardinal(deg: Int): String? = when (deg) {
        0 -> "K"
        45 -> "KD"
        90 -> "D"
        135 -> "GD"
        180 -> "G"
        225 -> "GB"
        270 -> "B"
        315 -> "KB"
        else -> null
    }

    private fun turkishDirection(bearing: Float): String {
        val dirs = arrayOf("K", "KD", "D", "GD", "G", "GB", "B", "KB")
        val idx = (((bearing % 360f) + 360f) % 360f / 45f).roundToInt() % 8
        return dirs[idx]
    }

    private fun truncate(text: String, maxChars: Int): String =
        if (text.length <= maxChars) text else text.take(maxChars - 1) + "…"

    companion object {
        private const val MAX_SPEED = 200f
        private const val FRAME_DELAY_MS = 100L
    }
}
