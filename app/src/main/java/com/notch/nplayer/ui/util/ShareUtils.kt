package com.notch.nplayer.ui.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.notch.nplayer.data.local.SongEntity

/** Comparte una pista con cualquier app (WhatsApp, Drive, correo…). */
fun shareSong(context: Context, song: SongEntity) {
    val uri = Uri.parse(song.uri)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = song.mimeType.ifBlank { "audio/*" }
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, song.title)
        putExtra(Intent.EXTRA_TEXT, "${song.title} — ${song.artist}")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(
        Intent.createChooser(send, "Compartir «${song.title}»").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        },
    )
}
