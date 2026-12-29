package com.sqftware.gamenight.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

private val Context.clipboard get() = getSystemService(ClipboardManager::class.java)

fun Context.copiedText(): String = clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()

/** Says nothing of it, since Android does. */
fun Context.copy(text: String) = clipboard.setPrimaryClip(ClipData.newPlainText(null, text))
