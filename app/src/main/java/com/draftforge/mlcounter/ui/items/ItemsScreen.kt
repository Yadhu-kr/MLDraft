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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.draftforge.mlcounter.ui.components.MatrixScrollGridContainer
import com.draftforge.mlcounter.ui.components.MatrixSearchInput
import com.draftforge.mlcounter.ui.components.MatrixSectionLabel
import com.draftforge.mlcounter.ui.theme.TuiTheme

private val ITEM_CATEGORIES = listOf(
    "All" to "ALL",
    "Counter" to "COUNTER",
    "Attack" to "ATTACK",
    "Magic" to "MAGIC",
    "Defense" to "DEFENSE",
    "Movement" to "MOVEMENT"
)

@Composable
fun ItemsScreen(
    container: AppContainer,
    listState: LazyListState,
    gridOffsetY: MutableFloatState,
    query: String,
    selectedCategory: String,
    lastFilterKeyRef: MutableList<String>,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit
) {
    val p = TuiTheme.palette
    val db by container.mlbbRepository.database.collectAsState()
    val allItems = db?.items.orEmpty()

    val items = remember(allItems, query, selectedCategory) {
        val q = query.trim()
        allItems.filter { item ->
            val catOk = when (selectedCategory) {
                "All" -> true
                "Counter" -> item.countersThreats.isNotEmpty()
                // Hybrid items ("Attack & Magic", "Attack, Magic & Defense") match via contains().
                else -> item.category.contains(selectedCategory, ignoreCase = true)
            }
            val qOk = q.isEmpty() ||
                item.name.contains(q, true) ||
                item.summary.contains(q, true) ||
                item.bonus.contains(q, true) ||
                item.passive.contains(q, true) ||
                item.active.contains(q, true) ||
                item.counterTip.contains(q, true) ||
                item.countersThreats.any { CounterItemEngine.threatLabel(it).contains(q, true) }
            catOk && qOk
        }
    }

    val filterKey = "$query|$selectedCategory"
    LaunchedEffect(filterKey) {
        if (lastFilterKeyRef.firstOrNull() != filterKey) {
            lastFilterKeyRef[0] = filterKey
            if (listState.firstVisibleItemIndex > 0) {
                listState.scrollToItem(0)
            }
        }
    }

    val hasFilters = query.isNotBlank() || selectedCategory != "All"

    MatrixScrollGridContainer(gridOffsetY = gridOffsetY) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
        ) {
            item(key = "controls", contentType = "controls") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MatrixSearchInput(
                        query = query,
                        onQueryChange = onQueryChange,
                        placeholder = "SEARCH ITEMS, STATS, OR THREATS..."
                    )
                    MatrixFilterRow(
                        options = ITEM_CATEGORIES,
                        selectedKeys = setOf(selectedCategory),
                        onToggle = onCategoryChange
                    )
                    MatrixSectionLabel(
                        text = "EQUIPMENT CATALOG",
                        trailing = if (hasFilters) "${items.size} / ${allItems.size} · CLEAR" else "${allItems.size}",
                        trailingColor = if (hasFilters) p.warn else p.ink,
                        onTrailingClick = if (hasFilters) {
                            {
                                onQueryChange("")
                                onCategoryChange("All")
                            }
                        } else null
                    )
                }
            }

            if (items.isEmpty()) {
                item(key = "empty_items", contentType = "empty") {
                    Text(
                        text = "No items match \"$query\" in $selectedCategory.",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = p.inkMuted,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                }
            } else {
                items(
                    items = items,
                    key = { it.slug },
                    contentType = { "db_item" }
                ) { item ->
                    ItemCatalogRow(item)
                }
            }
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
