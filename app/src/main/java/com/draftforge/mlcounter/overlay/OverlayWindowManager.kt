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
    val statusText: String = "READY TO SCAN"
)

/**
 * Floating draggable pill and expandable Espresso Matrix HUD via WindowManager.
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
        statusTextView?.text = state.statusText.uppercase()
        autoScanBtn?.text = if (state.autoScanEnabled) "AUTO: ON" else "AUTO: OFF"
        autoScanBtn?.setTextColor(if (state.autoScanEnabled) COL_BG else COL_INK)
        autoScanBtn?.background = rectBg(
            fill = if (state.autoScanEnabled) COL_INK else COL_SURFACE,
            stroke = if (state.autoScanEnabled) COL_INK else COL_BORDER_STRONG,
            radiusDp = 2
        )

        enemiesRow?.let { row ->
            row.removeAllViews()
            state.detectedEnemies.forEachIndexed { idx, hero ->
                val chip = TextView(context).apply {
                    text = hero?.name?.take(6)?.uppercase() ?: "E${idx + 1}"
                    setTextColor(if (hero != null) COL_INK else COL_INK_MUTED)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                    typeface = Typeface.MONOSPACE
                    gravity = Gravity.CENTER
                    setPadding(dp(4), dp(5), dp(4), dp(5))
                    background = rectBg(
                        fill = if (hero != null) COL_SURFACE_ALT else COL_SURFACE,
                        stroke = if (hero != null) COL_ERR else COL_BORDER,
                        radiusDp = 2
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
                col.addView(mutedLine("Tap SCAN to match enemy slots"))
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
                        text = "$star${rec.hero.name.uppercase()}"
                        setTextColor(if (rec.isMastered) COL_WARN else COL_INK)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                        typeface = Typeface.MONOSPACE
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    }
                    val scoreTv = TextView(context).apply {
                        text = badge
                        setTextColor(COL_OK)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                        typeface = Typeface.MONOSPACE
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
                col.addView(mutedLine("No threat items triggered"))
            } else {
                state.topItems.take(3).forEach { rec ->
                    val tv = TextView(context).apply {
                        text = "${rec.item.name.uppercase()} · ${rec.triggeredByEnemies.joinToString(", ")}"
                        setTextColor(COL_INK)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                        typeface = Typeface.MONOSPACE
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
            background = rectBg(
                fill = COL_BG_ALPHA,
                stroke = COL_BORDER_STRONG,
                radiusDp = 2
            )
            elevation = dp(4).toFloat()
        }
        val dot = View(context).apply {
            background = rectBg(fill = COL_OK, stroke = Color.TRANSPARENT, radiusDp = 1)
        }
        pill.addView(dot, LinearLayout.LayoutParams(dp(6), dp(6)).apply { marginEnd = dp(8) })

        val label = TextView(context).apply {
            text = "DF · 0/5"
            setTextColor(COL_INK)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.MONOSPACE
        }
        pillCountText = label
        pill.addView(label)
        return pill
    }

    private fun buildHudView(): LinearLayout {
        val hud = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rectBg(
                fill = COL_BG_ALPHA,
                stroke = COL_BORDER_STRONG,
                radiusDp = 2
            )
            elevation = dp(6).toFloat()
            layoutParams = LinearLayout.LayoutParams(dp(264), LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(context).apply {
            text = "DRAFTFORGE HUD"
            setTextColor(COL_INK)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
            letterSpacing = 0.08f
        }
        val collapseBtn = TextView(context).apply {
            text = "HIDE"
            setTextColor(COL_INK_MUTED)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = Typeface.MONOSPACE
            setPadding(dp(10), dp(4), dp(2), dp(4))
            setOnClickListener { setExpanded(false) }
        }
        header.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(collapseBtn)
        attachDragListener(header, onClick = null)
        hud.addView(header)

        val status = TextView(context).apply {
            text = "READY TO SCAN"
            setTextColor(COL_INK_MUTED)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            typeface = Typeface.MONOSPACE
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
        val scanBtn = compactButton("SCAN", COL_INK, COL_INK, COL_BG) { onScanNow() }
        val autoBtn = compactButton("AUTO: OFF", COL_SURFACE, COL_BORDER_STRONG, COL_INK) { onToggleAutoScan() }
        val stopBtn = compactButton("STOP", COL_ERR, COL_ERR, COL_BG) { onStopService() }
        autoScanBtn = autoBtn

        controls.addView(scanBtn, LinearLayout.LayoutParams(0, dp(34), 0.95f).apply { marginEnd = dp(4) })
        controls.addView(autoBtn, LinearLayout.LayoutParams(0, dp(34), 1.2f).apply { marginEnd = dp(4) })
        controls.addView(stopBtn, LinearLayout.LayoutParams(0, dp(34), 0.85f))
        hud.addView(controls)

        return hud
    }

    private fun sectionTitle(text: String): TextView = TextView(context).apply {
        this.text = text
        setTextColor(COL_INK_MUTED)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
        typeface = Typeface.MONOSPACE
        letterSpacing = 0.08f
    }

    private fun mutedLine(text: String): TextView = TextView(context).apply {
        this.text = text
        setTextColor(COL_INK_MUTED)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
        typeface = Typeface.MONOSPACE
        setPadding(0, dp(2), 0, dp(2))
    }

    private fun compactButton(
        label: String,
        fill: Int,
        stroke: Int,
        textColor: Int,
        onClick: () -> Unit
    ): Button = Button(context).apply {
        text = label
        isAllCaps = false
        setTextColor(textColor)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
        typeface = Typeface.MONOSPACE
        setPadding(dp(4), 0, dp(4), 0)
        minHeight = 0
        minimumHeight = 0
        minWidth = 0
        minimumWidth = 0
        background = rectBg(fill = fill, stroke = stroke, radiusDp = 2)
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
                    if (!dragging) onClick?.invoke()
                    true
                }
                else -> false
            }
        }
    }

    private fun rectBg(fill: Int, stroke: Int, radiusDp: Int) = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(radiusDp).toFloat()
        setColor(fill)
        setStroke((1f * context.resources.displayMetrics.density).toInt().coerceAtLeast(1), stroke)
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()

    private companion object {
        val COL_BG = Color.parseColor("#140E0E")
        val COL_BG_ALPHA = Color.parseColor("#EC140E0E")
        val COL_SURFACE = Color.parseColor("#1C1515")
        val COL_SURFACE_ALT = Color.parseColor("#261D1C")
        val COL_BORDER = Color.parseColor("#362A29")
        val COL_BORDER_STRONG = Color.parseColor("#524341")
        val COL_INK = Color.parseColor("#E6DDD3")
        val COL_INK_MUTED = Color.parseColor("#8C7E77")
        val COL_OK = Color.parseColor("#8AC492")
        val COL_WARN = Color.parseColor("#D9A760")
        val COL_ERR = Color.parseColor("#D96B5E")
    }
}
