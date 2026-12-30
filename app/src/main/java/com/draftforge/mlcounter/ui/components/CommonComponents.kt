package com.draftforge.mlcounter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.draftforge.mlcounter.data.model.Hero
import com.draftforge.mlcounter.data.model.Item
import com.draftforge.mlcounter.ui.theme.TacticalColors

@Composable
fun HeroAvatar(
    hero: Hero?,
    size: Dp = 44.dp,
    borderColor: Color = TacticalColors.Border,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(TacticalColors.CardElevated)
            .border(1.5.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (hero != null && hero.headUrl.isNotBlank()) {
            AsyncImage(
                model = hero.headUrl,
                contentDescription = hero.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
            )
        } else {
            Text(
                text = hero?.name?.take(2)?.uppercase() ?: "+",
                color = if (hero != null) TacticalColors.TextPrimary else TacticalColors.TextMuted,
                fontSize = (size.value * 0.30f).sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ItemAvatar(
    item: Item,
    size: Dp = 42.dp,
    modifier: Modifier = Modifier
) {
    val accent = when (item.category.lowercase()) {
        "attack" -> TacticalColors.Crimson
        "magic" -> TacticalColors.Cyan
        "defense" -> TacticalColors.Gold
        "movement" -> TacticalColors.Emerald
        "roaming" -> Color(0xFFA78BFA)
        "jungling" -> Color(0xFFFB923C)
        else -> TacticalColors.TextSecondary
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (item.iconUrl.isNotBlank()) {
            AsyncImage(
                model = item.iconUrl,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size - 4.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        } else {
            val initials = item.name.split(" ")
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.first().uppercase() }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = initials,
                    color = accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun TierBadge(tier: String, modifier: Modifier = Modifier) {
    val (bg, fg) = when (tier.uppercase()) {
        "S+", "S" -> TacticalColors.GoldDim to TacticalColors.Gold
        "A" -> TacticalColors.EmeraldDim to TacticalColors.Emerald
        "B" -> TacticalColors.CyanDim.copy(alpha = 0.45f) to TacticalColors.Cyan
        "C" -> TacticalColors.CardElevated to TacticalColors.TextSecondary
        else -> TacticalColors.CrimsonDim to TacticalColors.Crimson
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(bg)
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = tier,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeroPickerBottomSheet(
    title: String,
    heroes: List<Hero>,
    masteredIds: Set<Int>,
    disabledIds: Set<Int>,
    onSelect: (Hero) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf("ALL") }

    val roles = listOf("ALL", "Tank", "Fighter", "Assassin", "Marksman", "Mage", "Support")
    val filtered = remember(heroes, query, selectedRole) {
        heroes.filter { h ->
            val matchesRole = selectedRole == "ALL" || h.roles.any { it.equals(selectedRole, true) }
            val matchesQuery = query.isBlank() || h.name.contains(query.trim(), ignoreCase = true)
            matchesRole && matchesQuery
        }.sortedWith(compareByDescending<Hero> { it.id in masteredIds }.thenBy { it.name })
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = TacticalColors.Surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = TacticalColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TacticalColors.TextSecondary)
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search hero...", color = TacticalColors.TextMuted) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TacticalColors.TextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TacticalColors.Cyan,
                    unfocusedBorderColor = TacticalColors.Border,
                    focusedTextColor = TacticalColors.TextPrimary,
                    unfocusedTextColor = TacticalColors.TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(roles) { role ->
                    FilterChip(
                        selected = selectedRole == role,
                        onClick = { selectedRole = role },
                        label = { Text(if (role == "ALL") "All" else role, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TacticalColors.CyanDim,
                            selectedLabelColor = Color.White,
                            labelColor = TacticalColors.TextSecondary
                        )
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 72.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp)
            ) {
                items(filtered, key = { it.id }) { hero ->
                    val isDisabled = hero.id in disabledIds
                    val isMastered = hero.id in masteredIds
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isDisabled) TacticalColors.Background else TacticalColors.Card)
                            .border(
                                1.dp,
                                if (isMastered && !isDisabled) TacticalColors.Gold else TacticalColors.Border,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable(enabled = !isDisabled) { onSelect(hero) }
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                    ) {
                        Box {
                            HeroAvatar(
                                hero = hero,
                                size = 44.dp,
                                borderColor = if (isMastered) TacticalColors.Gold else TacticalColors.Border
                            )
                            if (isMastered) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "Mastered",
                                    tint = TacticalColors.Gold,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .align(Alignment.TopEnd)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = hero.name,
                            color = if (isDisabled) TacticalColors.TextMuted else TacticalColors.TextPrimary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatPill(label: String, value: String, valueColor: Color = TacticalColors.TextPrimary) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(TacticalColors.CardElevated)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = "$label ", color = TacticalColors.TextMuted, fontSize = 10.sp)
        Text(text = value, color = valueColor, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun TagChip(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text = text, color = fg, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
