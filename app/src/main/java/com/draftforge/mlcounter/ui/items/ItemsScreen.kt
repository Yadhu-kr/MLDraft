package com.draftforge.mlcounter.ui.items

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.draftforge.mlcounter.AppContainer
import com.draftforge.mlcounter.data.model.Item
import com.draftforge.mlcounter.domain.CounterItemEngine
import com.draftforge.mlcounter.ui.components.ItemAvatar
import com.draftforge.mlcounter.ui.components.PillShape
import com.draftforge.mlcounter.ui.components.SageCard
import com.draftforge.mlcounter.ui.components.SageFilterPills
import com.draftforge.mlcounter.ui.components.SagePillSearchBar
import com.draftforge.mlcounter.ui.components.SageSectionHeader
import com.draftforge.mlcounter.ui.theme.SageTheme

private val ITEM_CATEGORIES = listOf(
    "All" to "All",
    "Counter" to "Counter",
    "Attack" to "Attack",
    "Magic" to "Magic",
    "Defense" to "Defense",
    "Movement" to "Movement"
)

@Composable
fun ItemsScreen(
    container: AppContainer,
    listState: LazyListState,
    query: String,
    selectedCategory: String,
    lastFilterKeyRef: MutableList<String>,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit
) {
    val p = SageTheme.palette
    val db by container.mlbbRepository.database.collectAsState()
    val allItems = db?.items.orEmpty()

    val items = remember(allItems, query, selectedCategory) {
        val q = query.trim()
        allItems.filter { item ->
            val catOk = when (selectedCategory) {
                "All" -> true
                "Counter" -> item.countersThreats.isNotEmpty()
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

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "controls", contentType = "controls") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SagePillSearchBar(
                    query = query,
                    onQueryChange = onQueryChange,
                    placeholder = "Search items, stats, or threats..."
                )
                SageFilterPills(
                    options = ITEM_CATEGORIES,
                    selectedKeys = setOf(selectedCategory),
                    onToggle = onCategoryChange
                )
                SageSectionHeader(
                    title = "Equipment",
                    subtitle = if (hasFilters) "${items.size} of ${allItems.size} items" else "${allItems.size} items",
                    actionLabel = if (hasFilters) "Clear" else null,
                    onAction = if (hasFilters) {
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
                SageCard {
                    Text(
                        text = "No items match \"$query\" in $selectedCategory.",
                        fontSize = 13.sp,
                        color = p.inkMuted
                    )
                }
            }
        } else {
            items(
                items = items,
                key = { it.slug },
                contentType = { "db_item" }
            ) { item ->
                ItemCatalogCard(item)
            }
        }
    }
}

@Composable
private fun ItemCatalogCard(item: Item) {
    val p = SageTheme.palette
    val vsLine = remember(item.countersThreats) {
        if (item.countersThreats.isEmpty()) ""
        else "Counters: " + item.countersThreats.joinToString(", ") {
            CounterItemEngine.threatLabel(it)
        }
    }

    SageCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            ItemAvatar(item = item, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = p.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${item.price}g",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = p.warnText
                    )
                }
                Text(
                    text = "${item.category} · ${item.summary}",
                    fontSize = 11.5.sp,
                    color = p.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.bonus.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = item.bonus,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = p.okText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (item.passive.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = item.passive,
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        color = p.inkMuted,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (item.active.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "Active: ${item.active}",
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        color = p.blueText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (vsLine.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(PillShape)
                            .background(p.pastelYellow.copy(alpha = 0.28f))
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = vsLine,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.warnText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
