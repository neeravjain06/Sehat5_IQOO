package com.team1032.sehat5.ui

import androidx.navigation.NavHostController

/**
 * Back from [from], once. A second tap on Back during the closing animation used to pop the next screen
 * too, and from a top-level screen that left nothing at all on display. Returns whether it moved.
 */
fun NavHostController.back(from: String): Boolean =
    currentDestination?.route == from && previousBackStackEntry != null && popBackStack()

/** Opens [route]; a double tap opens it once. */
fun NavHostController.go(route: String) = navigate(route) { launchSingleTop = true }
