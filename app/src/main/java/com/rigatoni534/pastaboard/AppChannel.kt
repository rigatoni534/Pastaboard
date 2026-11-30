package com.rigatoni534.pastaboard

/** Which build this is: the stable app, or Pastaboard Experimental (its own app, numbered v1, v2, ...). */
object AppChannel {
    val experimental: Boolean = BuildConfig.CHANNEL == "experimental"

    /** The stable version this build is based on, e.g. "1.0.0". Modules check compatibility against it. */
    const val baseVersion: String = BuildConfig.BASE_VERSION

    /** The version people see and updates compare: "1.0.0", or "v12" for Experimental. */
    const val displayVersion: String = BuildConfig.VERSION_NAME

    /** Releases for this channel are tagged like this, followed by the number ("experimental-v12"). */
    const val experimentalTagPrefix = "experimental-v"
}
