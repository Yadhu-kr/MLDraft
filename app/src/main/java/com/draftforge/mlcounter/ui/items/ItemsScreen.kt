package com.draftforge.mlcounter.ui.items

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.draftforge.mlcounter.AppContainer
import com.draftforge.mlcounter.data.model.Item
import com.draftforge.mlcounter.domain.CounterItemEngine
import com.draftforge.mlcounter.ui.components.ItemAvatar
import com.draftforge.mlcounter.ui.components.MatrixFilterRow
import com.draftforge.mlcounter.ui.components.MatrixSearchInput
import com.draftforge.mlcounter.ui.components.MatrixSectionLabel
import com.draftforge.mlcounter.ui.theme.TuiTheme

private val ITEM_CATEGORIES = listOf(
    "All" to "ALL",
    "Attack" to "ATTACK",
    "Magic" to "MAGIC",
    "Defense" to "DEFENSE",
    "Movement" to "MOVEMENT",
    "Jungling" to "JUNGLING",
    "Roaming" to "ROAMING"
)

@Composable
fun ItemsScreen(container: AppContainer) {
    val p = TuiTheme.palette
    val db by container.mlbbRepository.database.collectAsState()
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    val items = remember(db, query, selectedCategory) {
        val q = query.trim()
        db?.items.orEmpty().filter { item ->
            val catOk = selectedCategory == "All" || item.category.equals(selectedCategory, true)
            val qOk = q.isEmpty() ||
                item.name.contains(q, true) ||
                item.summary.contains(q, true) ||
                item.passive.contains(q, true)
            catOk && qOk
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
    ) {
        item(key = "controls", contentType = "controls") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MatrixSearchInput(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "SEARCH ITEMS OR PASSIVES..."
                )
                MatrixFilterRow(
                    options = ITEM_CATEGORIES,
                    selectedKeys = setOf(selectedCategory),
                    onToggle = { selectedCategory = it }
                )
                MatrixSectionLabel(
                    text = "EQUIPMENT CATALOG",
                    trailing = "${items.size}"
                )
            }
        }

        items(
            items = items,
            key = { it.slug },
            contentType = { "db_item" }
        ) { item ->
            ItemCatalogRow(item)
        }
    }
}

@Composable
private fun ItemCatalogRow(item: Item) {
    val p = TuiTheme.palette
    val vsLine = remember(item.countersThreats) {
        if (item.countersThreats.isEmpty()) ""
        else "VS: " + item.countersThreats.joinToString(" · ") {
            CounterItemEngine.threatLabel(it).uppercase()
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.Top
        ) {
            ItemAvatar(item = item, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.name.uppercase(),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        color = p.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${item.price}G",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = p.warn
                    )
                }
                Text(
                    text = "${item.category.uppercase()} · ${item.summary}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.5.sp,
                    color = p.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.bonus.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.bonus,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        color = p.ok,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (item.passive.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.passive,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        color = p.inkMuted,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (item.active.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "ACTIVE: ${item.active}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        color = p.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (vsLine.isNotEmpty()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = vsLine,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = p.warn,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = p.border)
    }
}
