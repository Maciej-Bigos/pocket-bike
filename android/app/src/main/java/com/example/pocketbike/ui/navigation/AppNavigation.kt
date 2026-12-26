package com.example.pocketbike.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.pocketbike.ui.addbike.AddBikeScreen
import com.example.pocketbike.ui.addinvoice.AddInvoiceScreen
import com.example.pocketbike.ui.addinvoice.AddInvoiceViewModel
import com.example.pocketbike.ui.addrepair.AddRepairScreen
import com.example.pocketbike.ui.addrepair.AddRepairViewModel
import com.example.pocketbike.ui.bikedetails.BikeDetailsScreen
import com.example.pocketbike.ui.bikedetails.BikeDetailsViewModel
import com.example.pocketbike.ui.garage.GarageScreen
import com.example.pocketbike.ui.garage.GarageViewModel
import com.example.pocketbike.ui.invoices.InvoicesScreen
import com.example.pocketbike.ui.invoices.InvoicesViewModel
import com.example.pocketbike.ui.theme.BackgroundDark

private const val KEY_REFRESH_GARAGE = "refresh_garage"
private const val KEY_REFRESH_REPAIRS = "refresh_repairs"
private const val KEY_REFRESH_INVOICES = "refresh_invoices"

object Routes {
    const val GARAGE = "garage"
    const val ADD_BIKE = "add_bike"
    const val BIKE_DETAILS = "bike_details/{bikeId}"
    const val ADD_REPAIR = "add_repair/{bikeId}"
    const val INVOICES = "invoices/{bikeId}"
    const val ADD_INVOICE = "add_invoice/{bikeId}"

    fun bikeDetails(bikeId: String): String = "bike_details/$bikeId"
    fun addRepair(bikeId: String): String = "add_repair/$bikeId"
    fun invoices(bikeId: String): String = "invoices/$bikeId"
    fun addInvoice(bikeId: String): String = "add_invoice/$bikeId"
}

@Composable
fun AppNavigation() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.GARAGE,
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        composable(Routes.GARAGE) { backStackEntry ->
            val garageViewModel: GarageViewModel = viewModel(backStackEntry)
            val shouldRefresh by backStackEntry.savedStateHandle
                .getStateFlow(KEY_REFRESH_GARAGE, false)
                .collectAsState()

            LaunchedEffect(shouldRefresh) {
                if (shouldRefresh) {
                    backStackEntry.savedStateHandle[KEY_REFRESH_GARAGE] = false
                    garageViewModel.loadGarage()
                }
            }

            GarageScreen(
                onBikeClick = { bikeId ->
                    if (bikeId.isNotBlank()) {
                        navController.navigate(Routes.bikeDetails(bikeId))
                    }
                },
                onAddBikeClick = {
                    navController.navigate(Routes.ADD_BIKE)
                },
                viewModel = garageViewModel
            )
        }

        composable(Routes.ADD_BIKE) {
            AddBikeScreen(
                onBackClick = {
                    navController.popBackStack()
                },
                onBikeAdded = {
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(KEY_REFRESH_GARAGE, true)
                    navController.popBackStack()
                }
            )
        }

        composable(
            route = Routes.BIKE_DETAILS,
            arguments = listOf(navArgument("bikeId") { type = NavType.StringType })
        ) { backStackEntry ->
            val bikeId = backStackEntry.arguments?.getString("bikeId").orEmpty()
            val detailsViewModel: BikeDetailsViewModel = viewModel(
                viewModelStoreOwner = backStackEntry,
                factory = BikeDetailsViewModel.factory(bikeId)
            )
            val shouldRefreshRepairs by backStackEntry.savedStateHandle
                .getStateFlow(KEY_REFRESH_REPAIRS, false)
                .collectAsState()

            LaunchedEffect(shouldRefreshRepairs) {
                if (shouldRefreshRepairs) {
                    backStackEntry.savedStateHandle[KEY_REFRESH_REPAIRS] = false
                    detailsViewModel.loadRepairs()
                }
            }

            BikeDetailsScreen(
                onBackClick = {
                    navController.popBackStack()
                },
                onInvoicesClick = {
                    if (bikeId.isNotBlank()) {
                        navController.navigate(Routes.invoices(bikeId))
                    }
                },
                onAddRepairClick = {
                    if (bikeId.isNotBlank()) {
                        navController.navigate(Routes.addRepair(bikeId))
                    }
                },
                onBikeDeleted = {
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(KEY_REFRESH_GARAGE, true)
                    navController.popBackStack()
                },
                viewModel = detailsViewModel
            )
        }

        composable(
            route = Routes.ADD_REPAIR,
            arguments = listOf(navArgument("bikeId") { type = NavType.StringType })
        ) { backStackEntry ->
            val bikeId = backStackEntry.arguments?.getString("bikeId").orEmpty()
            val addRepairViewModel: AddRepairViewModel = viewModel(
                viewModelStoreOwner = backStackEntry,
                factory = AddRepairViewModel.factory(bikeId)
            )

            AddRepairScreen(
                onBackClick = {
                    navController.popBackStack()
                },
                onRepairAdded = {
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(KEY_REFRESH_REPAIRS, true)
                    navController.popBackStack()
                },
                viewModel = addRepairViewModel
            )
        }

        composable(
            route = Routes.INVOICES,
            arguments = listOf(navArgument("bikeId") { type = NavType.StringType })
        ) { backStackEntry ->
            val bikeId = backStackEntry.arguments?.getString("bikeId").orEmpty()
            val invoicesViewModel: InvoicesViewModel = viewModel(
                viewModelStoreOwner = backStackEntry,
                factory = InvoicesViewModel.factory(bikeId)
            )
            val shouldRefreshInvoices by backStackEntry.savedStateHandle
                .getStateFlow(KEY_REFRESH_INVOICES, false)
                .collectAsState()

            LaunchedEffect(shouldRefreshInvoices) {
                if (shouldRefreshInvoices) {
                    backStackEntry.savedStateHandle[KEY_REFRESH_INVOICES] = false
                    invoicesViewModel.loadInvoices()
                }
            }

            InvoicesScreen(
                onBackClick = {
                    navController.popBackStack()
                },
                onAddInvoiceClick = {
                    if (bikeId.isNotBlank()) {
                        navController.navigate(Routes.addInvoice(bikeId))
                    }
                },
                viewModel = invoicesViewModel
            )
        }

        composable(
            route = Routes.ADD_INVOICE,
            arguments = listOf(navArgument("bikeId") { type = NavType.StringType })
        ) { backStackEntry ->
            val bikeId = backStackEntry.arguments?.getString("bikeId").orEmpty()
            val addInvoiceViewModel: AddInvoiceViewModel = viewModel(
                viewModelStoreOwner = backStackEntry,
                factory = AddInvoiceViewModel.factory(bikeId)
            )

            AddInvoiceScreen(
                onBackClick = {
                    navController.popBackStack()
                },
                onInvoiceAdded = {
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(KEY_REFRESH_INVOICES, true)
                    navController.popBackStack()
                },
                viewModel = addInvoiceViewModel
            )
        }
    }
}
