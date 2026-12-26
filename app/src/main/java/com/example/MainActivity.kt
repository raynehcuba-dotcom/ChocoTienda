package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ChocoTiendaDatabase
import com.example.data.ChocoTiendaRepository
import com.example.ui.components.ChocoNavigationShell
import com.example.ui.navigation.AppDestination
import com.example.ui.navigation.ChocoTiendaViewModel
import com.example.ui.navigation.UiEvent
import com.example.ui.screens.ConsumosGastosScreen
import com.example.ui.screens.DatosAuditoriaScreen
import com.example.ui.screens.MateriasPrimasScreen
import com.example.ui.screens.ProduccionLotesScreen
import com.example.ui.screens.ProductosTerminadosScreen
import com.example.ui.screens.ProveedoresComprasScreen
import com.example.ui.screens.RecetasCostosScreen
import com.example.ui.screens.ResumenScreen
import com.example.ui.screens.VentasCajaScreen
import com.example.ui.theme.ChocoTiendaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = ChocoTiendaDatabase.getInstance(applicationContext)
        val repository = ChocoTiendaRepository(applicationContext, db)

        setContent {
            ChocoTiendaTheme {
                ChocoTiendaRoot(repository = repository)
            }
        }
    }
}

@Composable
fun ChocoTiendaRoot(repository: ChocoTiendaRepository) {
    val vm: ChocoTiendaViewModel = viewModel(factory = ChocoTiendaViewModel.Factory(repository))
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    BackHandler(enabled = state.currentDestination != AppDestination.RESUMEN) {
        vm.navigateBack()
    }

    LaunchedEffect(vm) {
        vm.events.collect { event ->
            when (event) {
                is UiEvent.Snackbar -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.ShareIntent -> {
                    runCatching {
                        context.startActivity(Intent.createChooser(event.intent, "Compartir"))
                    }
                }
                is UiEvent.RestartApp -> {
                    val activity = context as? ComponentActivity
                    val restartIntent = Intent(context, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    }
                    context.startActivity(restartIntent)
                    activity?.finish()
                }
            }
        }
    }

    ChocoNavigationShell(
        currentDestination = state.currentDestination,
        snackbarHostState = snackbarHostState,
        onNavigate = vm::navigateTo,
    ) { isWide ->
        AnimatedContent(
            targetState = state.currentDestination,
            transitionSpec = {
                (fadeIn(animationSpec = tween(220)) +
                    slideInVertically(animationSpec = tween(220)) { height -> height / 36 })
                    .togetherWith(fadeOut(animationSpec = tween(140)))
            },
            label = "destination_transition",
        ) { destination ->
            when (destination) {
                AppDestination.RESUMEN -> ResumenScreen(
                    state = state,
                    isWide = isWide,
                    onSelectPeriod = vm::selectPeriod,
                    onNavigate = vm::navigateTo,
                )

                AppDestination.MATERIAS_PRIMAS -> MateriasPrimasScreen(
                    state = state,
                    isWide = isWide,
                    onAddMaterial = vm::addRawMaterial,
                    onUpdateMaterial = vm::updateRawMaterial,
                )

                AppDestination.PROVEEDORES_COMPRAS -> ProveedoresComprasScreen(
                    state = state,
                    isWide = isWide,
                    onAddSupplier = vm::addSupplier,
                    onRegisterPurchase = vm::registerPurchase,
                )

                AppDestination.RECETAS_COSTOS -> RecetasCostosScreen(
                    state = state,
                    isWide = isWide,
                    onSaveRecipe = vm::saveRecipe,
                    onApplyRecipePrice = vm::applyRecipePrice,
                )

                AppDestination.PRODUCCION_LOTES -> ProduccionLotesScreen(
                    state = state,
                    isWide = isWide,
                    onConfirmProduction = vm::registerProductionBatch,
                    onCancelBatch = vm::cancelBatch,
                )

                AppDestination.PRODUCTOS_TERMINADOS -> ProductosTerminadosScreen(
                    state = state,
                    isWide = isWide,
                    onUpdateProduct = vm::updateFinishedProduct,
                    onSaveProductPhoto = vm::saveProductPhoto,
                    onClearProductPhoto = vm::clearProductPhoto,
                )

                AppDestination.CONSUMOS_GASTOS -> ConsumosGastosScreen(
                    state = state,
                    isWide = isWide,
                    onRegisterConsumption = vm::registerConsumption,
                    onCancelConsumption = vm::cancelConsumption,
                )

                AppDestination.VENTAS_CAJA -> VentasCajaScreen(
                    state = state,
                    isWide = isWide,
                    onRegisterSale = vm::registerSale,
                    onCancelSale = vm::cancelSale,
                    onShareCashClose = vm::shareDailyCashClose,
                )

                AppDestination.DATOS_AUDITORIA -> DatosAuditoriaScreen(
                    state = state,
                    isWide = isWide,
                    onCreateBackup = vm::createBackupNow,
                    onShareBackup = vm::shareBackup,
                    onRestoreLocalBackup = vm::restoreLocalBackup,
                    onRestoreExternalBackup = vm::restoreExternalBackup,
                    onExportCsv = vm::exportCsv,
                    onImportCsv = vm::importCsv,
                    onSaveSettings = vm::saveSettings,
                    onClearAllData = vm::clearAllData,
                    onLoadDemoData = vm::loadDemoData,
                )
            }
        }
    }
}
