package com.example.radioplayer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette
import com.example.radioplayer.ui.components.DialStationSelector
import com.example.radioplayer.ui.components.GtaCanvasSkipNextIcon
import com.example.radioplayer.ui.components.GtaText
import com.example.radioplayer.ui.components.RadialStationSelector
import com.example.radioplayer.ui.components.SignalBarsIndicator
import com.example.radioplayer.ui.components.StickerImage
import com.example.radioplayer.ui.components.parseHexColorOrDefault
import com.example.radioplayer.ui.components.rememberAssetBitmap
import com.example.radioplayer.ui.theme.rememberGameFont
import com.example.radioplayer.viewmodel.RadioViewModel
import kotlin.math.roundToInt

/** Tela principal do player: HUD temático com controles de reprodução, ruído e seletor de estação. */
@Composable
fun PlayerScreen(viewModel: RadioViewModel) {
    BackHandler { viewModel.openMainMenu() }

    val isPlaying by viewModel.isPlaying.collectAsState()
    val trackTitle by viewModel.currentTrackTitle.collectAsState()
    val stationName by viewModel.stationName.collectAsState()
    val iconPath by viewModel.iconPath.collectAsState()
    val availableStations by viewModel.availableStations.collectAsState()
    val availableGames by viewModel.availableGames.collectAsState()
    val selectedGame by viewModel.selectedGame.collectAsState()
    val frequency by viewModel.frequency.collectAsState()
    val isStaticEnabled by viewModel.isStaticEnabled.collectAsState()
    val staticVolume by viewModel.staticVolume.collectAsState()
    val gameFontAssetPath by viewModel.gameFontAssetPath.collectAsState()
    val gameColors by viewModel.gameColors.collectAsState()

    var showStationsDialog by remember { mutableStateOf(false) }
    var showGameDropdown by remember { mutableStateOf(false) }
    var dominantColor by remember { mutableStateOf(Color(0xFF141821)) }

    val context = LocalContext.current
    val gameFont = rememberGameFont(context, gameFontAssetPath)
    val mainTextColor = remember(gameColors.textColorHex) {
        parseHexColorOrDefault(gameColors.textColorHex, Color.White)
    }
    val accentColor = remember(gameColors.accentColorHex) {
        parseHexColorOrDefault(gameColors.accentColorHex, Color(0xFFFFD700))
    }

    val bitmap = rememberAssetBitmap(iconPath)

    LaunchedEffect(bitmap) {
        if (bitmap != null) {
            val androidBitmap = bitmap.asAndroidBitmap()
            Palette.from(androidBitmap).generate { palette ->
                val extracted = palette?.darkMutedSwatch?.rgb
                    ?: palette?.mutedSwatch?.rgb
                    ?: palette?.dominantSwatch?.rgb
                dominantColor = if (extracted != null) Color(extracted) else Color(0xFF141821)
            }
        } else {
            dominantColor = Color(0xFF141821)
        }
    }

    val animatedDominant by animateColorAsState(
        targetValue = dominantColor,
        animationSpec = tween(durationMillis = 900),
        label = "BgColorAnimation"
    )
    val animatedAccent by animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(durationMillis = 500),
        label = "AccentColorAnimation"
    )

    val haloAlpha = if (isPlaying) {
        val pulseTransition = rememberInfiniteTransition(label = "haloPulse")
        pulseTransition.animateFloat(
            initialValue = 0.20f,
            targetValue = 0.42f,
            animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "haloAlpha"
        ).value
    } else {
        0.12f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF07080B))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        animatedDominant.copy(alpha = 0.72f),
                        Color(0xFF0B0D12),
                        Color(0xFF060709)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top HUD Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.45f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .clickable { viewModel.openMainMenu() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GridView,
                            contentDescription = "Main Menu",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "MENU",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    }
                }

                if (availableGames.size > 1) {
                    GameSelectorDropdown(
                        selectedGame = selectedGame,
                        availableGames = availableGames,
                        expanded = showGameDropdown,
                        onExpandedChange = { showGameDropdown = it },
                        onGameSelected = { viewModel.switchGame(it) },
                        accentColor = animatedAccent,
                        mainTextColor = mainTextColor,
                        gameFont = gameFont
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = if (isPlaying) animatedAccent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.08f),
                    modifier = Modifier.border(
                        1.dp,
                        if (isPlaying) animatedAccent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.15f),
                        CircleShape
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(if (isPlaying) animatedAccent else Color.Gray, CircleShape)
                        )
                        Text(
                            text = if (isPlaying) "ON AIR" else "PAUSED",
                            color = if (isPlaying) animatedAccent else Color.White.copy(alpha = 0.65f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        )
                    }
                }
            }

            // Center Hero: Artwork + Station Info + Now Playing Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(256.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    animatedAccent.copy(alpha = if (isPlaying) haloAlpha else 0.12f),
                                    Color.Transparent
                                )
                            )
                        )
                        .clickable { showStationsDialog = true },
                    contentAlignment = Alignment.Center
                ) {
                    if (bitmap != null) {
                        StickerImage(
                            bitmap = bitmap,
                            contentDescription = "Logo da $stationName",
                            borderWidth = 5.dp,
                            modifier = Modifier.size(220.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(190.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF151821))
                                .border(2.dp, animatedAccent.copy(alpha = 0.4f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = animatedAccent,
                                modifier = Modifier.size(54.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.42f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .border(1.dp, animatedAccent.copy(alpha = 0.35f), CircleShape)
                        .clickable { showStationsDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = animatedAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = frequency,
                            color = animatedAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "• SWITCH STATION",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                GtaText(
                    text = stationName,
                    fillColor = mainTextColor,
                    fontSize = 34.sp,
                    strokeWidth = 10f,
                    fontFamily = gameFont,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Now Playing Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.46f),
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .border(1.dp, animatedAccent.copy(alpha = 0.30f), RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SignalBarsIndicator(isActive = isPlaying, color = animatedAccent)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "NOW PLAYING",
                                color = animatedAccent.copy(alpha = 0.85f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp
                            )
                            Text(
                                text = trackTitle,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = gameFont,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Start
                            )
                        }
                    }
                }
            }

            // Bottom Controls & Static Panel
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PlaybackControls(
                    isPlaying = isPlaying,
                    isStaticEnabled = isStaticEnabled,
                    accentColor = animatedAccent,
                    onToggleStatic = { viewModel.toggleStatic() },
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onSkipNext = { viewModel.skipNext() }
                )

                AnimatedVisibility(
                    visible = isStaticEnabled,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Black.copy(alpha = 0.44f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp)
                            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "SIGNAL STATIC",
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.1.sp
                                )
                                Text(
                                    text = "${(staticVolume * 100).roundToInt()}%",
                                    color = animatedAccent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = staticVolume * 100f,
                                onValueChange = { viewModel.setStaticVolume(it / 100f) },
                                valueRange = 0f..100f,
                                steps = 9,
                                colors = SliderDefaults.colors(
                                    thumbColor = animatedAccent,
                                    activeTrackColor = animatedAccent,
                                    inactiveTrackColor = animatedAccent.copy(alpha = 0.25f),
                                    activeTickColor = Color.Black.copy(alpha = 0.4f),
                                    inactiveTickColor = Color.Transparent
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }

    if (showStationsDialog) {
        if (gameColors.stationSelectorStyle == "list") {
            DialStationSelector(
                stations = availableStations,
                accentColor = animatedAccent,
                gameFont = gameFont,
                onStationSelected = { stationId -> viewModel.switchStation(stationId) },
                onDismiss = { showStationsDialog = false }
            )
        } else {
            RadialStationSelector(
                stations = availableStations,
                currentStationName = stationName,
                accentColor = animatedAccent,
                gameFont = gameFont,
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
    onGameSelected: (String) -> Unit,
    accentColor: Color,
    mainTextColor: Color,
    gameFont: FontFamily
) {
    Box(
        modifier = Modifier.wrapContentSize(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .clip(CircleShape)
                .clickable { onExpandedChange(true) }
                .border(1.5.dp, accentColor.copy(alpha = 0.8f), CircleShape),
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.5f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(accentColor, CircleShape)
                )
                Text(
                    text = selectedGame,
                    color = mainTextColor,
                    fontSize = 12.sp,
                    fontFamily = gameFont,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = "Selecionar jogo",
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            modifier = Modifier
                .background(Color(0xFF121212))
                .border(1.dp, accentColor.copy(alpha = 0.6f), MaterialTheme.shapes.medium)
        ) {
            availableGames.forEach { game ->
                val isSelected = game == selectedGame
                DropdownMenuItem(
                    text = {
                        Text(
                            text = game,
                            color = if (isSelected) accentColor else Color.White,
                            fontFamily = gameFont,
                            fontSize = 15.sp
                        )
                    },
                    onClick = {
                        onGameSelected(game)
                        onExpandedChange(false)
                    },
                    modifier = Modifier.background(
                        if (isSelected) accentColor.copy(alpha = 0.15f) else Color.Transparent
                    )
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
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Button(
            onClick = onToggleStatic,
            modifier = Modifier
                .size(58.dp)
                .border(
                    width = 2.dp,
                    color = if (isStaticEnabled) accentColor else Color.White.copy(alpha = 0.2f),
                    shape = CircleShape
                ),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isStaticEnabled) accentColor.copy(alpha = 0.22f) else Color(0xFF151821)
            ),
            contentPadding = PaddingValues(0.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = if (isStaticEnabled) "Desligar ruído estático" else "Ligar ruído estático",
                tint = if (isStaticEnabled) accentColor else Color.White.copy(alpha = 0.5f),
                modifier = Modifier.size(26.dp)
            )
        }

        Button(
            onClick = onTogglePlayPause,
            modifier = Modifier
                .size(78.dp)
                .border(width = 3.dp, color = Color.Black, shape = CircleShape),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
            contentPadding = PaddingValues(0.dp)
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pausar" else "Tocar",
                tint = Color.Black,
                modifier = Modifier.size(42.dp)
            )
        }

        Surface(
            shape = CircleShape,
            color = Color(0xFF151821),
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .border(2.dp, accentColor.copy(alpha = 0.6f), CircleShape)
                .clickable(onClick = onSkipNext)
        ) {
            Box(contentAlignment = Alignment.Center) {
                GtaCanvasSkipNextIcon(
                    contentDescription = "Avançar",
                    iconSize = 28.dp,
                    fillColor = accentColor,
                    outlineStrokeWidth = 5.dp
                )
            }
        }
    }
}
