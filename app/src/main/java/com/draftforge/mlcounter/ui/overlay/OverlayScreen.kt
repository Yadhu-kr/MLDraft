package com.draftforge.mlcounter.ui.overlay

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.draftforge.mlcounter.AppContainer
import com.draftforge.mlcounter.data.model.AspectPreset
import com.draftforge.mlcounter.data.model.DraftSide
import com.draftforge.mlcounter.data.model.MatrixThemeMode
import com.draftforge.mlcounter.data.model.OverlayCalibration
import com.draftforge.mlcounter.data.model.UserProfile
import com.draftforge.mlcounter.overlay.DraftOverlayService
import com.draftforge.mlcounter.overlay.SlotCoordinateMapper
import com.draftforge.mlcounter.ui.components.DottedLeaderRow
import com.draftforge.mlcounter.ui.components.MatrixActionButton
import com.draftforge.mlcounter.ui.components.MatrixScrollGridContainer
import com.draftforge.mlcounter.ui.components.MatrixSectionLabel
import com.draftforge.mlcounter.ui.components.MatrixSegmentedChoice
import com.draftforge.mlcounter.ui.components.ReticleViewport
import com.draftforge.mlcounter.ui.components.SegmentedSliderControl
import com.draftforge.mlcounter.ui.theme.TuiTheme
import kotlinx.coroutines.launch

@Composable
fun OverlayScreen(
    container: AppContainer,
    profile: UserProfile,
    listState: LazyListState,
    gridOffsetY: MutableFloatState,
    onRequestStartOverlay: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val p = TuiTheme.palette
    val db by container.mlbbRepository.database.collectAsState()
    val isRunning by DraftOverlayService.isRunning.collectAsState()

    var refreshStatus by remember { mutableStateOf<String?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }

    var canDrawOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var notifGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }

    // Refresh permission readouts automatically when returning from Android Settings.
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canDrawOverlay = Settings.canDrawOverlays(context)
                notifGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> notifGranted = granted }

    val cal = profile.overlayCalibration
    var localFirstY by remember(cal.firstSlotY) { mutableFloatStateOf(cal.firstSlotY) }
    var localSpacing by remember(cal.slotSpacingY) { mutableFloatStateOf(cal.slotSpacingY) }
    val activeColX = if (profile.draftSide == DraftSide.BLUE) cal.blueEnemyColumnX else cal.redEnemyColumnX
    var localColX by remember(activeColX) { mutableFloatStateOf(activeColX) }

    val previewCal = cal.copy(
        firstSlotY = localFirstY,
        slotSpacingY = localSpacing,
        blueEnemyColumnX = if (profile.draftSide == DraftSide.BLUE) localColX else cal.blueEnemyColumnX,
        redEnemyColumnX = if (profile.draftSide == DraftSide.RED) localColX else cal.redEnemyColumnX
    )

    MatrixScrollGridContainer(gridOffsetY = gridOffsetY) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Live Overlay status & permissions
            item(key = "overlay_status") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MatrixSectionLabel(text = "LIVE OVERLAY")
                    DottedLeaderRow(
                        label = "SERVICE",
                        value = if (isRunning) "LIVE" else "OFF",
                        valueColor = if (isRunning) p.ok else p.inkMuted
                    )
                    HorizontalDivider(thickness = 1.dp, color = p.border)
                    DottedLeaderRow(
                        label = "OVERLAY PERMISSION",
                        value = if (canDrawOverlay) "GRANTED" else "ENABLE",
                        valueColor = if (canDrawOverlay) p.ok else p.err,
                        showChevron = !canDrawOverlay,
                        onClick = if (!canDrawOverlay) {
                            {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                )
                            }
                        } else null
                    )
                    HorizontalDivider(thickness = 1.dp, color = p.border)
                    DottedLeaderRow(
                        label = "NOTIFICATIONS",
                        value = if (notifGranted) "GRANTED" else "ENABLE",
                        valueColor = if (notifGranted) p.ok else p.warn,
                        showChevron = !notifGranted,
                        onClick = if (!notifGranted) {
                            {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                        } else null
                    )
                    Spacer(Modifier.height(4.dp))
                    MatrixActionButton(
                        label = if (isRunning) "STOP LIVE OVERLAY" else "START LIVE OVERLAY",
                        primary = !isRunning,
                        danger = isRunning,
                        onClick = {
                            if (isRunning) DraftOverlayService.stop(context)
                            else onRequestStartOverlay()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Slot calibration
            item(key = "calibration") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MatrixSectionLabel(text = "SLOT CALIBRATION")
                    MatrixSegmentedChoice(
                        options = listOf(
                            DraftSide.BLUE to "BLUE SIDE (RIGHT)",
                            DraftSide.RED to "RED SIDE (LEFT)"
                        ),
                        selected = profile.draftSide,
                        onSelect = { side ->
                            scope.launch { container.preferencesRepository.setDraftSide(side) }
                        }
                    )
                    MatrixSegmentedChoice(
                        options = AspectPreset.entries.map { it to it.label },
                        selected = cal.preset,
                        onSelect = { preset ->
                            scope.launch {
                                container.preferencesRepository.updateCalibration(
                                    if (preset == AspectPreset.CUSTOM) cal.copy(preset = AspectPreset.CUSTOM)
                                    else OverlayCalibration.forPreset(preset)
                                )
                            }
                        }
                    )

                    ReticleViewport(contentPadding = 10.dp) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(if (cal.preset == AspectPreset.RATIO_16_9) 16f / 9f else 20f / 9f)
                                .background(p.surface)
                        ) {
                            val w = size.width.toInt()
                            val h = size.height.toInt()
                            val rects = SlotCoordinateMapper.enemySlotRects(w, h, previewCal, profile.draftSide)
                            drawRect(
                                color = p.borderStrong,
                                topLeft = Offset(size.width * 0.14f, size.height * 0.10f),
                                size = Size(size.width * 0.72f, size.height * 0.80f),
                                style = Stroke(width = 1.dp.toPx())
                            )
                            rects.forEach { r ->
                                drawRect(
                                    color = p.err.copy(alpha = 0.22f),
                                    topLeft = Offset(r.left.toFloat(), r.top.toFloat()),
                                    size = Size(r.width.toFloat(), r.height.toFloat())
                                )
                                drawRect(
                                    color = p.err,
                                    topLeft = Offset(r.left.toFloat(), r.top.toFloat()),
                                    size = Size(r.width.toFloat(), r.height.toFloat()),
                                    style = Stroke(width = 1.5.dp.toPx())
                                )
                            }
                        }
                    }

                    SegmentedSliderControl(
                        label = "FIRST SLOT Y",
                        value = localFirstY,
                        valueRange = 0.08f..0.35f,
                        valueLabel = "${"%.3f".format(localFirstY)}",
                        onValueChange = { localFirstY = it },
                        onValueChangeFinished = {
                            scope.launch {
                                container.preferencesRepository.updateCalibration(
                                    cal.copy(preset = AspectPreset.CUSTOM, firstSlotY = localFirstY)
                                )
                            }
                        }
                    )
                    SegmentedSliderControl(
                        label = "SLOT SPACING",
                        value = localSpacing,
                        valueRange = 0.10f..0.20f,
                        valueLabel = "${"%.3f".format(localSpacing)}",
                        onValueChange = { localSpacing = it },
                        onValueChangeFinished = {
                            scope.launch {
                                container.preferencesRepository.updateCalibration(
                                    cal.copy(preset = AspectPreset.CUSTOM, slotSpacingY = localSpacing)
                                )
                            }
                        }
                    )
                    SegmentedSliderControl(
                        label = "ENEMY COLUMN X",
                        value = localColX,
                        valueRange = 0.02f..0.98f,
                        valueLabel = "${"%.3f".format(localColX)}",
                        onValueChange = { localColX = it },
                        onValueChangeFinished = {
                            val updated = if (profile.draftSide == DraftSide.BLUE) {
                                cal.copy(preset = AspectPreset.CUSTOM, blueEnemyColumnX = localColX)
                            } else {
                                cal.copy(preset = AspectPreset.CUSTOM, redEnemyColumnX = localColX)
                            }
                            scope.launch { container.preferencesRepository.updateCalibration(updated) }
                        }
                    )
                }
            }

            // Appearance (Espresso / Parchment matching Bubble)
            item(key = "appearance") {
                Column {
                    MatrixSectionLabel(text = "APPEARANCE")
                    val isDark = profile.themeMode == MatrixThemeMode.ESPRESSO
                    DottedLeaderRow(
                        label = "THEME",
                        value = if (isDark) "DARK" else "PAPER",
                        onClick = {
                            val next = if (isDark) MatrixThemeMode.PARCHMENT else MatrixThemeMode.ESPRESSO
                            scope.launch { container.preferencesRepository.setThemeMode(next) }
                        }
                    )
                }
            }

            // Database status & refresh
            item(key = "database") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MatrixSectionLabel(text = "DATABASE")
                    DottedLeaderRow("HEROES", "${db?.heroes?.size ?: 0}", minHeight = 40.dp)
                    HorizontalDivider(thickness = 1.dp, color = p.border)
                    DottedLeaderRow("ITEMS", "${db?.items?.size ?: 0}", minHeight = 40.dp)
                    HorizontalDivider(thickness = 1.dp, color = p.border)
                    DottedLeaderRow(
                        label = "UPDATED",
                        value = db?.updatedAt?.take(10) ?: "—",
                        valueColor = p.inkMuted,
                        minHeight = 40.dp
                    )
                    refreshStatus?.let { msg ->
                        Text(
                            text = msg,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = if (msg.startsWith("ERROR")) p.err else p.ok
                        )
                    }
                    MatrixActionButton(
                        label = if (isRefreshing) "REFRESHING..." else "REFRESH LIVE DATA",
                        primary = false,
                        enabled = !isRefreshing,
                        onClick = {
                            isRefreshing = true
                            refreshStatus = "FETCHING LATEST DATA..."
                            scope.launch {
                                val res = container.mlbbRepository.refreshFromRemote()
                                refreshStatus = res.fold(
                                    onSuccess = { "UPDATED: ${it.heroes.size} HEROES, ${it.items.size} ITEMS" },
                                    onFailure = { "ERROR: ${it.localizedMessage}" }
                                )
                                isRefreshing = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Data from MLBB Meta Analyser, MLBBDex & Rone Arena API. Game data © Moonton. Unofficial fan-made utility.",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = p.inkMuted
                    )
                }
            }
        }
    }
}
