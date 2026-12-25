package com.example.spendly

import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.collectLatest

// The caller (MainActivity) owns theme + language. This function owns the data and the navigation.
@Composable
fun SpendlyApp(
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit
) {
    val backStack = rememberNavBackStack(DashboardKey)

    // The data lives in the ViewModel, so it survives rotation.
    val viewModel: ExpenseViewModel = viewModel()
    val state = viewModel.uiState
    val expenses = (state as? ExpenseUiState.Success)?.expenses.orEmpty()

    // Part 4: the chosen category stays after rotation.
    var filter by rememberSaveable { mutableStateOf(FILTER_ALL) }

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(viewModel, context) {
        viewModel.messages.collectLatest { message ->
            val result = snackbarHostState.showSnackbar(
                message = context.getString(message.text),
                actionLabel = message.undo?.let { context.getString(R.string.undo) },
                duration = if (message.undo != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            val deleted = message.undo
            if (deleted != null && result == SnackbarResult.ActionPerformed) viewModel.undo(deleted)
        }
    }

    fun goBack() {
        if (backStack.size > 1) backStack.removeLastOrNull()
    }

    NavDisplay(
        backStack = backStack,
        onBack = { goBack() },
        // Push: the new screen slides in from the right.
        transitionSpec = {
            slideInHorizontally { it } togetherWith slideOutHorizontally { -it / 3 }
        },
        // Back: the screen slides out to the right.
        popTransitionSpec = {
            slideInHorizontally { -it / 3 } togetherWith slideOutHorizontally { it }
        },
        entryProvider = entryProvider {
            entry<DashboardKey> {
                DashboardScreen(
                    expenses = expenses,
                    snackbarHostState = snackbarHostState,
                    selectedCategory = filter,
                    onSelectCategory = { filter = it },
                    darkTheme = darkTheme,
                    onToggleTheme = onToggleTheme,
                    onToggleLanguage = onToggleLanguage,
                    // Add button opens an EMPTY form (no more sample expense).
                    onAdd = { if (backStack.lastOrNull() is DashboardKey) backStack.add(FormKey()) },
                    onOpen = { e -> if (backStack.lastOrNull() is DashboardKey) backStack.add(DetailKey(e.id)) },
                    onDelete = { e -> viewModel.delete(e, canUndo = true) },
                    loading = state is ExpenseUiState.Loading,
                    failed = state is ExpenseUiState.Error,
                    onRetry = { viewModel.load() }
                )
            }

            entry<DetailKey> { key ->
                if (state !is ExpenseUiState.Success) {
                    // The app was restored on this screen: wait for the list.
                    if (state is ExpenseUiState.Error) ErrorView({ viewModel.load() }) else LoadingView()
                } else {
                    DetailScreen(
                        expense = expenses.find { it.id == key.id },
                        snackbarHostState = snackbarHostState,
                        onBack = { goBack() },
                        onEdit = { if (backStack.lastOrNull() is DetailKey) backStack.add(FormKey(key.id)) },
                        onConfirmDelete = {
                            expenses.find { it.id == key.id }?.let { viewModel.delete(it, canUndo = false) }
                            goBack()
                        }
                    )
                }
            }

            entry<FormKey> { key ->
                val existing = key.id?.let { id -> expenses.find { it.id == id } }
                if (state !is ExpenseUiState.Success) {
                    if (state is ExpenseUiState.Error) ErrorView({ viewModel.load() }) else LoadingView()
                } else if (key.id != null && existing == null) {
                    NotFoundScreen(onBack = { goBack() })
                } else {
                    FormScreen(
                        existing = existing,
                        onBack = { goBack() },
                        onSave = { e ->
                            viewModel.save(e)
                            goBack()   // the form is popped, Back never shows it again
                        }
                    )
                }
            }
        }
    )
}
