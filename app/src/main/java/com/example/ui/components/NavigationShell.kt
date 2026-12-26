package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Formatters
import com.example.ui.navigation.AppDestination
import com.example.ui.navigation.NavSection
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.chocoColors
import kotlinx.coroutines.launch

@Composable
fun ChocoNavigationShell(
    currentDestination: AppDestination,
    snackbarHostState: SnackbarHostState,
    onNavigate: (AppDestination) -> Unit,
    content: @Composable (isWide: Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 840.dp

        if (isWide) {
            Row(modifier = Modifier.fillMaxSize()) {
                ChocoSidebarContent(
                    currentDestination = currentDestination,
                    onSelect = onNavigate,
                    modifier = Modifier
                        .width(240.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .windowInsetsPadding(WindowInsets.navigationBars),
                )
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.statusBars,
                    modifier = Modifier.weight(1f),
                    topBar = {
                        ChocoTopHeader(
                            destination = currentDestination,
                            showMenuButton = false,
                            onOpenDrawer = {},
                            onNavigate = onNavigate,
                        )
                    },
                ) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        content(true)
                    }
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        drawerShape = MaterialTheme.shapes.small,
                        modifier = Modifier.width(280.dp),
                    ) {
                        ChocoSidebarContent(
                            currentDestination = currentDestination,
                            onSelect = { dest ->
                                onNavigate(dest)
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .windowInsetsPadding(WindowInsets.navigationBars),
                        )
                    }
                },
            ) {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.statusBars,
                    topBar = {
                        ChocoTopHeader(
                            destination = currentDestination,
                            showMenuButton = true,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                            onNavigate = onNavigate,
                        )
                    },
                    bottomBar = {
                        ChocoCompactBottomBar(
                            currentDestination = currentDestination,
                            onNavigate = onNavigate,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                        )
                    },
                ) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                    ) {
                        content(false)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChocoSidebarContent(
    currentDestination: AppDestination,
    onSelect: (AppDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val grouped = NavSection.entries.map { section ->
        section to AppDestination.entries.filter { it.section == section }
    }

    Column(
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Brand Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(AppDestination.RESUMEN) }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ChocoBrandLogo()
                Column {
                    Text(
                        text = "CHOCOTIENDA",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Obrador y tienda",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Grouped Navigation Sections
            grouped.forEach { (section, destinations) ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = section.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                    destinations.forEach { dest ->
                        val active = dest == currentDestination
                        val itemBg by animateColorAsState(
                            targetValue = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                            animationSpec = tween(200),
                            label = "nav_bg",
                        )
                        val iconTint by animateColorAsState(
                            targetValue = if (active) MaterialTheme.chocoColors.accentBright else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = tween(200),
                            label = "nav_icon",
                        )
                        val textColor by animateColorAsState(
                            targetValue = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            animationSpec = tween(200),
                            label = "nav_text",
                        )
                        Surface(
                            color = itemBg,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { onSelect(dest) }
                                .testTag("nav_${dest.route}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = if (active) dest.iconFilled else dest.iconOutlined,
                                    contentDescription = dest.label,
                                    tint = iconTint,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = dest.label,
                                    style = if (active) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodySmall,
                                    color = textColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        LocalStatusFooter()
    }
}

@Composable
private fun ChocoTopHeader(
    destination: AppDestination,
    showMenuButton: Boolean,
    onOpenDrawer: () -> Unit,
    onNavigate: (AppDestination) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.dp, Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (showMenuButton) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        ) {
                            IconButton(
                                onClick = onOpenDrawer,
                                modifier = Modifier.testTag("open_menu_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Menu,
                                    contentDescription = "Abrir navegación",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = destination.headerKicker,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = destination.headerTitle,
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (!showMenuButton) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = Formatters.formatHeaderDate(System.currentTimeMillis()),
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        AtelierSecondaryButton(
                            text = "Producción",
                            onClick = { onNavigate(AppDestination.PRODUCCION_LOTES) },
                            testTag = "header_production_button",
                        )
                        CaramelPrimaryButton(
                            text = "Ventas y caja",
                            onClick = { onNavigate(AppDestination.VENTAS_CAJA) },
                            testTag = "header_sales_button",
                        )
                    }
                } else {
                    Text(
                        text = Formatters.formatHeaderDate(System.currentTimeMillis()),
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun ChocoCompactBottomBar(
    currentDestination: AppDestination,
    onNavigate: (AppDestination) -> Unit,
    onOpenDrawer: () -> Unit,
) {
    val primaryItems = listOf(
        AppDestination.RESUMEN,
        AppDestination.MATERIAS_PRIMAS,
        AppDestination.PRODUCCION_LOTES,
        AppDestination.VENTAS_CAJA,
    )
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets.navigationBars,
        ) {
            primaryItems.forEach { dest ->
                val selected = dest == currentDestination
                NavigationBarItem(
                    selected = selected,
                    onClick = { onNavigate(dest) },
                    icon = {
                        Icon(
                            imageVector = if (selected) dest.iconFilled else dest.iconOutlined,
                            contentDescription = dest.shortLabel,
                        )
                    },
                    label = {
                        Text(
                            text = dest.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.secondary,
                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.testTag("bottom_nav_${dest.route}"),
                )
            }
            val isMoreSelected = currentDestination !in primaryItems
            NavigationBarItem(
                selected = isMoreSelected,
                onClick = onOpenDrawer,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = "Más módulos",
                    )
                },
                label = {
                    Text(
                        text = "Más",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.secondary,
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.testTag("bottom_nav_more"),
            )
        }
    }
}
