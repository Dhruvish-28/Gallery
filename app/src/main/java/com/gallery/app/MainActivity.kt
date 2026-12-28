package com.gallery.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.size.Precision
import coil3.size.Size
import com.gallery.app.core.designsystem.GalleryTheme
import com.gallery.app.core.designsystem.LocalIsDarkTheme
import com.gallery.app.core.designsystem.RustGlassBackdrop
import com.gallery.app.core.designsystem.RustGlassSettings
import com.gallery.app.core.designsystem.RustGlassSettingsStore
import com.gallery.app.core.designsystem.liquidGlass
import com.gallery.app.core.designsystem.rememberIsDarkTheme
import com.gallery.app.core.icons.GalleryIcons
import com.gallery.app.core.motion.GallerySprings
import com.gallery.app.core.motion.LocalReducedMotion
import com.gallery.app.core.motion.RustTuning
import com.gallery.app.core.ui.BlurSourceContainer
import com.gallery.app.core.ui.FloatingDock
import com.gallery.app.core.ui.GlassSettingsSheet
import com.gallery.app.core.ui.ProgressiveHeaderBackdrop
import com.gallery.app.core.ui.RustGlassToast
import com.gallery.app.core.ui.TimelineTopHeader
import com.gallery.app.data.db.RecentSearchEntity
import com.gallery.app.data.mediastore.MediaPermissions
import com.gallery.app.data.mediastore.MediaStoreOps
import com.gallery.app.data.repository.CollectionId
import com.gallery.app.data.repository.CollectionRepository
import com.gallery.app.data.repository.CollectionSummary
import com.gallery.app.data.repository.CollectionsSnapshot
import com.gallery.app.domain.model.GalleryDestination
import com.gallery.app.domain.model.MediaItem
import com.gallery.app.domain.model.ThemeMode
import com.gallery.app.feature.collections.CollectionsScreen
import com.gallery.app.feature.collections.TrashScreen
import com.gallery.app.feature.editor.EditorScreen
import com.gallery.app.feature.search.SearchScreen
import com.gallery.app.feature.studio.StudioScreen
import com.gallery.app.feature.timeline.TimelineScreen
import com.gallery.app.feature.timeline.TimelineViewModel
import com.gallery.app.feature.viewer.ViewerScreen
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        preferHighestRefreshRate()

        val app = application as GalleryApp
        val viewModelFactory = TimelineViewModel.Factory(app.mediaRepository)

        setContent {
            var glassSettings by remember { mutableStateOf(RustGlassSettingsStore.load(this)) }
            val updateSettings: (RustGlassSettings) -> Unit = { updated ->
                glassSettings = updated
                RustGlassSettingsStore.save(this, updated)
            }

            GalleryTheme(settings = glassSettings) {
                val timelineViewModel: TimelineViewModel = viewModel(factory = viewModelFactory)
                GalleryRoot(
                    app = app,
                    timelineViewModel = timelineViewModel,
                    glassSettings = glassSettings,
                    onGlassSettingsChange = updateSettings,
                    onCycleTheme = {
                        val next = when (glassSettings.themeMode) {
                            ThemeMode.SYSTEM -> ThemeMode.LIGHT
                            ThemeMode.LIGHT -> ThemeMode.DARK
                            ThemeMode.DARK -> ThemeMode.SYSTEM
                        }
                        updateSettings(glassSettings.copy(themeMode = next))
                    },
                )
            }
        }
    }

    /**
     * Requests the highest supported display refresh rate (e.g., 120Hz) matching the active
     * display resolution so LTPO/multi-res phones accept the mode without switching resolution.
     */
    private fun preferHighestRefreshRate() {
        try {
            val currentDisplay: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
            val activeMode = currentDisplay?.mode
            val modes = currentDisplay?.supportedModes.orEmpty()
            val matchingResModes = if (activeMode != null) {
                modes.filter {
                    it.physicalWidth == activeMode.physicalWidth &&
                        it.physicalHeight == activeMode.physicalHeight
                }
            } else {
                modes.toList()
            }
            val bestMode = (if (matchingResModes.isNotEmpty()) matchingResModes else modes.toList())
                .maxByOrNull { it.refreshRate }
            if (bestMode != null) {
                window.attributes = window.attributes.apply {
                    preferredDisplayModeId = bestMode.modeId
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        preferredRefreshRate = bestMode.refreshRate
                    }
                }
            }
        } catch (_: Throwable) {
            // Device manages refresh rate automatically.
        }
    }
}

private data class ActiveViewerState(
    val items: List<MediaItem>,
    val initialIndex: Int,
)

@Composable
private fun GalleryRoot(
    app: GalleryApp,
    timelineViewModel: TimelineViewModel,
    glassSettings: RustGlassSettings,
    onGlassSettingsChange: (RustGlassSettings) -> Unit,
    onCycleTheme: () -> Unit,
) {
    val themeMode = glassSettings.themeMode
    var showSettingsSheet by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reducedMotion = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val uiState by timelineViewModel.uiState.collectAsState()
    val activeMediaFlow = remember { app.mediaRepository.observeActiveMedia() }
    val collectionsSnapshot by remember {
        app.collectionRepository.observeCollections(activeMediaFlow)
    }.collectAsState(initial = CollectionsSnapshot())
    val recentSearches by remember {
        app.database.metaDao().observeRecentSearches().map { list -> list.map { it.query } }
    }.collectAsState(initial = emptyList())

    var activeDestination by remember { mutableStateOf(GalleryDestination.TIMELINE) }
    var activeCollection by remember { mutableStateOf<CollectionSummary?>(null) }
    var viewerState by remember { mutableStateOf<ActiveViewerState?>(null) }
    var editingItem by remember { mutableStateOf<MediaItem?>(null) }
    var searchOpen by remember { mutableStateOf(false) }
    var showAddToAlbumDialog by remember { mutableStateOf(false) }
    var dockVisible by remember { mutableStateOf(true) }
    var pendingManageMediaItems by remember { mutableStateOf<List<MediaItem>?>(null) }
    var undoTrashItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var undoTrashToken by remember { mutableIntStateOf(0) }

    // Auto-dismiss the 5-second Undo bar after one-tap delete
    LaunchedEffect(undoTrashToken) {
        if (undoTrashItems.isNotEmpty()) {
            kotlinx.coroutines.delay(5000L)
            undoTrashItems = emptyList()
        }
    }

    // Hoisted scroll states so Timeline and Albums/Collections preserve scroll positions across swipes
    val timelineGridState = rememberLazyGridState()
    val timelineListState = rememberLazyListState()
    val collectionsListState = rememberLazyListState()

    // Page 0 = Collections (Albums), Page 1 = Timeline.
    // Dragging finger left -> right on Timeline reveals Albums; right -> left returns to Timeline.
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { 2 })

    // Keep FloatingDock highlight synced when the user finishes swiping between Albums and Timeline
    LaunchedEffect(pagerState) {
        androidx.compose.runtime.snapshotFlow { pagerState.settledPage }
            .collect { settled ->
                if (activeDestination != GalleryDestination.STUDIO) {
                    val swipedDest = if (settled == 0) {
                        GalleryDestination.COLLECTIONS
                    } else {
                        GalleryDestination.TIMELINE
                    }
                    if (activeDestination != swipedDest) {
                        activeDestination = swipedDest
                        activeCollection = null
                        dockVisible = true
                    }
                }
            }
    }

    // Live root LayoutCoordinates of visible thumbnails; bounds computed lazily only on Viewer open/close
    val thumbnailCoords = remember { HashMap<Long, LayoutCoordinates>(128) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        timelineViewModel.onAccessStateChanged(MediaPermissions.checkAccessState(context))
    }

    val intentSenderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            timelineViewModel.refreshMedia()
            timelineViewModel.clearSelection()
            viewerState = null
        }
    }

    LaunchedEffect(Unit) {
        timelineViewModel.onAccessStateChanged(MediaPermissions.checkAccessState(context))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                timelineViewModel.onAccessStateChanged(MediaPermissions.checkAccessState(context))
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = uiState.isSelectionMode && viewerState == null && editingItem == null && !searchOpen) {
        timelineViewModel.clearSelection()
    }
    BackHandler(enabled = activeCollection != null && viewerState == null && editingItem == null && !searchOpen) {
        activeCollection = null
    }

    fun requestFavorite(item: MediaItem) {
        val sender = MediaStoreOps.createFavoriteIntentSender(context, listOf(item), !item.isFavorite)
        if (sender != null) {
            intentSenderLauncher.launch(IntentSenderRequest.Builder(sender).build())
        } else {
            scope.launch {
                app.collectionRepository.setFallbackFavorite(item.id, !item.isFavorite)
            }
        }
    }

    fun launchSystemTrashConfirmation(items: List<MediaItem>) {
        if (items.isEmpty()) return
        val sender = MediaStoreOps.createTrashIntentSender(context, items, trashed = true)
        if (sender != null) {
            intentSenderLauncher.launch(IntentSenderRequest.Builder(sender).build())
        } else {
            scope.launch {
                items.forEach { app.collectionRepository.moveToFallbackTrash(it) }
                timelineViewModel.clearSelection()
                viewerState = null
                undoTrashItems = items
                undoTrashToken++
            }
        }
    }

    fun requestTrash(items: List<MediaItem>) {
        if (items.isEmpty()) return
        // Android 12+ with MANAGE_MEDIA granted: move directly to system Trash with no dialog + 5s Undo bar
        if (MediaPermissions.canManageMedia(context)) {
            scope.launch {
                val moved = MediaStoreOps.trashWithoutDialog(context, items, trashed = true)
                if (moved.isNotEmpty()) {
                    timelineViewModel.refreshMedia()
                    timelineViewModel.clearSelection()
                    viewerState = null
                    undoTrashItems = moved
                    undoTrashToken++
                }
                val remaining = if (moved.size == items.size) emptyList() else items.filterNot { it in moved }
                if (remaining.isNotEmpty()) {
                    launchSystemTrashConfirmation(remaining)
                }
            }
            return
        }
        // Ask once on Android 12+ to explain why MANAGE_MEDIA enables one-tap delete
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !RustGlassSettingsStore.hasShownManageMediaPrompt(context)) {
            RustGlassSettingsStore.markManageMediaPromptShown(context)
            pendingManageMediaItems = items
            return
        }
        launchSystemTrashConfirmation(items)
    }

    fun undoLastTrash() {
        val toRestore = undoTrashItems
        if (toRestore.isEmpty()) return
        undoTrashItems = emptyList()
        scope.launch {
            if (MediaPermissions.canManageMedia(context)) {
                MediaStoreOps.trashWithoutDialog(context, toRestore, trashed = false)
                timelineViewModel.refreshMedia()
            } else {
                val sender = MediaStoreOps.createTrashIntentSender(context, toRestore, trashed = false)
                if (sender != null) {
                    intentSenderLauncher.launch(IntentSenderRequest.Builder(sender).build())
                } else {
                    toRestore.forEach { app.collectionRepository.restoreFromFallbackTrash(it.id) }
                }
            }
        }
    }

    fun requestRestore(item: MediaItem) {
        val sender = MediaStoreOps.createTrashIntentSender(context, listOf(item), trashed = false)
        if (sender != null) {
            intentSenderLauncher.launch(IntentSenderRequest.Builder(sender).build())
        } else {
            scope.launch { app.collectionRepository.restoreFromFallbackTrash(item.id) }
        }
    }

    fun requestPermanentDelete(items: List<MediaItem>) {
        if (items.isEmpty()) return
        val sender = MediaStoreOps.createDeleteIntentSender(context, items)
        if (sender != null) {
            intentSenderLauncher.launch(IntentSenderRequest.Builder(sender).build())
        } else {
            scope.launch {
                if (items.size == collectionsSnapshot.trashedItems.size) {
                    app.collectionRepository.emptyFallbackTrash()
                } else {
                    items.forEach { app.collectionRepository.deleteFallbackTrashItem(it.id) }
                }
            }
        }
    }

    val dockScrollConnection = remember {
        var accumulated = 0f
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy < -4f) {
                    accumulated = (accumulated + dy).coerceAtLeast(-80f)
                    if (accumulated < -24f && dockVisible) dockVisible = false
                } else if (dy > 4f) {
                    accumulated = (accumulated + dy).coerceAtMost(80f)
                    if (accumulated > 14f && !dockVisible) dockVisible = true
                }
                return Offset.Zero
            }
        }
    }

    val albumNamesByMediaId = remember(collectionsSnapshot.albums, collectionsSnapshot.albumMediaMap) {
        val map = HashMap<Long, MutableList<String>>()
        collectionsSnapshot.albums.forEach { summary ->
            val albumId = (summary.id as? CollectionId.CustomAlbum)?.albumId ?: return@forEach
            collectionsSnapshot.albumMediaMap[albumId].orEmpty().forEach { mediaId ->
                map.getOrPut(mediaId) { mutableListOf() }.add(summary.title)
            }
        }
        map
    }

    val effectiveDockVisible = dockVisible &&
        !uiState.isSelectionMode &&
        activeCollection == null &&
        viewerState == null &&
        editingItem == null &&
        !searchOpen

    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val headerContentHeight = statusBarHeight + 64.dp
    // Extend progressive blur + tint slightly past header so the fade hits 0% with zero visible edge
    val progressiveBlurHeight = headerContentHeight + 28.dp
    val headerBlurLayer = rememberGraphicsLayer()
    val useGpuHeaderBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !glassSettings.reduceTransparency

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(dockScrollConnection),
    ) {
        // Record backdrop + scrolling content into a GPU GraphicsLayer so only the header strip blurs
        BlurSourceContainer(
            graphicsLayer = headerBlurLayer,
            enabled = useGpuHeaderBlur,
            modifier = Modifier.fillMaxSize(),
        ) {
            // Wallpaper behind all glass layers (Petals / Dunes / Aurora / Default OLED black)
            RustGlassBackdrop()

            val showStudio = activeDestination == GalleryDestination.STUDIO
            AnimatedContent(
                targetState = showStudio,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(GallerySprings.resolve(true, GallerySprings.standard())) togetherWith
                            fadeOut(GallerySprings.resolve(true, GallerySprings.standard()))
                    } else {
                        fadeIn(GallerySprings.standard()) togetherWith fadeOut(GallerySprings.standard())
                    }
                },
                modifier = Modifier.fillMaxSize(),
                label = "destination_content",
            ) { isStudio ->
                if (isStudio) {
                    StudioScreen(
                        availablePhotos = remember(uiState.sortedItems) {
                            uiState.sortedItems.filterNot { it.isVideo }
                        },
                        onExported = { _, msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        },
                        topContentPadding = headerContentHeight,
                    )
                } else {
                    val pagerEnabled = !uiState.isSelectionMode &&
                        activeCollection == null &&
                        viewerState == null &&
                        editingItem == null &&
                        !searchOpen &&
                        !showSettingsSheet
                    val flingBehavior = PagerDefaults.flingBehavior(
                        state = pagerState,
                        snapAnimationSpec = GallerySprings.resolve(reducedMotion, RustTuning.SMOOTH.spec()),
                    )
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        userScrollEnabled = pagerEnabled,
                        flingBehavior = flingBehavior,
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        if (page == 0) {
                            val currentCol = activeCollection
                            if (currentCol == null) {
                                CollectionsScreen(
                                    snapshot = collectionsSnapshot,
                                    onOpenCollection = { activeCollection = it },
                                    onCreateAlbum = { name ->
                                        scope.launch {
                                            app.collectionRepository.createAlbum(name)
                                            snackbarHostState.showSnackbar("Created album \"$name\"")
                                        }
                                    },
                                    listState = collectionsListState,
                                    topContentPadding = headerContentHeight,
                                )
                            } else if (currentCol.id == CollectionId.Trash) {
                                TrashScreen(
                                    items = collectionsSnapshot.trashedItems,
                                    onBack = { activeCollection = null },
                                    onRestore = ::requestRestore,
                                    onDeletePermanently = { requestPermanentDelete(listOf(it)) },
                                    onEmptyTrash = { requestPermanentDelete(collectionsSnapshot.trashedItems) },
                                    topContentPadding = headerContentHeight,
                                )
                            } else {
                                val filtered = remember(currentCol, uiState.sortedItems, collectionsSnapshot.albumMediaMap) {
                                    when (val cid = currentCol.id) {
                                        CollectionId.Favorites -> uiState.sortedItems.filter { it.isFavorite }
                                        CollectionId.Videos -> uiState.sortedItems.filter { it.isVideo }
                                        CollectionId.Camera -> uiState.sortedItems.filter { CollectionRepository.isCamera(it) }
                                        CollectionId.Screenshots -> uiState.sortedItems.filter { CollectionRepository.isScreenshot(it) }
                                        CollectionId.WhatsApp -> uiState.sortedItems.filter { CollectionRepository.isWhatsApp(it) }
                                        is CollectionId.Folder -> uiState.sortedItems.filter { it.bucketId == cid.bucketId }
                                        is CollectionId.CustomAlbum -> {
                                            val ids = collectionsSnapshot.albumMediaMap[cid.albumId].orEmpty()
                                            uiState.sortedItems.filter { it.id in ids }
                                        }
                                        CollectionId.Trash -> emptyList()
                                    }
                                }
                                CollectionDetailGrid(
                                    items = filtered,
                                    onBack = { activeCollection = null },
                                    onItemClick = { idx ->
                                        viewerState = ActiveViewerState(items = filtered, initialIndex = idx)
                                    },
                                    onCoordsUpdated = { id, coords -> thumbnailCoords[id] = coords },
                                    topContentPadding = headerContentHeight,
                                )
                            }
                        } else {
                            TimelineScreen(
                                uiState = uiState,
                                onRequestPermissions = {
                                    permissionLauncher.launch(MediaPermissions.requiredPermissions())
                                },
                                onSetColumns = timelineViewModel::setColumnCount,
                                onItemClick = { _, flatIndex ->
                                    viewerState = ActiveViewerState(
                                        items = uiState.sortedItems,
                                        initialIndex = flatIndex,
                                    )
                                },
                                onToggleSelection = timelineViewModel::toggleSelection,
                                onRangeSelection = timelineViewModel::setRangeSelection,
                                onTileCoordsUpdated = { id, coords -> thumbnailCoords[id] = coords },
                                videoAutoplayEnabled = activeDestination == GalleryDestination.TIMELINE &&
                                    pagerState.settledPage == 1 &&
                                    !pagerState.isScrollInProgress &&
                                    viewerState == null &&
                                    editingItem == null &&
                                    !searchOpen &&
                                    !showSettingsSheet &&
                                    !uiState.isSelectionMode,
                                gridState = timelineGridState,
                                listState = timelineListState,
                                topContentPadding = headerContentHeight,
                            )
                        }
                    }
                }
            }
        }

        // Progressive GPU blur + wallpaper top-color gradient tint covering only the header strip
        ProgressiveHeaderBackdrop(
            headerHeight = progressiveBlurHeight,
            contentLayer = headerBlurLayer,
            blurEnabled = useGpuHeaderBlur,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // Sharp title, item count, and toolbar pill floating cleanly above the progressive blur
        TimelineTopHeader(
            title = when {
                activeCollection != null -> activeCollection!!.title
                activeDestination == GalleryDestination.TIMELINE -> "Gallery"
                activeDestination == GalleryDestination.COLLECTIONS -> "Collections"
                else -> "Studio"
            },
            itemCount = when {
                activeCollection != null -> activeCollection!!.count
                activeDestination == GalleryDestination.TIMELINE -> uiState.sortedItems.size
                else -> 0
            },
            layoutMode = uiState.layoutMode,
            sortSpec = uiState.sortSpec,
            themeMode = themeMode,
            selectionMode = uiState.isSelectionMode && activeDestination == GalleryDestination.TIMELINE,
            selectedCount = uiState.selectedCount,
            showTimelineControls = activeDestination == GalleryDestination.TIMELINE && activeCollection == null,
            onToggleLayout = timelineViewModel::toggleLayoutMode,
            onSelectSortField = timelineViewModel::selectSortField,
            onToggleSortDirection = timelineViewModel::toggleSortDirection,
            onCycleTheme = onCycleTheme,
            onSearchClick = { searchOpen = true },
            onClearSelection = timelineViewModel::clearSelection,
            onSelectAll = timelineViewModel::selectAll,
            onShareSelected = {
                val items = timelineViewModel.getSelectedItems()
                if (items.isNotEmpty()) shareMediaItems(context, items)
            },
            onAddSelectedToAlbum = {
                showAddToAlbumDialog = true
            },
            onDeleteSelected = {
                requestTrash(timelineViewModel.getSelectedItems())
            },
            onOpenSettings = { showSettingsSheet = true },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .graphicsLayer(),
        )

        // Soft ambient edge fade behind floating liquid-glass dock
        if (effectiveDockVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(126.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                            ),
                        ),
                    ),
            )
        }

        // Floating rust-glass TabBar with draggable selection blob + detached search circle
        val showDock = !uiState.isSelectionMode &&
            activeCollection == null &&
            viewerState == null &&
            editingItem == null &&
            !searchOpen
        if (showDock) {
            FloatingDock(
                selected = activeDestination,
                visible = dockVisible,
                onSelect = { dest ->
                    val comingFromStudio = activeDestination == GalleryDestination.STUDIO
                    activeDestination = dest
                    activeCollection = null
                    dockVisible = true
                    if (dest == GalleryDestination.COLLECTIONS || dest == GalleryDestination.TIMELINE) {
                        val targetPage = if (dest == GalleryDestination.COLLECTIONS) 0 else 1
                        scope.launch {
                            if (reducedMotion || comingFromStudio) {
                                pagerState.scrollToPage(targetPage)
                            } else {
                                pagerState.animateScrollToPage(
                                    page = targetPage,
                                    animationSpec = RustTuning.SMOOTH.spec(),
                                )
                            }
                        }
                    }
                },
                onSearchClick = { searchOpen = true },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
                    .graphicsLayer(),
            )
        }

        // 5-second floating Undo capsule after one-tap move to Trash
        if (undoTrashItems.isNotEmpty()) {
            RustGlassToast(
                message = "Moved ${undoTrashItems.size} item(s) to Trash",
                actionLabel = "Undo",
                onAction = ::undoLastTrash,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = if (effectiveDockVisible) 90.dp else 18.dp, start = 16.dp, end = 16.dp),
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            snackbar = { data ->
                RustGlassToast(message = data.visuals.message)
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (effectiveDockVisible) 90.dp else 18.dp, start = 16.dp, end = 16.dp),
        )

        if (showSettingsSheet) {
            GlassSettingsSheet(
                settings = glassSettings,
                onSettingsChange = onGlassSettingsChange,
                onDismiss = { showSettingsSheet = false },
            )
        }

        // Full-screen Search overlay
        if (searchOpen) {
            SearchScreen(
                allItems = uiState.sortedItems,
                recentQueries = recentSearches,
                albumNamesByMediaId = albumNamesByMediaId,
                onBack = { searchOpen = false },
                onSubmitQuery = { q ->
                    scope.launch {
                        app.database.metaDao().upsertRecentSearch(
                            RecentSearchEntity(query = q, lastUsedMs = System.currentTimeMillis()),
                        )
                    }
                },
                onResultClick = { results, idx ->
                    viewerState = ActiveViewerState(items = results, initialIndex = idx)
                },
            )
        }

        // Shared-element Viewer overlay
        viewerState?.let { vs ->
            ViewerScreen(
                items = vs.items,
                initialIndex = vs.initialIndex,
                sourceBoundsProvider = { id ->
                    thumbnailCoords[id]?.takeIf { it.isAttached }?.boundsInRoot()
                },
                onActiveItemChanged = { _, _ -> },
                onDismissFinished = { viewerState = null },
                onToggleFavorite = ::requestFavorite,
                onShare = { item -> shareMediaItems(context, listOf(item)) },
                onDelete = { item -> requestTrash(listOf(item)) },
                onEdit = { item -> editingItem = item },
            )
        }

        // Non-destructive Editor overlay
        editingItem?.let { target ->
            EditorScreen(
                item = target,
                onClose = { editingItem = null },
                onSavedCopy = {
                    editingItem = null
                    scope.launch { snackbarHostState.showSnackbar("Saved edited copy to Pictures/Gallery") }
                },
            )
        }
    }

    // One-time explanation dialog for Android 12+ Media Management (no Device Admin)
    pendingManageMediaItems?.let { itemsToTrash ->
        AlertDialog(
            onDismissRequest = { pendingManageMediaItems = null },
            title = { Text("Enable one-tap delete?") },
            text = {
                Text(
                    "With Media management permission in Android settings, Gallery can move photos and videos directly to the system Trash with no popup every time, and shows a 5-second Undo bar. Permanent delete from Trash will still ask for confirmation.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingManageMediaItems = null
                        val intent = MediaPermissions.createManageMediaSettingsIntent(context)
                        if (intent != null) {
                            try {
                                context.startActivity(intent)
                            } catch (_: Throwable) {
                                launchSystemTrashConfirmation(itemsToTrash)
                            }
                        } else {
                            launchSystemTrashConfirmation(itemsToTrash)
                        }
                    },
                ) {
                    Text("Open Settings")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingManageMediaItems = null
                        launchSystemTrashConfirmation(itemsToTrash)
                    },
                ) {
                    Text("Keep confirmation")
                }
            },
        )
    }

    if (showAddToAlbumDialog) {
        AlertDialog(
            onDismissRequest = { showAddToAlbumDialog = false },
            title = { Text("Add to album") },
            text = {
                if (collectionsSnapshot.albums.isEmpty()) {
                    Text("No custom albums yet. Create one in Collections first.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        collectionsSnapshot.albums.forEach { album ->
                            val albumId = (album.id as? CollectionId.CustomAlbum)?.albumId ?: return@forEach
                            Text(
                                text = "${album.title}  (${album.count})",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val selectedIds = uiState.selectedIds
                                        showAddToAlbumDialog = false
                                        scope.launch {
                                            app.collectionRepository.addItemsToAlbum(albumId, selectedIds)
                                            timelineViewModel.clearSelection()
                                            snackbarHostState.showSnackbar("Added ${selectedIds.size} item(s) to ${album.title}")
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddToAlbumDialog = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun CollectionDetailGrid(
    items: List<MediaItem>,
    onBack: () -> Unit,
    onItemClick: (Int) -> Unit,
    onCoordsUpdated: (Long, LayoutCoordinates) -> Unit,
    topContentPadding: androidx.compose.ui.unit.Dp = 0.dp,
) {
    val isDark = rememberIsDarkTheme()
    val context = LocalContext.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val gapPx = with(density) { 2.dp.toPx() }
    val thumbnailPx = remember(screenWidthPx) {
        ((screenWidthPx - gapPx * 2f) / 3f).toInt().coerceIn(96, 512)
    }

    Column(modifier = Modifier.fillMaxSize().padding(top = topContentPadding)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .liquidGlass(CircleShape, isDark = isDark, elevation = 6.dp)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(GalleryIcons.ArrowBack, contentDescription = "Back", modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text("${items.size} items", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            contentPadding = PaddingValues(bottom = 40.dp),
            modifier = Modifier.weight(1f),
        ) {
            itemsIndexed(items = items, key = { _, item -> item.id }) { idx, item ->
                val request = remember(item.id, thumbnailPx) {
                    ImageRequest.Builder(context)
                        .data(item.contentUri)
                        .size(Size(thumbnailPx, thumbnailPx))
                        .precision(Precision.INEXACT)
                        .allowHardware(true)
                        .crossfade(false)
                        .memoryCacheKey("thumb_${item.id}_$thumbnailPx")
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .aspectRatio(1f)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .onGloballyPositioned { coords -> onCoordsUpdated(item.id, coords) }
                        .clickable { onItemClick(idx) },
                )
            }
        }
    }
}

private fun shareMediaItems(context: android.content.Context, items: List<MediaItem>) {
    val uris = ArrayList<Uri>(items.size)
    var hasVideo = false
    var hasImage = false
    for (item in items) {
        uris.add(Uri.parse(item.contentUri))
        if (item.isVideo) hasVideo = true else hasImage = true
    }
    val mimeType = when {
        hasImage && hasVideo -> "*/*"
        hasVideo -> "video/*"
        else -> "image/*"
    }
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = items.first().mimeType.ifBlank { mimeType }
            putExtra(Intent.EXTRA_STREAM, uris.first())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = mimeType
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    context.startActivity(Intent.createChooser(intent, "Share media"))
}
