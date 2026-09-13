package com.example.radioplayer.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import androidx.palette.graphics.Palette
import com.example.radioplayer.ui.components.DialStationSelector
import com.example.radioplayer.ui.components.GtaCanvasSkipNextIcon
import com.example.radioplayer.ui.components.GtaText
import com.example.radioplayer.ui.components.RadialStationSelector
import com.example.radioplayer.ui.components.StationListDialog
import com.example.radioplayer.ui.components.StickerImage
import com.example.radioplayer.ui.theme.rememberGameFont
import com.example.radioplayer.viewmodel.RadioViewModel

private fun parseHexColorOrDefault(hex: String, default: Color): Color {
    return try {
        Color(hex.toColorInt())
    } catch (e: Exception) {
        default
    }
}

/** Tela principal do player. Responsável só por observar o ViewModel e compor os componentes visuais. */
@Composable
fun PlayerScreen(viewModel: RadioViewModel) {

    val isPlaying by viewModel.isPlaying.collectAsState()
    val trackTitle by viewModel.currentTrackTitle.collectAsState()
    val stationName by viewModel.stationName.collectAsState()
    val iconPath by viewModel.iconPath.collectAsState()
    val availableStations by viewModel.availableStations.collectAsState()
    val availableGames by viewModel.availableGames.collectAsState()
    val selectedGame by viewModel.selectedGame.collectAsState()
    var showStationsDialog by remember { mutableStateOf(false) }
    var showGameDropdown by remember { mutableStateOf(false) }
    val frequency by viewModel.frequency.collectAsState()
    val isStaticEnabled by viewModel.isStaticEnabled.collectAsState()
    val gameFontAssetPath by viewModel.gameFontAssetPath.collectAsState()
    val gameColors by viewModel.gameColors.collectAsState()
    var dominantColor by remember { mutableStateOf(Color(0xFF121212)) }

    val context = LocalContext.current
    val gameFont = rememberGameFont(context, gameFontAssetPath)

    val mainTextColor = remember(gameColors.textColorHex) { parseHexColorOrDefault(gameColors.textColorHex, Color.White) }
    val accentColor = remember(gameColors.accentColorHex) { parseHexColorOrDefault(gameColors.accentColorHex, Color(0xFFFFD700)) }

    val bitmap = remember(iconPath) {
        iconPath?.let { path ->
            try {
                context.assets.open(path).use { BitmapFactory.decodeStream(it) }.asImageBitmap()
            } catch (e: Exception) {
                null
            }
        }
    }

    LaunchedEffect(bitmap) {
        if (bitmap != null) {
            val androidBitmap = bitmap.asAndroidBitmap()
            Palette.from(androidBitmap).generate { palette ->
                val extractedColor = palette?.darkMutedSwatch?.rgb ?: palette?.dominantSwatch?.rgb
                dominantColor = if (extractedColor != null) {
                    Color(extractedColor).copy(alpha = 0.65f)
                } else {
                    Color(0xFF121212)
                }
            }
        } else {
            dominantColor = Color(0xFF121212)
        }
    }

    val animatedBackgroundColor by animateColorAsState(
        targetValue = dominantColor,
        animationSpec = tween(durationMillis = 1000),
        label = "BgColorAnimation"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(animatedBackgroundColor)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        if (availableGames.size > 1) {
            GameSelectorDropdown(
                selectedGame = selectedGame,
                availableGames = availableGames,
                expanded = showGameDropdown,
                onExpandedChange = { showGameDropdown = it },
                onGameSelected = { viewModel.switchGame(it) }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {

            if (bitmap != null) {
                StickerImage(
                    bitmap = bitmap,
                    contentDescription = "Logo da $stationName",
                    borderWidth = 6.dp,
                    modifier = Modifier
                        .size(250.dp)
                        .clickable { showStationsDialog = true }
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(250.dp)
                        .background(Color.DarkGray)
                        .clickable { showStationsDialog = true }
                )
            }

            Spacer(modifier = Modifier.height(48.dp))

            GtaText(text = stationName, fillColor = mainTextColor, fontSize = 42.sp, strokeWidth = 14f, fontFamily = gameFont)
            Spacer(modifier = Modifier.height(8.dp))
            GtaText(text = trackTitle, fillColor = accentColor, fontSize = 28.sp, strokeWidth = 10f, fontFamily = gameFont)
            Spacer(modifier = Modifier.height(5.dp))
            GtaText(text = frequency, fillColor = accentColor, fontSize = 22.sp, strokeWidth = 8f, fontFamily = gameFont)

            Spacer(modifier = Modifier.height(48.dp))

            PlaybackControls(
                isPlaying = isPlaying,
                isStaticEnabled = isStaticEnabled,
                accentColor = accentColor,
                onToggleStatic = { viewModel.toggleStatic() },
                onTogglePlayPause = { viewModel.togglePlayPause() },
                onSkipNext = { viewModel.skipNext() }
            )

            if (isStaticEnabled) {
                Spacer(modifier = Modifier.height(32.dp))
                val staticVolume by viewModel.staticVolume.collectAsState()
                Slider(
                    value = staticVolume * 100f,
                    onValueChange = { viewModel.setStaticVolume(it / 100f) },
                    valueRange = 0f..100f,
                    steps = 9,
                    colors = SliderDefaults.colors(
                        thumbColor = accentColor,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = accentColor.copy(alpha = 0.3f),
                        activeTickColor = Color.Black.copy(alpha = 0.5f),
                        inactiveTickColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth(0.75f)
                )
            }
        }
    }

    if (showStationsDialog) {
        if (gameColors.stationSelectorStyle == "list") {
            DialStationSelector(
                stations = availableStations,
                accentColor = accentColor,
                onStationSelected = { stationId -> viewModel.switchStation(stationId) },
                onDismiss = { showStationsDialog = false }
            )
        } else {
            RadialStationSelector(
                stations = availableStations,
                currentStationName = stationName,
                accentColor = accentColor,
                onStationSelected = { viewModel.switchStation(it) },
                onDismiss = { showStationsDialog = false }
            )
        }
    }
}

@Composable
private fun GameSelectorDropdown(
    selectedGame: String,
    availableGames: List<String>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onGameSelected: (String) -> Unit
) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        OutlinedButton(onClick = { onExpandedChange(true) }) {
            Text(text = selectedGame)
            Spacer(modifier = Modifier.width(4.dp))
            Icon(imageVector = Icons.Filled.ArrowDropDown, contentDescription = "Selecionar jogo")
        }

        DropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }) {
            availableGames.forEach { game ->
                DropdownMenuItem(
                    text = { Text(game) },
                    onClick = {
                        onGameSelected(game)
                        onExpandedChange(false)
                    }
                )
            }
        }
    }
}

@Composable
private fun PlaybackControls(
    isPlaying: Boolean,
    isStaticEnabled: Boolean,
    accentColor: Color,
    onToggleStatic: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(32.dp)
    ) {
        Button(
            onClick = onToggleStatic,
            modifier = Modifier.size(80.dp).border(width = 4.dp, color = Color.Black, shape = CircleShape),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
            contentPadding = PaddingValues(0.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.GraphicEq,
                contentDescription = if (isStaticEnabled) "Desligar ruído estático" else "Ligar ruído estático",
                tint = if (isStaticEnabled) Color.Black else Color.Gray,
                modifier = Modifier.size(34.dp)
            )
        }

        Button(
            onClick = onTogglePlayPause,
            modifier = Modifier.size(80.dp).border(width = 4.dp, color = Color.Black, shape = CircleShape),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
            contentPadding = PaddingValues(0.dp)
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "Pausar" else "Tocar",
                tint = Color.Black,
                modifier = Modifier.size(46.dp)
            )
        }

        IconButton(onClick = onSkipNext, modifier = Modifier.size(64.dp)) {
            GtaCanvasSkipNextIcon(
                contentDescription = "Avançar",
                iconSize = 48.dp,
                fillColor = accentColor,
                outlineStrokeWidth = 8.dp
            )
        }
    }
}