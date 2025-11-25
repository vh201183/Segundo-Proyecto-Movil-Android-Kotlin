package com.example.composegrades.ui.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.composegrades.ui.screens.EventDetailScreen
import com.example.composegrades.ui.screens.EventDetailVM
import com.example.composegrades.ui.screens.EventsVM
import com.example.composegrades.ui.screens.HomeScreen
import com.example.composegrades.ui.screens.LoginScreen
import com.example.composegrades.ui.screens.LoginVM

sealed class Route(val route: String) {
    data object Login : Route("login")
    data object Home : Route("home")
    data object EventDetail : Route("eventDetail/{eventId}") {
        fun buildRoute(eventId: String) = "eventDetail/$eventId"
    }
}

@Composable
fun AppNav() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Route.Login.route
    ) {

        composable(Route.Login.route) {
            val vm: LoginVM = viewModel()
            LoginScreen(
                state = vm.state,
                onEmailChange = vm::onEmailChange,
                onPasswordChange = vm::onPasswordChange,
                onLoginEmail = {
                    vm.loginWithEmail(
                        onSuccess = { navController.navigate(Route.Home.route) },
                        onError = {}
                    )
                },
                onRegister = {
                    vm.registerWithEmail(
                        onSuccess = { navController.navigate(Route.Home.route) },
                        onError = {}
                    )
                },
                onLoginGoogle = { ok ->
                    if (ok) {
                        navController.navigate(Route.Home.route)
                    }
                }
            )
        }

        composable(Route.Home.route) {
            val vm: EventsVM = viewModel()
            HomeScreen(
                state = vm.state,
                userEmail = vm.userEmail,
                onAddClick = vm::startAdd,
                onEventClick = { event ->
                    if (event.id.isNotBlank()) {
                        navController.navigate(Route.EventDetail.buildRoute(event.id))
                    }
                },
                onEditClick = { vm.startEdit(it) },
                onDeleteClick = vm::deleteEvent,
                onSave = vm::saveCurrent,
                onFieldChange = vm::onCurrentChange,
                onLogout = {
                    vm.logout()
                    navController.navigate(Route.Login.route) {
                        popUpTo(Route.Login.route) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = Route.EventDetail.route,
            arguments = listOf(
                navArgument("eventId") { type = NavType.StringType }
            )
        ) {
            val vm: EventDetailVM = viewModel()
            EventDetailScreen(
                state = vm.state,
                onBack = { navController.popBackStack() },
                onToggleRsvp = vm::toggleRsvp,
                onCommentChange = vm::onCommentChange,
                onRatingChange = vm::onRatingChange,
                onSendComment = vm::sendComment
            )
        }
    }
}
