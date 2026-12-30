package com.draftforge.mlcounter.ui.items

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.draftforge.mlcounter.AppContainer
import com.draftforge.mlcounter.data.model.Item
import com.draftforge.mlcounter.domain.CounterItemEngine
import com.draftforge.mlcounter.ui.components.ItemAvatar
import com.draftforge.mlcounter.ui.components.TagChip
import com.draftforge.mlcounter.ui.theme.TacticalColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemsScreen(container: AppContainer) {
    val db by container.mlbbRepository.database.collectAsState()
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    val categories = listOf("All", "Attack", "Magic", "Defense", "Movement", "Jungling", "Roaming")
    val items = remember(db, query, selectedCategory) {
        db?.items.orEmpty().filter { item ->
            val catOk = selectedCategory == "All" || item.category.equals(selectedCategory, true)
            val q = query.trim()
            val qOk = q.isEmpty() ||
                item.name.contains(q, true) ||
                item.summary.contains(q, true) ||
                item.passive.contains(q, true)
            catOk && qOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TacticalColors.Background)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = "Item Database",
            color = TacticalColors.TextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = "${items.size} items · counter-tagged equipment",
            color = TacticalColors.TextSecondary,
            fontSize = 11.5.sp
        )

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search items or passives...", color = TacticalColors.TextMuted) },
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
            items(categories) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TacticalColors.CyanDim,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        LazyColumn(
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(items, key = { it.slug }) { item ->
                ItemDetailCard(item)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemDetailCard(item: Item) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(TacticalColors.Card)
            .border(
                1.dp,
                if (item.countersThreats.isNotEmpty()) TacticalColors.Cyan.copy(alpha = 0.4f) else TacticalColors.Border,
                RoundedCornerShape(14.dp)
            )
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ItemAvatar(item = item, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    color = TacticalColors.TextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${item.category} · ${item.summary}",
                    color = TacticalColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
            Text(
                text = "${item.price}g",
                color = TacticalColors.Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (item.bonus.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(item.bonus, color = TacticalColors.Emerald, fontSize = 11.sp)
        }
        if (item.passive.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(item.passive, color = TacticalColors.TextSecondary, fontSize = 11.sp, lineHeight = 15.sp)
        }
        if (item.active.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text("Active: ${item.active}", color = TacticalColors.Cyan, fontSize = 11.sp, lineHeight = 15.sp)
        }

        if (item.countersThreats.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                item.countersThreats.forEach { tag ->
                    TagChip(
                        text = "Vs ${CounterItemEngine.threatLabel(tag)}",
                        bg = TacticalColors.GoldDim,
                        fg = TacticalColors.Gold
                    )
                }
            }
        }
    }
}
