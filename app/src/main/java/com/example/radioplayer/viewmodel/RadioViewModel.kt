package com.example.radioplayer.viewmodel

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.example.radioplayer.manager.AssetStorage
import com.example.radioplayer.manager.GameConfigManager
import com.example.radioplayer.manager.RadioPreferences
import com.example.radioplayer.manager.RadioStationFactory
import com.example.radioplayer.manager.StationPackImporter
import com.example.radioplayer.models.GameColors
import com.example.radioplayer.models.RadioStationSummary
import com.example.radioplayer.service.RadioMediaService
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class GameUiBundle(
    val summaries: List<RadioStationSummary> = emptyList(),
    val fontPath: String? = null,
    val colors: GameColors = GameColors()
)

class RadioViewModel : ViewModel() {

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val controller: MediaController?
        get() = if (controllerFuture?.isDone == true) controllerFuture?.get() else null
    private var appContext: Context? = null
    private val configCache = mutableMapOf<String, GameUiBundle>()

    private val _isAppLoading = MutableStateFlow(true)
    val isAppLoading = _isAppLoading.asStateFlow()

    private val _showMainMenu = MutableStateFlow(true)
    val showMainMenu = _showMainMenu.asStateFlow()

    private val _hasTunedOnce = MutableStateFlow(false)
    val hasTunedOnce = _hasTunedOnce.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying = _isPlaying.asStateFlow()

    private val _currentTrackTitle = MutableStateFlow("Rádio Desligada")
    val currentTrackTitle = _currentTrackTitle.asStateFlow()

    private val _stationName = MutableStateFlow("Sintonizando...")
    val stationName = _stationName.asStateFlow()

    private val _iconPath = MutableStateFlow<String?>(null)
    val iconPath = _iconPath.asStateFlow()

    private val _frequency = MutableStateFlow("---")
    val frequency = _frequency.asStateFlow()

    private val _availableStations = MutableStateFlow<List<RadioStationSummary>>(emptyList())
    val availableStations = _availableStations.asStateFlow()

    private val _availableGames = MutableStateFlow<List<String>>(emptyList())
    val availableGames = _availableGames.asStateFlow()

    private val _selectedGame = MutableStateFlow("")
    val selectedGame = _selectedGame.asStateFlow()

    private val _activeStationId = MutableStateFlow<String?>(null)
    val activeStationId = _activeStationId.asStateFlow()

    private val _isStaticEnabled = MutableStateFlow(true)
    val isStaticEnabled = _isStaticEnabled.asStateFlow()

    private val _gameFontAssetPath = MutableStateFlow<String?>(null)
    val gameFontAssetPath = _gameFontAssetPath.asStateFlow()

    private val _gameColors = MutableStateFlow(GameColors())
    val gameColors = _gameColors.asStateFlow()

    private val _staticVolume = MutableStateFlow(0.75f)
    val staticVolume: StateFlow<Float> = _staticVolume.asStateFlow()

    // --- Estado de pré-seleção no Menu Principal (independente do que está tocando) ---
    private val _menuSelectedGame = MutableStateFlow("")
    val menuSelectedGame = _menuSelectedGame.asStateFlow()

    private val _menuSelectedStationId = MutableStateFlow<String?>(null)
    val menuSelectedStationId = _menuSelectedStationId.asStateFlow()

    private val _menuStations = MutableStateFlow<List<RadioStationSummary>>(emptyList())
    val menuStations = _menuStations.asStateFlow()

    private val _menuFontAssetPath = MutableStateFlow<String?>(null)
    val menuFontAssetPath = _menuFontAssetPath.asStateFlow()

    private val _menuColors = MutableStateFlow(GameColors())
    val menuColors = _menuColors.asStateFlow()

    private val _allGameColors = MutableStateFlow<Map<String, GameColors>>(emptyMap())
    val allGameColors = _allGameColors.asStateFlow()

    private val _isImportingPack = MutableStateFlow(false)
    val isImportingPack = _isImportingPack.asStateFlow()

    private val _importBannerMessage = MutableStateFlow<String?>(null)
    val importBannerMessage = _importBannerMessage.asStateFlow()

    fun initController(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext

        _isStaticEnabled.value = RadioPreferences.isStaticEnabled(context)
        _staticVolume.value = RadioPreferences.getStaticVolume(context)

        val sessionToken = SessionToken(context, ComponentName(context, RadioMediaService::class.java))
        controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()

        controllerFuture?.addListener({
            setupPlayerListener()
        }, MoreExecutors.directExecutor())

        viewModelScope.launch {
            coroutineScope {
                val minSplash = async { delay(1100L) }
                refreshGamesAndSelectDefault(context.applicationContext, preferSaved = true)
                minSplash.await()
            }
            _isAppLoading.value = false
        }
    }

    private suspend fun refreshGamesAndSelectDefault(
        ctx: Context,
        preferSaved: Boolean,
        overrideGame: String? = null
    ) {
        val games = withContext(Dispatchers.IO) { GameConfigManager.getAvailableGames(ctx) }
        _availableGames.value = games

        val colorsByGame = withContext(Dispatchers.IO) {
            games.associateWith { GameConfigManager.getGameColors(ctx, it) }
        }
        _allGameColors.value = colorsByGame

        val savedGame = if (preferSaved) RadioPreferences.getLastGame(ctx)?.takeIf { it in games } else null
        val targetGame = overrideGame?.takeIf { it in games }
            ?: savedGame
            ?: if (games.isEmpty()) "" else GameConfigManager.getDefaultGameFolder(games)

        val bundle = fetchGameBundle(ctx, targetGame)
        _selectedGame.value = targetGame
        _availableStations.value = bundle.summaries
        _gameFontAssetPath.value = bundle.fontPath
        _gameColors.value = bundle.colors

        _menuSelectedGame.value = targetGame
        _menuStations.value = bundle.summaries
        _menuFontAssetPath.value = bundle.fontPath
        _menuColors.value = bundle.colors

        val savedStation = if (preferSaved && targetGame == savedGame) {
            RadioPreferences.getLastStationId(ctx)?.let { sid ->
                bundle.summaries.firstOrNull { it.id == sid }?.id
            }
        } else {
            null
        }
        val preferredId = if (targetGame.equals(GameConfigManager.DEFAULT_GAME_FOLDER, ignoreCase = true)) {
            bundle.summaries.firstOrNull { it.id == "k-dst" }?.id
        } else {
            null
        }
        _menuSelectedStationId.value = savedStation ?: preferredId ?: bundle.summaries.firstOrNull()?.id
    }

    fun importStationPack(zipUri: Uri) {
        val ctx = appContext ?: return
        if (_isImportingPack.value) return
        _isImportingPack.value = true

        viewModelScope.launch {
            val fallbackGame = _menuSelectedGame.value.ifBlank { GameConfigManager.DEFAULT_GAME_FOLDER }
            val result = withContext(Dispatchers.IO) {
                StationPackImporter.importFromUri(ctx, zipUri, fallbackGame)
            }
            if (result.success) {
                configCache.clear()
                val targetGame = result.importedGames.firstOrNull() ?: fallbackGame
                refreshGamesAndSelectDefault(ctx, preferSaved = false, overrideGame = targetGame)
            }
            _importBannerMessage.value = result.message
            _isImportingPack.value = false
        }
    }

    fun deleteImportedStation(gameFolder: String, stationId: String) {
        val ctx = appContext ?: return
        viewModelScope.launch {
            val deleted = withContext(Dispatchers.IO) {
                AssetStorage.deleteImportedStation(ctx, gameFolder, stationId)
            }
            if (deleted) {
                configCache.remove(gameFolder)
                refreshGamesAndSelectDefault(ctx, preferSaved = false, overrideGame = gameFolder)
                _importBannerMessage.value = "Removed imported station '$stationId'."
            }
        }
    }

    fun dismissImportBanner() {
        _importBannerMessage.value = null
    }

    private suspend fun fetchGameBundle(ctx: Context, gameFolder: String): GameUiBundle {
        if (gameFolder.isEmpty()) return GameUiBundle()
        configCache[gameFolder]?.let { return it }

        val bundle = withContext(Dispatchers.IO) {
            GameUiBundle(
                summaries = RadioStationFactory.getStationSummaries(ctx, gameFolder),
                fontPath = GameConfigManager.getGameFontAssetPath(ctx, gameFolder),
                colors = GameConfigManager.getGameColors(ctx, gameFolder)
            )
        }
        configCache[gameFolder] = bundle
        return bundle
    }

    private fun loadGameConfig(gameFolder: String) {
        _selectedGame.value = gameFolder
        val ctx = appContext ?: return

        viewModelScope.launch {
            val bundle = fetchGameBundle(ctx, gameFolder)
            if (_selectedGame.value != gameFolder) return@launch
            _availableStations.value = bundle.summaries
            _gameFontAssetPath.value = bundle.fontPath
            _gameColors.value = bundle.colors
        }
    }

    fun selectMenuGame(gameFolder: String) {
        _menuSelectedGame.value = gameFolder
        val ctx = appContext ?: return

        viewModelScope.launch {
            val bundle = fetchGameBundle(ctx, gameFolder)
            if (_menuSelectedGame.value != gameFolder) return@launch
            _menuStations.value = bundle.summaries
            _menuFontAssetPath.value = bundle.fontPath
            _menuColors.value = bundle.colors

            val preferredId = if (gameFolder.equals(GameConfigManager.DEFAULT_GAME_FOLDER, ignoreCase = true)) {
                bundle.summaries.firstOrNull { it.id == "k-dst" }?.id
            } else {
                null
            }
            _menuSelectedStationId.value = preferredId ?: bundle.summaries.firstOrNull()?.id
        }
    }

    fun selectMenuStation(stationId: String) {
        _menuSelectedStationId.value = stationId
    }

    fun tuneIn(gameFolder: String, stationId: String) {
        loadGameConfig(gameFolder)
        _activeStationId.value = stationId
        _hasTunedOnce.value = true
        _showMainMenu.value = false

        val command = SessionCommand("TUNE_STATION", Bundle.EMPTY)
        val args = Bundle().apply {
            putString("GAME_FOLDER", gameFolder)
            putString("STATION_ID", stationId)
        }
        controller?.sendCustomCommand(command, args)
    }

    fun openMainMenu() {
        val current = _selectedGame.value
        if (current.isNotEmpty() && current != _menuSelectedGame.value) {
            selectMenuGame(current)
        }
        _showMainMenu.value = true
    }

    fun returnToPlayer() {
        _showMainMenu.value = false
    }

    fun setStaticVolume(volume: Float) {
        _staticVolume.value = volume
        val command = SessionCommand("SET_STATIC_VOLUME", Bundle.EMPTY)
        val args = Bundle().apply { putFloat("VOLUME", volume) }
        controller?.sendCustomCommand(command, args)
    }

    private fun setupPlayerListener() {
        val player = controller ?: return

        _isPlaying.value = player.isPlaying
        val meta = player.mediaMetadata
        if (player.isPlaying || !meta.artist.isNullOrBlank()) {
            _hasTunedOnce.value = true
            _showMainMenu.value = false
            _isAppLoading.value = false
            _currentTrackTitle.value = meta.title?.toString() ?: "Sintonizando..."
            _stationName.value = meta.artist?.toString() ?: "Sintonizando..."
            _iconPath.value = meta.extras?.getString("icon_path")
            _frequency.value = meta.subtitle?.toString() ?: "---"
        }

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
            }

            override fun onMediaMetadataChanged(metadata: MediaMetadata) {
                val title = metadata.title?.toString()
                val artist = metadata.artist?.toString()
                if (!title.isNullOrBlank() || !artist.isNullOrBlank()) {
                    _hasTunedOnce.value = true
                }
                _currentTrackTitle.value = title ?: "Sintonizando..."
                _stationName.value = artist ?: "Rádio"
                _iconPath.value = metadata.extras?.getString("icon_path")
                _frequency.value = metadata.subtitle?.toString() ?: "100.0 FM"
            }
        })
    }

    fun switchGame(gameFolder: String) {
        if (gameFolder == _selectedGame.value) return
        loadGameConfig(gameFolder)
        _activeStationId.value = null

        val command = SessionCommand("SWITCH_GAME", Bundle.EMPTY)
        val args = Bundle().apply { putString("GAME_FOLDER", gameFolder) }
        controller?.sendCustomCommand(command, args)
    }

    fun switchStation(stationId: String) {
        _activeStationId.value = stationId
        _hasTunedOnce.value = true
        val command = SessionCommand("SWITCH_STATION", Bundle.EMPTY)
        val args = Bundle().apply { putString("STATION_ID", stationId) }
        controller?.sendCustomCommand(command, args)
    }

    fun toggleStatic() {
        val newValue = !_isStaticEnabled.value
        _isStaticEnabled.value = newValue

        val command = SessionCommand("SET_STATIC_ENABLED", Bundle.EMPTY)
        val args = Bundle().apply { putBoolean("ENABLED", newValue) }
        controller?.sendCustomCommand(command, args)
    }

    fun togglePlayPause() {
        val player = controller ?: return
        if (player.isPlaying) player.pause() else player.play()
    }

    fun skipNext() {
        val command = SessionCommand("SKIP_NEXT", Bundle.EMPTY)
        controller?.sendCustomCommand(command, Bundle.EMPTY)
    }

    override fun onCleared() {
        super.onCleared()
        controllerFuture?.let {
            MediaController.releaseFuture(it)
        }
    }
}
