package com.draftforge.mlcounter.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.draftforge.mlcounter.data.model.Hero
import com.draftforge.mlcounter.domain.HeroRecommendation
import com.draftforge.mlcounter.domain.ItemRecommendation
import kotlin.math.abs

data class OverlayHudState(
    val detectedEnemies: List<Hero?> = List(5) { null },
    val topCounters: List<HeroRecommendation> = emptyList(),
    val topItems: List<ItemRecommendation> = emptyList(),
    val autoScanEnabled: Boolean = false,
    val statusText: String = "Ready to scan"
)

/**
 * Manages the floating draggable pill and expandable dark tactical HUD via WindowManager.
 */
class OverlayWindowManager(
    private val context: Context,
    private val onScanNow: () -> Unit,
    private val onToggleAutoScan: () -> Unit,
    private val onStopService: () -> Unit,
    private val onCycleEnemySlot: (Int) -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var rootView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isExpanded = false
    private var lastState = OverlayHudState()

    private var pillContainer: LinearLayout? = null
    private var pillCountText: TextView? = null
    private var hudContainer: LinearLayout? = null
    private var statusTextView: TextView? = null
    private var enemiesRow: LinearLayout? = null
    private var countersColumn: LinearLayout? = null
    private var itemsColumn: LinearLayout? = null
    private var autoScanBtn: Button? = null

    fun show() {
        if (rootView != null) return

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(90)
        }
        layoutParams = params

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        val pill = buildPillView()
        val hud = buildHudView()
        hud.visibility = View.GONE

        pillContainer = pill
        hudContainer = hud

        container.addView(pill)
        container.addView(hud)

        attachDragListener(pill, onClick = { setExpanded(true) })
        rootView = container
        runCatching { windowManager.addView(container, params) }
        render(lastState)
    }

    fun render(state: OverlayHudState) {
        lastState = state
        val count = state.detectedEnemies.count { it != null }
        pillCountText?.text = "DF · $count/5"
        statusTextView?.text = state.statusText
        autoScanBtn?.text = if (state.autoScanEnabled) "Auto: ON" else "Auto: OFF"
        autoScanBtn?.background = roundedBg(
            fill = if (state.autoScanEnabled) Color.parseColor("#0E7490") else Color.parseColor("#1E293B"),
            stroke = if (state.autoScanEnabled) Color.parseColor("#22D3EE") else Color.parseColor("#334155"),
            radiusDp = 8
        )

        enemiesRow?.let { row ->
            row.removeAllViews()
            state.detectedEnemies.forEachIndexed { idx, hero ->
                val chip = TextView(context).apply {
                    text = hero?.name?.take(7) ?: "E${idx + 1}"
                    setTextColor(if (hero != null) Color.WHITE else Color.parseColor("#94A3B8"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setPadding(dp(6), dp(4), dp(6), dp(4))
                    background = roundedBg(
                        fill = if (hero != null) Color.parseColor("#3F1D2E") else Color.parseColor("#1A243D"),
                        stroke = if (hero != null) Color.parseColor("#F43F5E") else Color.parseColor("#334155"),
                        radiusDp = 6
                    )
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setOnClickListener { onCycleEnemySlot(idx) }
                }
                val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = if (idx < 4) dp(4) else 0
                }
                row.addView(chip, lp)
            }
        }

        countersColumn?.let { col ->
            col.removeAllViews()
            if (state.topCounters.isEmpty()) {
                col.addView(mutedLine("Tap Scan or pick enemies"))
            } else {
                state.topCounters.take(3).forEach { rec ->
                    val star = if (rec.isMastered) "★ " else ""
                    val topDelta = rec.counterReasons.firstOrNull { it.isPositive }?.deltaPct
                    val badge = if (topDelta != null) "+${"%.1f".format(topDelta)}%" else "${"%.0f".format(rec.totalScore)}"
                    val line = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(0, dp(2), 0, dp(2))
                    }
                    val nameTv = TextView(context).apply {
                        text = "$star${rec.hero.name}"
                        setTextColor(if (rec.isMastered) Color.parseColor("#FCD34D") else Color.WHITE)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                        typeface = Typeface.DEFAULT_BOLD
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    }
                    val scoreTv = TextView(context).apply {
                        text = badge
                        setTextColor(Color.parseColor("#10B981"))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                        typeface = Typeface.DEFAULT_BOLD
                    }
                    line.addView(nameTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                    line.addView(scoreTv)
                    col.addView(line)
                }
            }
        }

        itemsColumn?.let { col ->
            col.removeAllViews()
            if (state.topItems.isEmpty()) {
                col.addView(mutedLine("No threat items triggered yet"))
            } else {
                state.topItems.take(3).forEach { rec ->
                    val tv = TextView(context).apply {
                        text = "• ${rec.item.name} — ${rec.triggeredByEnemies.joinToString(", ")}"
                        setTextColor(Color.parseColor("#E2E8F0"))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        setPadding(0, dp(1), 0, dp(1))
                    }
                    col.addView(tv)
                }
            }
        }
    }

    private fun setExpanded(expanded: Boolean) {
        isExpanded = expanded
        pillContainer?.visibility = if (expanded) View.GONE else View.VISIBLE
        hudContainer?.visibility = if (expanded) View.VISIBLE else View.GONE
        rootView?.let { v ->
            layoutParams?.let { lp ->
                runCatching { windowManager.updateViewLayout(v, lp) }
            }
        }
    }

    fun hide() {
        rootView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        rootView = null
        layoutParams = null
    }

    private fun buildPillView(): LinearLayout {
        val pill = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = roundedBg(
                fill = Color.parseColor("#E60B0F19"),
                stroke = Color.parseColor("#22D3EE"),
                radiusDp = 20,
                strokeWidthDp = 1.5f
            )
            elevation = dp(6).toFloat()
        }
        val dot = View(context).apply {
            background = roundedBg(
                fill = Color.parseColor("#10B981"),
                stroke = Color.TRANSPARENT,
                radiusDp = 5
            )
        }
        pill.addView(dot, LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(6) })

        val label = TextView(context).apply {
            text = "DF · 0/5"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
        }
        pillCountText = label
        pill.addView(label)
        return pill
    }

    private fun buildHudView(): LinearLayout {
        val hud = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = roundedBg(
                fill = Color.parseColor("#E80B0F19"),
                stroke = Color.parseColor("#22D3EE"),
                radiusDp = 14,
                strokeWidthDp = 1.5f
            )
            elevation = dp(8).toFloat()
            layoutParams = LinearLayout.LayoutParams(dp(260), LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(context).apply {
            text = "DraftForge Live"
            setTextColor(Color.parseColor("#22D3EE"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
        }
        val collapseBtn = TextView(context).apply {
            text = "—"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(2), dp(6), dp(2))
            setOnClickListener { setExpanded(false) }
        }
        header.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(collapseBtn)
        attachDragListener(header, onClick = null)
        hud.addView(header)

        val status = TextView(context).apply {
            text = "Ready to scan"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setPadding(0, dp(2), 0, dp(6))
        }
        statusTextView = status
        hud.addView(status)

        hud.addView(sectionTitle("ENEMIES (TAP TO CLEAR)"))
        val eRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(3), 0, dp(6))
        }
        enemiesRow = eRow
        hud.addView(eRow)

        hud.addView(sectionTitle("TOP COUNTERS"))
        val cCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(2), 0, dp(6))
        }
        countersColumn = cCol
        hud.addView(cCol)

        hud.addView(sectionTitle("COUNTER ITEMS"))
        val iCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(2), 0, dp(8))
        }
        itemsColumn = iCol
        hud.addView(iCol)

        val controls = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val scanBtn = compactButton("Scan", "#0E7490", "#22D3EE") { onScanNow() }
        val autoBtn = compactButton("Auto: OFF", "#1E293B", "#334155") { onToggleAutoScan() }
        val stopBtn = compactButton("Stop", "#4C1D24", "#F43F5E") { onStopService() }
        autoScanBtn = autoBtn

        controls.addView(scanBtn, LinearLayout.LayoutParams(0, dp(32), 1f).apply { marginEnd = dp(4) })
        controls.addView(autoBtn, LinearLayout.LayoutParams(0, dp(32), 1.15f).apply { marginEnd = dp(4) })
        controls.addView(stopBtn, LinearLayout.LayoutParams(0, dp(32), 0.85f))
        hud.addView(controls)

        return hud
    }

    private fun sectionTitle(text: String): TextView = TextView(context).apply {
        this.text = text
        setTextColor(Color.parseColor("#64748B"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
        typeface = Typeface.DEFAULT_BOLD
        letterSpacing = 0.08f
    }

    private fun mutedLine(text: String): TextView = TextView(context).apply {
        this.text = text
        setTextColor(Color.parseColor("#94A3B8"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
        setPadding(0, dp(2), 0, dp(2))
    }

    private fun compactButton(label: String, fillHex: String, strokeHex: String, onClick: () -> Unit): Button =
        Button(context).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(4), 0, dp(4), 0)
            minHeight = 0
            minimumHeight = 0
            minWidth = 0
            minimumWidth = 0
            background = roundedBg(
                fill = Color.parseColor(fillHex),
                stroke = Color.parseColor(strokeHex),
                radiusDp = 8
            )
            setOnClickListener { onClick() }
        }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragListener(target: View, onClick: (() -> Unit)?) {
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var dragging = false

        target.setOnTouchListener { _, event ->
            val params = layoutParams ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) {
                        dragging = true
                    }
                    params.x = (startX + dx).coerceAtLeast(0)
                    params.y = (startY + dy).coerceAtLeast(0)
                    rootView?.let { v ->
                        runCatching { windowManager.updateViewLayout(v, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragging) {
                        onClick?.invoke()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun roundedBg(fill: Int, stroke: Int, radiusDp: Int, strokeWidthDp: Float = 1f) =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(fill)
            setStroke((strokeWidthDp * context.resources.displayMetrics.density).toInt(), stroke)
        }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
}
