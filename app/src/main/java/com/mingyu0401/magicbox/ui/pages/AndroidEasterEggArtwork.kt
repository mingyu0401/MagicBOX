package com.mingyu0401.magicbox.ui.pages

import androidx.annotation.DrawableRes
import com.mingyu0401.magicbox.R

@DrawableRes
internal fun androidEasterEggArtwork(sdkInt: Int): Int? = when (sdkInt) {
    35 -> R.drawable.ic_android_easter_15
    36 -> R.drawable.ic_android_easter_16
    37 -> R.drawable.ic_android_easter_17
    else -> null
}
