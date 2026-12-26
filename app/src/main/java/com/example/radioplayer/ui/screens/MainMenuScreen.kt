package com.example.radioplayer.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.radioplayer.models.GameColors
import com.example.radioplayer.models.RadioStationSummary
import com.example.radioplayer.ui.components.GtaText
import com.example.radioplayer.ui.components.SignalBarsIndicator
import com.example.radioplayer.ui.components.parseHexColorOrDefault
import com.example.radioplayer.ui.components.rememberAssetBitmap
import com.example.radioplayer.ui.theme.rememberGameFont
import com.example.radioplayer.viewmodel.RadioViewModel

@Composable
fun MainMenuScreen(viewModel: RadioViewModel) {
    val availableGames by viewModel.availableGames.collectAsState()
    val allGameColors by viewModel.allGameColors.collectAsState()
    val selectedGame by viewModel.menuSelectedGame.collectAsState()
    val selectedStationId by viewModel.menuSelectedStationId.collectAsState()
    val stations by viewModel.menuStations.collectAsState()
    val menuFontAssetPath by viewModel.menuFontAssetPath.collectAsState()
    val menuColors by viewModel.menuColors.collectAsState()

    val hasTunedOnce by viewModel.hasTunedOnce.collectAsState()
    val activeGameFolder by viewModel.selectedGame.collectAsState()
    val activeStationId by viewModel.activeStationId.collectAsState()
    val activeStationName by viewModel.stationName.collectAsState()
    val activeTrackTitle by viewModel.currentTrackTitle.collectAsState()
    val activeIconPath by viewModel.iconPath.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isImportingPack by viewModel.isImportingPack.collectAsState()
    val importBannerMessage by viewModel.importBannerMessage.collectAsState()

    val zipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importStationPack(uri)
    }

    val context = LocalContext.current
    val menuFont = rememberGameFont(context, menuFontAssetPath)
    val rawAccent = remember(menuColors.accentColorHex) {
        parseHexColorOrDefault(menuColors.accentColorHex, Color(0xFFFFD700))
    }
    val accentColor by animateColorAsState(
        targetValue = rawAccent,
        animationSpec = tween(450),
        label = "menuAccent"
    )

    val selectedStation = stations.firstOrNull { it.id == selectedStationId } ?: stations.firstOrNull()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF08090C))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.22f),
                        Color(0xFF0D0F14),
                        Color(0xFF07080B)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    GtaText(
                        text = "RADIO PLAYER",
                        fillColor = Color.White,
                        fontSize = 30.sp,
                        strokeWidth = 8f,
                        fontFamily = menuFont
                    )
                    Text(
                        text = "SELECT GAME & STATION",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.6.sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accentColor.copy(alpha = 0.16f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(1.dp, accentColor.copy(alpha = 0.5f), CircleShape)
                            .clickable(enabled = !isImportingPack) {
                                zipPickerLauncher.launch(
                                    arrayOf("application/zip", "application/x-zip-compressed", "*/*")
                                )
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (isImportingPack) {
                                CircularProgressIndicator(
                                    color = accentColor,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(14.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.FileUpload,
                                    contentDescription = "Import ZIP pack",
                                    tint = accentColor,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Text(
                                text = "IMPORT",
                                color = accentColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = accentColor.copy(alpha = 0.14f),
                        modifier = Modifier.border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Radio,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${stations.size}",
                                color = accentColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = importBannerMessage != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = importBannerMessage.orEmpty(),
                            color = Color.White,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.dismissImportBanner() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss",
                                tint = Color.White.copy(alpha = 0.75f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Game Selector Strip
            Text(
                text = "GAME",
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(availableGames) { game ->
                    val gameAccent = parseHexColorOrDefault(
                        allGameColors[game]?.accentColorHex ?: GameColors.DEFAULT_ACCENT_COLOR,
                        Color(0xFFFFD700)
                    )
                    GameChipCard(
                        gameName = game,
                        isSelected = game == selectedGame,
                        gameAccent = gameAccent,
                        onClick = { viewModel.selectMenuGame(game) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Station Grid Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "STATIONS",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp
                )
                if (selectedStation != null) {
                    Text(
                        text = selectedStation.frequency,
                        color = accentColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            // Stations Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                items(stations, key = { "${it.gameFolder}_${it.id}" }) { station ->
                    val isPreselected = station.id == selectedStation?.id
                    val isOnAir = hasTunedOnce &&
                        station.gameFolder == activeGameFolder &&
                        (station.id == activeStationId || station.name == activeStationName)
                    StationGridCard(
                        station = station,
                        isSelected = isPreselected,
                        isOnAir = isOnAir,
                        accentColor = accentColor,
                        fontFamily = menuFont,
                        onSelect = { viewModel.selectMenuStation(station.id) },
                        onDeleteImported = if (station.isImported) {
                            { viewModel.deleteImportedStation(station.gameFolder, station.id) }
                        } else {
                            null
                        }
                    )
                }
            }

            // Optional Now Playing Bar if returning from an active session
            if (hasTunedOnce) {
                Spacer(modifier = Modifier.height(8.dp))
                NowPlayingMiniBar(
                    stationName = activeStationName,
                    trackTitle = activeTrackTitle,
                    iconPath = activeIconPath,
                    isPlaying = isPlaying,
                    accentColor = accentColor,
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onOpenPlayer = { viewModel.returnToPlayer() }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Primary Tune In CTA
            Button(
                onClick = {
                    if (selectedGame.isNotEmpty() && selectedStation != null) {
                        viewModel.tuneIn(selectedGame, selectedStation.id)
                    }
                },
                enabled = selectedStation != null,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color.Black,
                    disabledContainerColor = Color.White.copy(alpha = 0.12f),
                    disabledContentColor = Color.White.copy(alpha = 0.4f)
                ),
                contentPadding = PaddingValues(vertical = 16.dp, horizontal = 20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (selectedStation != null) "TUNE IN • ${selectedStation.name.uppercase()}" else "SELECT A STATION",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    letterSpacing = 0.8.sp
                )
            }
        }
    }
}

@Composable
private fun GameChipCard(
    gameName: String,
    isSelected: Boolean,
    gameAccent: Color,
    onClick: () -> Unit
) {
    val bgColor = if (isSelected) gameAccent.copy(alpha = 0.18f) else Color(0xFF14161D)
    val borderColor = if (isSelected) gameAccent else Color.White.copy(alpha = 0.1f)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .border(if (isSelected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(gameAccent, CircleShape)
            )
            Text(
                text = gameName,
                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.72f),
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun StationGridCard(
    station: RadioStationSummary,
    isSelected: Boolean,
    isOnAir: Boolean,
    accentColor: Color,
    fontFamily: FontFamily,
    onSelect: () -> Unit,
    onDeleteImported: (() -> Unit)? = null
) {
    val bitmap = rememberAssetBitmap(station.iconPath)
    val scale by animateFloatAsState(if (isSelected) 1.02f else 1.0f, label = "cardScale")
    val cardBg = if (isSelected) Color(0xFF181C26) else Color(0xFF111319)
    val borderColor = when {
        isSelected -> accentColor
        isOnAir -> accentColor.copy(alpha = 0.55f)
        else -> Color.White.copy(alpha = 0.08f)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(18.dp))
            .background(cardBg)
            .border(if (isSelected) 2.dp else 1.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(onClick = onSelect)
            .padding(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isOnAir) {
                    Surface(
                        shape = CircleShape,
                        color = accentColor.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = "ON AIR",
                            color = accentColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (onDeleteImported != null) {
                        IconButton(
                            onClick = onDeleteImported,
                            modifier = Modifier.size(20.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove imported station",
                                tint = Color.White.copy(alpha = 0.6f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0A0B0E))
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) accentColor.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = station.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp)
                    )
                } else {
                    Text(
                        text = station.name.take(2).uppercase(),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = station.name,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = station.frequency,
                    color = if (isSelected) accentColor else Color.White.copy(alpha = 0.55f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun NowPlayingMiniBar(
    stationName: String,
    trackTitle: String,
    iconPath: String?,
    isPlaying: Boolean,
    accentColor: Color,
    onTogglePlayPause: () -> Unit,
    onOpenPlayer: () -> Unit
) {
    val bitmap = rememberAssetBitmap(iconPath)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF151821),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenPlayer)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = stationName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                    )
                } else {
                    Icon(Icons.Rounded.Radio, contentDescription = null, tint = accentColor)
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SignalBarsIndicator(isActive = isPlaying, color = accentColor)
                    Text(
                        text = stationName,
                        color = accentColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = trackTitle,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f))
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = accentColor
                )
            }
        }
    }
}
