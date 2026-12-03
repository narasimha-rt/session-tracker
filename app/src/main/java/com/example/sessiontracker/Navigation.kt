package com.example.sessiontracker

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.sessiontracker.ui.DashboardScreen
import com.example.sessiontracker.ui.SessionViewModel

@Composable
fun MainNavigation() {
  val backStack = rememberNavBackStack(Main)

  NavDisplay(
    backStack = backStack,
    onBack = { backStack.removeLastOrNull() },
    entryProvider =
      entryProvider {
        entry<Main> {
          val viewModel: SessionViewModel = viewModel()
          DashboardScreen(
              viewModel = viewModel,
              onAddPackageClick = { /* TODO */ },
              onPackageClick = { /* TODO */ }
          )
        }
      },
  )
}
