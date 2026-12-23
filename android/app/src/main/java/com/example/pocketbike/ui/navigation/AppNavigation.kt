package com.example.pocketbike.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.pocketbike.ui.garage.GarageScreen
import com.example.pocketbike.ui.theme.BackgroundDark
import com.example.pocketbike.ui.theme.OffWhite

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
        composable(Routes.GARAGE) {
            GarageScreen(
                onBikeClick = { bikeId ->
                    if (bikeId.isNotBlank()) {
                        navController.navigate(Routes.bikeDetails(bikeId))
                    }
                },
                onAddBikeClick = {
                    navController.navigate(Routes.ADD_BIKE)
                }
            )
        }

        composable(Routes.ADD_BIKE) {
            ScreenPlaceholder(title = "DODAJ ROWER")
        }

        composable(
            route = Routes.BIKE_DETAILS,
            arguments = listOf(navArgument("bikeId") { type = NavType.StringType })
        ) {
            ScreenPlaceholder(title = "SZCZEGÓŁY ROWERU")
        }

        composable(
            route = Routes.ADD_REPAIR,
            arguments = listOf(navArgument("bikeId") { type = NavType.StringType })
        ) {
            ScreenPlaceholder(title = "DODAJ NAPRAWĘ")
        }

        composable(
            route = Routes.INVOICES,
            arguments = listOf(navArgument("bikeId") { type = NavType.StringType })
        ) {
            ScreenPlaceholder(title = "FAKTURY")
        }

        composable(
            route = Routes.ADD_INVOICE,
            arguments = listOf(navArgument("bikeId") { type = NavType.StringType })
        ) {
            ScreenPlaceholder(title = "DODAJ FAKTURĘ")
        }
    }
}

@Composable
private fun ScreenPlaceholder(title: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = OffWhite,
            fontWeight = FontWeight.Black,
            fontStyle = FontStyle.Italic
        )
    }
}
