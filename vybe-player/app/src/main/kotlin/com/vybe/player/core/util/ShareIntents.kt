package com.vybe.player.core.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.vybe.player.data.db.MediaEntity

/**
 * Builds system share intents for one or many items.
 *
 * Safety notes that matter:
 *  - We grant FLAG_GRANT_READ_URI_PERMISSION only; the receiving app can read the file,
 *    not write it and not enumerate the provider.
 *  - We cap the batch: `EXTRA_STREAM` rides in the Binder transaction, and 100+ URIs will
 *    throw TransactionTooLargeException.
 *  - Unparseable URIs are dropped instead of producing a crash-on-share.
 */
fun Context.shareIntentFor(items: List<MediaEntity>): Intent? {
    val uris = items.mapNotNull { runCatching { Uri.parse(it.uri) }.getOrNull() }
    if (uris.isEmpty()) return null

    return when {
        uris.size == 1 -> Intent(Intent.ACTION_SEND).apply {
            type = items.first().mimeType
            putExtra(Intent.EXTRA_STREAM, uris.first())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        else -> {
            val capped = uris.take(MAX_SHARE_ITEMS)
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = if (items.all { it.isAudio }) "audio/*" else "video/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(capped))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }
}

private const val MAX_SHARE_ITEMS = 100
