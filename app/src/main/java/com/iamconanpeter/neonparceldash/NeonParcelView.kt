package com.iamconanpeter.neonparceldash

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View

class NeonParcelView(context: Context) : View(context) {
    private val engine = NeonParcelEngine()
    private val progress = NeonParcelProgressManager(
        context.getSharedPreferences("neon_parcel_progress", Context.MODE_PRIVATE)
    )

    private val density = resources.displayMetrics.density

    private fun dp(value: Float): Float = value * density

    private val backgroundPaint = Paint()
    private val roadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#111A2B")
    }
    private val lanePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2C3A58")
        strokeWidth = dp(2f)
    }
    private val laneDashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3D4D73")
        strokeWidth = dp(4f)
    }
    private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#121F35")
    }
    private val cardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.5f)
        color = Color.parseColor("#2D4067")
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EAF1FF")
        textSize = dp(22f)
    }
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#C4D1EC")
        textSize = dp(13f)
    }
    private val buttonTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E9F0FF")
        textSize = dp(13f)
        textAlign = Paint.Align.CENTER
    }
    private val riderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#78E6FF")
    }
    private val riderGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(4f)
        color = Color.parseColor("#64C1FF")
    }
    private val obstaclePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF5569")
    }
    private val parcelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFD860")
    }

    private val roadRect = RectF()
    private val retryRect = RectF()
    private val nextRect = RectF()

    private var feedbackText = "Tap left/right side of road to switch lanes."
    private var feedbackColor = Color.parseColor("#9FC6FF")

    private var tickerRunning = false
    private val tickRunnable = object : Runnable {
        override fun run() {
            onTick()
            postDelayed(this, TICK_MS)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!tickerRunning) {
            tickerRunning = true
            post(tickRunnable)
        }
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tickRunnable)
        tickerRunning = false
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        backgroundPaint.shader = LinearGradient(
            0f,
            0f,
            0f,
            h.toFloat(),
            Color.parseColor("#060B13"),
            Color.parseColor("#111B2C"),
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), backgroundPaint)

        val snapshot = engine.snapshot()
        drawHud(canvas, snapshot)
        drawRoad(canvas, snapshot)
        drawControls(canvas, snapshot)
        drawFeedback(canvas, snapshot)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_DOWN) return super.onTouchEvent(event)

        val x = event.x
        val y = event.y

        if (retryRect.contains(x, y)) {
            handleRetryTap()
            return true
        }

        if (nextRect.contains(x, y)) {
            handleNextTap()
            return true
        }

        if (roadRect.contains(x, y)) {
            if (x < roadRect.centerX()) {
                val result = engine.moveLeft()
                when (result) {
                    NeonParcelEngine.LaneChangeResult.MOVED_LEFT -> {
                        feedbackText = "Lane left."
                        feedbackColor = Color.parseColor("#9FC6FF")
                    }

                    NeonParcelEngine.LaneChangeResult.AT_LEFT_BOUNDARY -> {
                        feedbackText = "Already at left boundary."
                        feedbackColor = Color.parseColor("#F1B17A")
                    }

                    NeonParcelEngine.LaneChangeResult.LOCKED,
                    NeonParcelEngine.LaneChangeResult.MOVED_RIGHT,
                    NeonParcelEngine.LaneChangeResult.AT_RIGHT_BOUNDARY -> {
                        feedbackText = "Lane switch locked."
                        feedbackColor = Color.parseColor("#E8A0A0")
                    }
                }
            } else {
                val result = engine.moveRight()
                when (result) {
                    NeonParcelEngine.LaneChangeResult.MOVED_RIGHT -> {
                        feedbackText = "Lane right."
                        feedbackColor = Color.parseColor("#9FC6FF")
                    }

                    NeonParcelEngine.LaneChangeResult.AT_RIGHT_BOUNDARY -> {
                        feedbackText = "Already at right boundary."
                        feedbackColor = Color.parseColor("#F1B17A")
                    }

                    NeonParcelEngine.LaneChangeResult.LOCKED,
                    NeonParcelEngine.LaneChangeResult.MOVED_LEFT,
                    NeonParcelEngine.LaneChangeResult.AT_LEFT_BOUNDARY -> {
                        feedbackText = "Lane switch locked."
                        feedbackColor = Color.parseColor("#E8A0A0")
                    }
                }
            }
            invalidate()
            return true
        }

        return super.onTouchEvent(event)
    }

    private fun onTick() {
        val snapshot = engine.snapshot()
        if (snapshot.phase == NeonParcelEngine.Phase.RUNNING) {
            when (engine.advanceStep()) {
                NeonParcelEngine.StepResult.PARCEL_COLLECTED -> {
                    feedbackText = "Parcel secured. Keep chaining."
                    feedbackColor = Color.parseColor("#BDE979")
                }

                NeonParcelEngine.StepResult.SHIELDED_HIT -> {
                    feedbackText = "Shield charge consumed. Next hit fails."
                    feedbackColor = Color.parseColor("#FFD069")
                }

                NeonParcelEngine.StepResult.CONTRACT_COMPLETE -> {
                    val run = engine.snapshot()
                    val progressSnapshot = progress.recordContractClear(
                        contractId = engine.currentContract().id,
                        score = run.score,
                        stars = run.starsEarned
                    )
                    feedbackText = "Contract clear ${run.starsEarned} stars. Streak ${progressSnapshot.streakDays}."
                    feedbackColor = Color.parseColor("#6EE7D2")
                }

                NeonParcelEngine.StepResult.FAILED -> {
                    feedbackText = "Collision confirmed. Tap Retry."
                    feedbackColor = Color.parseColor("#FF8C8C")
                }

                NeonParcelEngine.StepResult.ADVANCED,
                NeonParcelEngine.StepResult.LOCKED,
                NeonParcelEngine.StepResult.CAMPAIGN_COMPLETE -> Unit
            }
        }
        invalidate()
    }

    private fun handleRetryTap() {
        engine.retryContract()
        feedbackText = "Contract restarted."
        feedbackColor = Color.parseColor("#9FC6FF")
        invalidate()
    }

    private fun handleNextTap() {
        val moved = engine.advanceContract()
        val snapshot = engine.snapshot()
        if (moved) {
            feedbackText = "Next contract loaded."
            feedbackColor = Color.parseColor("#9FC6FF")
        } else {
            feedbackText = if (snapshot.campaignComplete) {
                "Campaign complete. Tap Retry to replay current contract."
            } else {
                "Finish contract before advancing."
            }
            feedbackColor = Color.parseColor("#F1B17A")
        }
        invalidate()
    }

    private fun drawHud(canvas: Canvas, snapshot: NeonParcelEngine.Snapshot) {
        val left = dp(16f)
        val contractId = engine.currentContract().id

        canvas.drawText("Neon Parcel Dash", left, dp(32f), textPaint)
        canvas.drawText(
            "${snapshot.contractTitle}  C${snapshot.contractIndex + 1}/3  Seg ${snapshot.segmentIndex}/${snapshot.totalSegments}",
            left,
            dp(54f),
            bodyPaint
        )
        canvas.drawText(
            "Score ${snapshot.score}  Parcels ${snapshot.parcelsCollected}  Chain ${snapshot.parcelChain}",
            left,
            dp(74f),
            bodyPaint
        )
        canvas.drawText(
            "Near Miss ${snapshot.nearMisses}  Risk ${snapshot.riskBonuses}  Shield ${if (snapshot.shieldAvailable) 1 else 0}",
            left,
            dp(94f),
            bodyPaint
        )
        canvas.drawText(
            "Best Score ${progress.bestScore()}  Best Stars ${progress.bestStars(contractId)}  Streak ${progress.streakDays()}",
            left,
            dp(114f),
            bodyPaint
        )
    }

    private fun drawRoad(canvas: Canvas, snapshot: NeonParcelEngine.Snapshot) {
        val top = dp(128f)
        val bottom = height - dp(170f)
        roadRect.set(dp(20f), top, width - dp(20f), bottom)

        canvas.drawRoundRect(roadRect, dp(20f), dp(20f), roadPaint)
        canvas.drawRoundRect(roadRect, dp(20f), dp(20f), cardStrokePaint)

        val laneWidth = roadRect.width() / snapshot.laneCount
        for (lane in 1 until snapshot.laneCount) {
            val x = roadRect.left + lane * laneWidth
            canvas.drawLine(x, roadRect.top, x, roadRect.bottom, lanePaint)
        }

        val dashCount = 10
        val dashHeight = roadRect.height() / (dashCount * 2f)
        for (lane in 1 until snapshot.laneCount) {
            val x = roadRect.left + lane * laneWidth
            for (i in 0 until dashCount) {
                val y = roadRect.top + i * dashHeight * 2f
                canvas.drawLine(x, y, x, y + dashHeight, laneDashPaint)
            }
        }

        val rowSpacing = roadRect.height() / 9f
        snapshot.nextSegments.forEachIndexed { index, segment ->
            val y = roadRect.bottom - rowSpacing * (index + 1)

            segment.obstacleLane?.let { lane ->
                val obstacleLeft = roadRect.left + lane * laneWidth + dp(8f)
                val obstacleRight = obstacleLeft + laneWidth - dp(16f)
                val obstacleRect = RectF(obstacleLeft, y - dp(14f), obstacleRight, y + dp(14f))
                canvas.drawRoundRect(obstacleRect, dp(8f), dp(8f), obstaclePaint)
            }

            segment.parcelLane?.let { lane ->
                val cx = roadRect.left + lane * laneWidth + laneWidth / 2f
                canvas.drawCircle(cx, y, dp(9f), parcelPaint)
            }
        }

        val riderY = roadRect.bottom - rowSpacing * 0.75f
        val riderX = laneCenterX(snapshot.runnerLane, laneWidth)
        canvas.drawCircle(riderX, riderY, dp(13f), riderPaint)
        canvas.drawCircle(riderX, riderY, dp(17f), riderGlowPaint)
    }

    private fun laneCenterX(lane: Int, laneWidth: Float): Float {
        return roadRect.left + lane * laneWidth + laneWidth / 2f
    }

    private fun drawControls(canvas: Canvas, snapshot: NeonParcelEngine.Snapshot) {
        val top = height - dp(130f)
        val buttonHeight = dp(42f)
        val gap = dp(10f)
        val buttonWidth = (width - dp(24f) * 2f - gap) / 2f

        retryRect.set(dp(24f), top, dp(24f) + buttonWidth, top + buttonHeight)
        nextRect.set(retryRect.right + gap, top, retryRect.right + gap + buttonWidth, top + buttonHeight)

        drawButton(canvas, retryRect, "Retry", true)
        drawButton(canvas, nextRect, "Next Contract", snapshot.contractComplete)

        bodyPaint.color = Color.parseColor("#9FB1D8")
        canvas.drawText(
            "Controls: tap LEFT/RIGHT side of road to switch lanes.",
            dp(24f),
            retryRect.top - dp(10f),
            bodyPaint
        )
        bodyPaint.color = Color.parseColor("#C4D1EC")
    }

    private fun drawButton(canvas: Canvas, rect: RectF, label: String, enabled: Boolean) {
        cardPaint.color = if (enabled) Color.parseColor("#1B355F") else Color.parseColor("#19263D")
        canvas.drawRoundRect(rect, dp(12f), dp(12f), cardPaint)
        canvas.drawRoundRect(rect, dp(12f), dp(12f), cardStrokePaint)
        buttonTextPaint.color = if (enabled) Color.parseColor("#E9F0FF") else Color.parseColor("#7B8FB8")
        canvas.drawText(label, rect.centerX(), rect.centerY() + dp(4f), buttonTextPaint)
    }

    private fun drawFeedback(canvas: Canvas, snapshot: NeonParcelEngine.Snapshot) {
        val panelRect = RectF(dp(16f), height - dp(78f), width - dp(16f), height - dp(16f))
        cardPaint.color = Color.parseColor("#0F1C30")
        canvas.drawRoundRect(panelRect, dp(14f), dp(14f), cardPaint)
        canvas.drawRoundRect(panelRect, dp(14f), dp(14f), cardStrokePaint)

        bodyPaint.color = feedbackColor
        canvas.drawText(feedbackText, panelRect.left + dp(12f), panelRect.top + dp(24f), bodyPaint)

        bodyPaint.color = Color.parseColor("#B7C7E8")
        val phaseText = when (snapshot.phase) {
            NeonParcelEngine.Phase.RUNNING -> "Running"
            NeonParcelEngine.Phase.CONTRACT_COMPLETE -> "Contract Complete"
            NeonParcelEngine.Phase.FAILED -> "Failed"
            NeonParcelEngine.Phase.CAMPAIGN_COMPLETE -> "Campaign Complete"
        }
        canvas.drawText(
            "Phase: $phaseText  Stars ${snapshot.starsEarned}  Total ${snapshot.totalStars}",
            panelRect.left + dp(12f),
            panelRect.top + dp(46f),
            bodyPaint
        )
        bodyPaint.color = Color.parseColor("#C4D1EC")
    }

    companion object {
        private const val TICK_MS = 300L
    }
}
