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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.draftforge.mlcounter.AppContainer
import com.draftforge.mlcounter.data.model.AppThemeMode
import com.draftforge.mlcounter.data.model.AspectPreset
import com.draftforge.mlcounter.data.model.DraftSide
import com.draftforge.mlcounter.data.model.OverlayCalibration
import com.draftforge.mlcounter.data.model.UserProfile
import com.draftforge.mlcounter.overlay.DraftOverlayService
import com.draftforge.mlcounter.overlay.SlotCoordinateMapper
import com.draftforge.mlcounter.ui.components.PillShape
import com.draftforge.mlcounter.ui.components.SageActionButton
import com.draftforge.mlcounter.ui.components.SageCard
import com.draftforge.mlcounter.ui.components.SageCardDivider
import com.draftforge.mlcounter.ui.components.SageSectionHeader
import com.draftforge.mlcounter.ui.components.SageSegmentedToggle
import com.draftforge.mlcounter.ui.components.SageSliderControl
import com.draftforge.mlcounter.ui.components.SageStatusDot
import com.draftforge.mlcounter.ui.theme.SageTheme
import kotlinx.coroutines.launch

@Composable
fun OverlayScreen(
    container: AppContainer,
    profile: UserProfile,
    listState: LazyListState,
    onRequestStartOverlay: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val p = SageTheme.palette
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

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Permissions & Launch card
        item(key = "permissions") {
            SageCard {
                SageSectionHeader(
                    title = "Live Draft Overlay",
                    subtitle = "Read-only MediaProjection scanner"
                )
                Spacer(Modifier.height(12.dp))
                PermissionRow(
                    title = "Overlay Service",
                    status = if (isRunning) "Live" else "Off",
                    dotColor = if (isRunning) p.pastelGreen else p.inkMuted,
                    actionLabel = null,
                    onAction = null
                )
                SageCardDivider()
                PermissionRow(
                    title = "Display over other apps",
                    status = if (canDrawOverlay) "Granted" else "Required",
                    dotColor = if (canDrawOverlay) p.pastelGreen else p.pastelCoral,
                    actionLabel = if (!canDrawOverlay) "Grant" else null,
                    onAction = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                        )
                    }
                )
                SageCardDivider()
                PermissionRow(
                    title = "Notifications",
                    status = if (notifGranted) "Granted" else "Needed",
                    dotColor = if (notifGranted) p.pastelGreen else p.pastelYellow,
                    actionLabel = if (!notifGranted) "Allow" else null,
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
                Spacer(Modifier.height(14.dp))
                SageActionButton(
                    label = if (isRunning) "Stop Live Overlay" else "Start Live Overlay",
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

        // Calibration card
        item(key = "calibration") {
            SageCard {
                SageSectionHeader(
                    title = "Slot Calibration",
                    subtitle = "Match enemy draft portrait positions"
                )
                Spacer(Modifier.height(12.dp))
                SageSegmentedToggle(
                    options = listOf(
                        DraftSide.BLUE to "Blue Side",
                        DraftSide.RED to "Red Side"
                    ),
                    selected = profile.draftSide,
                    onSelect = { side ->
                        scope.launch { container.preferencesRepository.setDraftSide(side) }
                    },
                    modifier = Modifier.background(p.surfaceSubtle, PillShape)
                )
                Spacer(Modifier.height(8.dp))
                SageSegmentedToggle(
                    options = AspectPreset.entries.map { it to it.label.lowercase().replaceFirstChar(Char::uppercase) },
                    selected = cal.preset,
                    onSelect = { preset ->
                        scope.launch {
                            container.preferencesRepository.updateCalibration(
                                if (preset == AspectPreset.CUSTOM) cal.copy(preset = AspectPreset.CUSTOM)
                                else OverlayCalibration.forPreset(preset)
                            )
                        }
                    },
                    modifier = Modifier.background(p.surfaceSubtle, PillShape)
                )
                Spacer(Modifier.height(12.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(if (cal.preset == AspectPreset.RATIO_16_9) 16f / 9f else 20f / 9f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(p.surfaceSubtle)
                ) {
                    val w = size.width.toInt()
                    val h = size.height.toInt()
                    val rects = SlotCoordinateMapper.enemySlotRects(w, h, previewCal, profile.draftSide)
                    drawRoundRect(
                        color = p.surface,
                        topLeft = Offset(size.width * 0.14f, size.height * 0.10f),
                        size = Size(size.width * 0.72f, size.height * 0.80f),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                    rects.forEach { r ->
                        val cr = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                        drawRoundRect(
                            color = p.pastelCoral.copy(alpha = 0.28f),
                            topLeft = Offset(r.left.toFloat(), r.top.toFloat()),
                            size = Size(r.width.toFloat(), r.height.toFloat()),
                            cornerRadius = cr
                        )
                        drawRoundRect(
                            color = p.pastelCoral,
                            topLeft = Offset(r.left.toFloat(), r.top.toFloat()),
                            size = Size(r.width.toFloat(), r.height.toFloat()),
                            cornerRadius = cr,
                            style = Stroke(width = 1.6.dp.toPx())
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                SageSliderControl(
                    label = "First Slot Y",
                    value = localFirstY,
                    valueRange = 0.08f..0.35f,
                    valueLabel = "${"%.3f".format(localFirstY)}",
                    accentColor = p.pastelBlue,
                    onValueChange = { localFirstY = it },
                    onValueChangeFinished = {
                        scope.launch {
                            container.preferencesRepository.updateCalibration(
                                cal.copy(preset = AspectPreset.CUSTOM, firstSlotY = localFirstY)
                            )
                        }
                    }
                )
                SageSliderControl(
                    label = "Slot Spacing",
                    value = localSpacing,
                    valueRange = 0.10f..0.20f,
                    valueLabel = "${"%.3f".format(localSpacing)}",
                    accentColor = p.pastelGreen,
                    onValueChange = { localSpacing = it },
                    onValueChangeFinished = {
                        scope.launch {
                            container.preferencesRepository.updateCalibration(
                                cal.copy(preset = AspectPreset.CUSTOM, slotSpacingY = localSpacing)
                            )
                        }
                    }
                )
                SageSliderControl(
                    label = "Enemy Column X",
                    value = localColX,
                    valueRange = 0.02f..0.98f,
                    valueLabel = "${"%.3f".format(localColX)}",
                    accentColor = p.pastelYellow,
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

        // Appearance card
        item(key = "appearance") {
            SageCard {
                SageSectionHeader(
                    title = "Appearance",
                    subtitle = "Choose calm light or dark sage"
                )
                Spacer(Modifier.height(10.dp))
                SageSegmentedToggle(
                    options = listOf(
                        AppThemeMode.SAGE_LIGHT to "Soft Sage",
                        AppThemeMode.SAGE_DARK to "Dark Sage"
                    ),
                    selected = profile.appThemeMode,
                    onSelect = { mode ->
                        scope.launch { container.preferencesRepository.setAppThemeMode(mode) }
                    },
                    modifier = Modifier.background(p.surfaceSubtle, PillShape)
                )
            }
        }

        // Database card
        item(key = "database") {
            SageCard {
                SageSectionHeader(
                    title = "Database",
                    subtitle = "${db?.heroes?.size ?: 0} heroes · ${db?.items?.size ?: 0} items · Updated ${db?.updatedAt?.take(10) ?: "—"}"
                )
                refreshStatus?.let { msg ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = msg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (msg.startsWith("Error")) p.errText else p.okText
                    )
                }
                Spacer(Modifier.height(12.dp))
                SageActionButton(
                    label = if (isRefreshing) "Refreshing..." else "Refresh Live Data",
                    primary = false,
                    enabled = !isRefreshing,
                    onClick = {
                        isRefreshing = true
                        refreshStatus = "Fetching latest data..."
                        scope.launch {
                            val res = container.mlbbRepository.refreshFromRemote()
                            refreshStatus = res.fold(
                                onSuccess = { "Updated: ${it.heroes.size} heroes, ${it.items.size} items" },
                                onFailure = { "Error: ${it.localizedMessage}" }
                            )
                            isRefreshing = false
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(p.surfaceSubtle, PillShape)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Data from MLBB Meta Analyser, MLBBDex & Rone Arena API. Game data © Moonton.",
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = p.inkMuted
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    status: String,
    dotColor: androidx.compose.ui.graphics.Color,
    actionLabel: String?,
    onAction: (() -> Unit)?
) {
    val p = SageTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            SageStatusDot(color = dotColor, size = 8.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = p.ink)
                Text(status, fontSize = 11.5.sp, color = p.inkMuted)
            }
        }
        if (actionLabel != null && onAction != null) {
            Box(
                modifier = Modifier
                    .clip(PillShape)
                    .background(p.ink)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(actionLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = p.onInk)
            }
        }
    }
}
