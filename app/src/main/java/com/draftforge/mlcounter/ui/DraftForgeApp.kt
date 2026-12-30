package com.draftforge.mlcounter.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.draftforge.mlcounter.AppContainer
import com.draftforge.mlcounter.ui.draft.DraftScreen
import com.draftforge.mlcounter.ui.draft.DraftViewModel
import com.draftforge.mlcounter.ui.items.ItemsScreen
import com.draftforge.mlcounter.ui.mastery.MasteryScreen
import com.draftforge.mlcounter.ui.overlay.OverlayScreen
import com.draftforge.mlcounter.ui.theme.TacticalColors

private enum class Dest(val route: String, val label: String, val icon: ImageVector) {
    DRAFT("draft", "Draft", Icons.Default.Shield),
    ITEMS("items", "Items", Icons.Default.Build),
    MASTERY("mastery", "Mastery", Icons.Default.Star),
    OVERLAY("overlay", "Overlay", Icons.Default.Layers)
}

@Composable
fun DraftForgeApp(
    container: AppContainer,
    onRequestStartOverlay: () -> Unit
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: Dest.DRAFT.route

    LaunchedEffect(Unit) {
        container.mlbbRepository.loadInitial()
    }

    val draftViewModel: DraftViewModel = viewModel(
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DraftViewModel(container) as T
            }
        }
    )

    Scaffold(
        containerColor = TacticalColors.Background,
        bottomBar = {
            NavigationBar(containerColor = TacticalColors.Surface) {
                Dest.entries.forEach { dest ->
                    NavigationBarItem(
                        selected = currentRoute == dest.route,
                        onClick = {
                            navController.navigate(dest.route) {
                                popUpTo(Dest.DRAFT.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                        label = { Text(dest.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = TacticalColors.Cyan,
                            selectedTextColor = TacticalColors.Cyan,
                            unselectedIconColor = TacticalColors.TextMuted,
                            unselectedTextColor = TacticalColors.TextMuted,
                            indicatorColor = TacticalColors.CyanDim.copy(alpha = 0.35f)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            NavHost(navController = navController, startDestination = Dest.DRAFT.route) {
                composable(Dest.DRAFT.route) {
                    DraftScreen(
                        viewModel = draftViewModel,
                        onLaunchOverlay = onRequestStartOverlay
                    )
                }
                composable(Dest.ITEMS.route) {
                    ItemsScreen(container = container)
                }
                composable(Dest.MASTERY.route) {
                    MasteryScreen(container = container)
                }
                composable(Dest.OVERLAY.route) {
                    OverlayScreen(
                        container = container,
                        onRequestStartOverlay = onRequestStartOverlay
                    )
                }
            }
        }
    }
}
