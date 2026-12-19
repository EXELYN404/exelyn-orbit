package ai.exelyn.orbit.history

import ai.exelyn.orbit.ui.listscreen.SelectionState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ai.exelyn.orbit.parental.ParentalGateRequest
import ai.exelyn.orbit.ui.listscreen.ConfirmDialogConfig
import ai.exelyn.orbit.ui.listscreen.ListSortKey
import ai.exelyn.orbit.ui.listscreen.ListSortOrder

class HistoryUiState : SelectionState<String>() {
    var items by mutableStateOf<List<HistoryItem>>(emptyList())
    var isLoading by mutableStateOf(true)

    var searchQuery by mutableStateOf("")
    var isSearchMode by mutableStateOf(false)
    var sortKey by mutableStateOf(ListSortKey.DATE_ADDED)
    var sortOrder by mutableStateOf(ListSortOrder.DESCENDING)

    var sortMenuOpen by mutableStateOf(false)
    var historyActionsMenuOpen by mutableStateOf(false)
    var selectionOptionsMenuOpen by mutableStateOf(false)

    var deleteConfirm by mutableStateOf<ConfirmDialogConfig?>(null)
    var clearAllConfirm by mutableStateOf<ConfirmDialogConfig?>(null)
    var parentalGate by mutableStateOf<ParentalGateRequest?>(null)
}
