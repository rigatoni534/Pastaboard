package com.rigatoni534.pastaboard

/** Pastaboard Lite: the stable app rebuilt for Android 6 and up, numbered v1, v2, ... */
object AppChannel {
    val lite: Boolean = BuildConfig.CHANNEL == "lite"

    /** The stable version this build is based on, e.g. "1.0.1". Modules check compatibility against it. */
    const val baseVersion: String = BuildConfig.BASE_VERSION

    /** Lite releases are tagged like this, followed by the number ("lite-v3"). */
    const val liteTagPrefix = "lite-v"
}
