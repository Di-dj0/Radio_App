# Project configuration (post-refactor)

RadioPlayer
    /manager
        RadioStationFactory.kt      # monta RadioStation a partir dos assets (só isso)
        SpecialTrackBuilder.kt      # monta faixas compostas: música especial GTA, news block, radio hello
        AudioDurationProbe.kt       # descobre duração de um arquivo de áudio (MediaMetadataRetriever)
        GameConfigManager.kt        # descoberta de jogos + leitura de general/config.json (cores, fonte, seletor)
        RadioPlaybackManager.kt     # decide a ORDEM de reprodução (fila de próximas faixas)
    /models
        AudioTrack.kt               # + propriedades de classificação (isMusicTrack, isJingleTrack, etc.)
        AudioType.kt
        GameColors.kt
        RadioStation.kt
    /player
        PlaybackDeck.kt             # encapsula 1 ExoPlayer + seus próprios jobs de fade in/out
        DualDeckEngine.kt           # dono dos 2 decks (A/B), troca de deck ativo, estratégia de fade por tipo
        StaticNoiseEngine.kt        # ruído estático ambiente + efeito de crepitar
        CrossfadeScheduler.kt       # loop de decisão "quando" cruzar/avançar (via interface CrossfadeListener)
        SegmentSequencer.kt         # monta a sequência de arquivos de faixas compostas (puro, sem Android)
        MediaItemFactory.kt         # resolve título/artista + monta MediaItem(s) com metadata
        ArtworkProvider.kt          # carrega/comprime/cacheia o ícone da estação (p/ Binder IPC)
        AssetUriUtil.kt             # helper assetUri()
    /service
        RadioMediaService.kt        # orquestrador: liga manager + player + Android (MediaSessionService)
        RadioSessionCallback.kt     # traduz SessionCommand customizado -> RadioSessionActions
    /ui
        /components
            GtaText.kt
            StickerImage.kt
            GtaCanvasSkipNextIcon.kt
            RadialStationSelector.kt
            StationListDialog.kt
        /screens
            PlayerScreen.kt         # só observa o ViewModel e compõe os componentes acima
        /theme
            Color.kt
            GameFont.kt             # rememberGameFont(), extraído de PlayerScreen.kt
            Theme.kt
            Type.kt
        MainActivity.kt
    /viewmodel
        RadioViewModel.kt           # usa GameConfigManager p/ jogos/cores/fonte, RadioStationFactory p/ estações
