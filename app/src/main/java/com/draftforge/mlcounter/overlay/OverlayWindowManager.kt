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
 * Floating draggable pill and expandable Soft Sage HUD via WindowManager.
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
        pillCountText?.text = "MLD · $count/5"
        statusTextView?.text = state.statusText
        autoScanBtn?.text = if (state.autoScanEnabled) "Auto: On" else "Auto: Off"
        autoScanBtn?.setTextColor(if (state.autoScanEnabled) Color.WHITE else COL_INK)
        autoScanBtn?.background = pillBg(
            fill = if (state.autoScanEnabled) COL_GREEN else COL_SUBTLE,
            radiusDp = 16
        )

        enemiesRow?.let { row ->
            row.removeAllViews()
            state.detectedEnemies.forEachIndexed { idx, hero ->
                val chip = TextView(context).apply {
                    text = hero?.name?.take(6) ?: "E${idx + 1}"
                    setTextColor(if (hero != null) Color.WHITE else COL_MUTED)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setPadding(dp(4), dp(5), dp(4), dp(5))
                    background = pillBg(
                        fill = if (hero != null) COL_CORAL else COL_SUBTLE,
                        radiusDp = 10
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
                col.addView(mutedLine("Tap Scan to detect enemy picks"))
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
                        setTextColor(if (rec.isMastered) COL_WARN_TEXT else COL_INK)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                        typeface = Typeface.DEFAULT_BOLD
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    }
                    val scoreTv = TextView(context).apply {
                        text = badge
                        setTextColor(COL_OK_TEXT)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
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
                col.addView(mutedLine("No threat items triggered"))
            } else {
                state.topItems.take(3).forEach { rec ->
                    val tv = TextView(context).apply {
                        text = "${rec.item.name} · ${rec.triggeredByEnemies.joinToString(", ")}"
                        setTextColor(COL_INK)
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
            setPadding(dp(14), dp(9), dp(14), dp(9))
            background = pillBg(fill = COL_SURFACE, radiusDp = 24)
            elevation = dp(6).toFloat()
        }
        val dot = View(context).apply {
            background = pillBg(fill = COL_GREEN, radiusDp = 6)
        }
        pill.addView(dot, LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(8) })

        val label = TextView(context).apply {
            text = "MLD · 0/5"
            setTextColor(COL_INK)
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
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = pillBg(fill = COL_SURFACE, radiusDp = 22)
            elevation = dp(8).toFloat()
            layoutParams = LinearLayout.LayoutParams(dp(264), LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(context).apply {
            text = "MLDraft HUD"
            setTextColor(COL_INK)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.DEFAULT_BOLD
        }
        val collapseBtn = TextView(context).apply {
            text = "Hide"
            setTextColor(COL_MUTED)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(4), dp(8), dp(4))
            background = pillBg(fill = COL_SUBTLE, radiusDp = 12)
            setOnClickListener { setExpanded(false) }
        }
        header.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(collapseBtn)
        attachDragListener(header, onClick = null)
        hud.addView(header)

        val status = TextView(context).apply {
            text = "Ready to scan"
            setTextColor(COL_MUTED)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setPadding(0, dp(2), 0, dp(8))
        }
        statusTextView = status
        hud.addView(status)

        hud.addView(sectionTitle("Enemies (tap to clear)"))
        val eRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(4), 0, dp(8))
        }
        enemiesRow = eRow
        hud.addView(eRow)

        hud.addView(sectionTitle("Top Counters"))
        val cCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(2), 0, dp(8))
        }
        countersColumn = cCol
        hud.addView(cCol)

        hud.addView(sectionTitle("Counter Items"))
        val iCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(2), 0, dp(10))
        }
        itemsColumn = iCol
        hud.addView(iCol)

        val controls = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val scanBtn = compactButton("Scan", COL_INK, Color.WHITE) { onScanNow() }
        val autoBtn = compactButton("Auto: Off", COL_SUBTLE, COL_INK) { onToggleAutoScan() }
        val stopBtn = compactButton("Stop", COL_CORAL, COL_INK) { onStopService() }
        autoScanBtn = autoBtn

        controls.addView(scanBtn, LinearLayout.LayoutParams(0, dp(36), 0.95f).apply { marginEnd = dp(5) })
        controls.addView(autoBtn, LinearLayout.LayoutParams(0, dp(36), 1.2f).apply { marginEnd = dp(5) })
        controls.addView(stopBtn, LinearLayout.LayoutParams(0, dp(36), 0.85f))
        hud.addView(controls)

        return hud
    }

    private fun sectionTitle(text: String): TextView = TextView(context).apply {
        this.text = text
        setTextColor(COL_MUTED)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
        typeface = Typeface.DEFAULT_BOLD
    }

    private fun mutedLine(text: String): TextView = TextView(context).apply {
        this.text = text
        setTextColor(COL_MUTED)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
        setPadding(0, dp(2), 0, dp(2))
    }

    private fun compactButton(
        label: String,
        fill: Int,
        textColor: Int,
        onClick: () -> Unit
    ): Button = Button(context).apply {
        text = label
        isAllCaps = false
        setTextColor(textColor)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(4), 0, dp(4), 0)
        minHeight = 0
        minimumHeight = 0
        minWidth = 0
        minimumWidth = 0
        stateListAnimator = null
        background = pillBg(fill = fill, radiusDp = 16)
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

    private fun pillBg(fill: Int, radiusDp: Int) = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(radiusDp).toFloat()
        setColor(fill)
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()

    private companion object {
        val COL_SURFACE = Color.parseColor("#F5FAFCFB")
        val COL_SUBTLE = Color.parseColor("#EEF2F1")
        val COL_INK = Color.parseColor("#111615")
        val COL_MUTED = Color.parseColor("#6B7975")
        val COL_GREEN = Color.parseColor("#6EB082")
        val COL_CORAL = Color.parseColor("#DC857C")
        val COL_OK_TEXT = Color.parseColor("#2D7A4D")
        val COL_WARN_TEXT = Color.parseColor("#9B7419")
    }
}
