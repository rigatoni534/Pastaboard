package com.rigatoni534.pastaboard

/** Which build this is. This branch is the Google Play app, so [experimental] is always false here. */
object AppChannel {
    val experimental: Boolean = BuildConfig.CHANNEL == "experimental"

    /** The stable version this build is based on, e.g. "1.0.0". Modules see it as Pastaboard's version. */
    const val baseVersion: String = BuildConfig.BASE_VERSION

    /** The version people see, e.g. "2.0.0". */
    const val displayVersion: String = BuildConfig.VERSION_NAME
}
