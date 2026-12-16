package com.mingyu0401.magicbox.ui

data class FeatureLaunchOrigin(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val restingLeft: Float = left,
    val restingTop: Float = top,
    val restingWidth: Float = width,
    val restingHeight: Float = height,
    val hitLeft: Float = left,
    val hitTop: Float = top,
    val hitWidth: Float = width,
    val hitHeight: Float = height,
    val pressScale: Float = 1f,
    val gridLeft: Float = 0f,
    val gridTop: Float = 0f,
)
