package com.gallery.app.feature.timeline

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.gallery.app.data.repository.MediaRepository
import com.gallery.app.data.repository.TimelineGrouper
import com.gallery.app.domain.model.MediaAccessState
import com.gallery.app.domain.model.MediaItem
import com.gallery.app.domain.model.MediaSortField
import com.gallery.app.domain.model.SortSpec
import com.gallery.app.domain.model.TimelineColumns
import com.gallery.app.domain.model.TimelineEntry
import com.gallery.app.domain.model.TimelineLayoutMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class TimelineUiState(
    val accessState: MediaAccessState = MediaAccessState.CHECKING,
    val isLoading: Boolean = false,
    val sortedItems: List<MediaItem> = emptyList(),
    val entries: List<TimelineEntry> = emptyList(),
    val columnCount: Int = TimelineColumns.DEFAULT,
    val layoutMode: TimelineLayoutMode = TimelineLayoutMode.GRID,
    val sortSpec: SortSpec = SortSpec(),
    val selectedIds: Set<Long> = emptySet(),
    val errorMessage: String? = null,
) {
    val isSelectionMode: Boolean get() = selectedIds.isNotEmpty()
    val selectedCount: Int get() = selectedIds.size
}

class TimelineViewModel(
    private val mediaRepository: MediaRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TimelineUiState())
    val uiState: StateFlow<TimelineUiState> = _uiState.asStateFlow()

    private var rawItems: List<MediaItem> = emptyList()
    private var pendingItems: List<MediaItem>? = null
    private var isScrollActive: Boolean = false
    private var mediaCollectionJob: Job? = null
    private var rebuildJob: Job? = null

    /**
     * Defers background MediaStore list rebuilds while the user is actively flinging
     * so scroll position never bounces or jumps mid-gesture.
     */
    fun setScrollInProgress(active: Boolean) {
        if (isScrollActive == active) return
        isScrollActive = active
        if (!active) {
            val deferred = pendingItems
            pendingItems = null
            if (deferred != null && deferred != rawItems) {
                rawItems = deferred
                rebuildEntries()
            }
        }
    }

    fun onAccessStateChanged(newState: MediaAccessState) {
        val previous = _uiState.value.accessState
        _uiState.update { it.copy(accessState = newState) }

        val hasAccess = newState == MediaAccessState.GRANTED_FULL ||
            newState == MediaAccessState.GRANTED_PARTIAL
        if (hasAccess && (mediaCollectionJob == null || previous != newState)) {
            startObservingMedia()
        } else if (!hasAccess) {
            mediaCollectionJob?.cancel()
            mediaCollectionJob = null
            rawItems = emptyList()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    sortedItems = emptyList(),
                    entries = emptyList(),
                    selectedIds = emptySet(),
                )
            }
        }
    }

    fun refreshMedia() {
        val state = _uiState.value.accessState
        if (state == MediaAccessState.GRANTED_FULL || state == MediaAccessState.GRANTED_PARTIAL) {
            startObservingMedia()
        }
    }

    private fun startObservingMedia() {
        mediaCollectionJob?.cancel()
        _uiState.update { it.copy(isLoading = rawItems.isEmpty(), errorMessage = null) }
        mediaCollectionJob = viewModelScope.launch {
            mediaRepository.observeActiveMedia()
                .catch { throwable ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = throwable.localizedMessage ?: "Unable to read device media",
                        )
                    }
                }
                .collect { items ->
                    // Ignore identical ContentObserver emissions to avoid unnecessary list diffs & scroll jumps
                    if (items == rawItems) return@collect
                    if (isScrollActive && rawItems.isNotEmpty()) {
                        pendingItems = items
                        return@collect
                    }
                    rawItems = items
                    rebuildEntries()
                }
        }
    }

    fun setColumnCount(columns: Int) {
        val coerced = TimelineColumns.coerceTier(columns)
        if (_uiState.value.columnCount == coerced) return
        _uiState.update { it.copy(columnCount = coerced) }
        if (_uiState.value.layoutMode == TimelineLayoutMode.MOSAIC) {
            rebuildEntries()
        }
    }

    fun toggleLayoutMode() {
        val next = if (_uiState.value.layoutMode == TimelineLayoutMode.GRID) {
            TimelineLayoutMode.MOSAIC
        } else {
            TimelineLayoutMode.GRID
        }
        _uiState.update { it.copy(layoutMode = next) }
        rebuildEntries()
    }

    fun selectSortField(field: MediaSortField) {
        val current = _uiState.value.sortSpec
        val next = if (current.field == field) {
            current.copy(direction = current.toggledDirection())
        } else {
            SortSpec(field = field, direction = current.direction)
        }
        _uiState.update { it.copy(sortSpec = next) }
        rebuildEntries()
    }

    fun toggleSortDirection() {
        _uiState.update { it.copy(sortSpec = it.sortSpec.copy(direction = it.sortSpec.toggledDirection())) }
        rebuildEntries()
    }

    fun toggleSelection(mediaId: Long) {
        _uiState.update { state ->
            val updated = state.selectedIds.toMutableSet()
            if (!updated.add(mediaId)) updated.remove(mediaId)
            state.copy(selectedIds = updated)
        }
    }

    fun setRangeSelection(anchorIndex: Int, currentIndex: Int, baseSelection: Set<Long>, select: Boolean) {
        val items = _uiState.value.sortedItems
        if (items.isEmpty()) return
        val start = minOf(anchorIndex, currentIndex).coerceIn(0, items.lastIndex)
        val end = maxOf(anchorIndex, currentIndex).coerceIn(0, items.lastIndex)
        val updated = baseSelection.toMutableSet()
        for (i in start..end) {
            val id = items[i].id
            if (select) updated.add(id) else updated.remove(id)
        }
        if (updated != _uiState.value.selectedIds) {
            _uiState.update { it.copy(selectedIds = updated) }
        }
    }

    fun selectAll() {
        _uiState.update { state ->
            state.copy(selectedIds = state.sortedItems.mapTo(HashSet(state.sortedItems.size)) { it.id })
        }
    }

    fun toggleGroupSelection(itemIds: List<Long>) {
        if (itemIds.isEmpty()) return
        _uiState.update { state ->
            val updated = state.selectedIds.toMutableSet()
            val allSelected = itemIds.all { it in updated }
            if (allSelected) {
                updated.removeAll(itemIds.toSet())
            } else {
                updated.addAll(itemIds)
            }
            state.copy(selectedIds = updated)
        }
    }

    fun clearSelection() {
        if (_uiState.value.selectedIds.isNotEmpty()) {
            _uiState.update { it.copy(selectedIds = emptySet()) }
        }
    }

    fun getSelectedItems(): List<MediaItem> {
        val ids = _uiState.value.selectedIds
        if (ids.isEmpty()) return emptyList()
        return _uiState.value.sortedItems.filter { it.id in ids }
    }

    private fun rebuildEntries() {
        val snapshot = rawItems
        val spec = _uiState.value.sortSpec
        val mode = _uiState.value.layoutMode
        val cols = _uiState.value.columnCount

        rebuildJob?.cancel()
        rebuildJob = viewModelScope.launch {
            val (sorted, entries) = withContext(Dispatchers.Default) {
                val s = TimelineGrouper.sort(snapshot, spec)
                val e = TimelineGrouper.buildEntries(
                    sortedItems = s,
                    layoutMode = mode,
                    columnCount = cols,
                    sortSpec = spec,
                )
                s to e
            }
            _uiState.update { state ->
                val validIds = if (state.selectedIds.isEmpty()) {
                    emptySet()
                } else {
                    val activeSet = sorted.mapTo(HashSet(sorted.size)) { it.id }
                    state.selectedIds.filterTo(HashSet()) { it in activeSet }
                }
                state.copy(
                    isLoading = false,
                    sortedItems = sorted,
                    entries = entries,
                    selectedIds = validIds,
                )
            }
        }
    }

    class Factory(
        private val mediaRepository: MediaRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TimelineViewModel(mediaRepository) as T
        }
    }
}
