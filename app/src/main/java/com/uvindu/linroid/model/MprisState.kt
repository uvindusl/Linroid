package com.uvindu.linroid.model

data class MprisState(
    val players: List<String> = emptyList(),
    val selectedPlayer: String? = null,
    val title: String = "",
    val artist: String = "",
    val isPlaying: Boolean = false,
    val volume: Int = 50,
    val systemSinkName: String? = null,
    val systemSinkLabel: String = "",
    val systemVolume: Int = 50,
    val systemMaxVolume: Int = 100,
    val albumArtUrl: String = "",
    val albumArtBytes: ByteArray? = null
)
