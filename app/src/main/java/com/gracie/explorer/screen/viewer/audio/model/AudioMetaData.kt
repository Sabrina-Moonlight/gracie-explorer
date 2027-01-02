package com.gracie.explorer.screen.viewer.audio.model

import android.graphics.Bitmap
import com.gracie.explorer.App.Companion.globalClass
import com.gracie.explorer.R

data class AudioMetadata(
    val title: String = globalClass.getString(R.string.unknown_title),
    val artist: String = globalClass.getString(R.string.unknown_artist),
    val album: String = globalClass.getString(R.string.unknown_album),
    val duration: Long = 0L,
    val albumArt: Bitmap? = null
)