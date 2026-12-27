package com.dailydua.tracker.platform

data class UpdateInfo(val release: Int, val version: String, val notes: List<String>, val url: String)

/** An iPhone cannot install an app from a link, so there is nothing to look for here. */
object Updates {
    const val SUPPORTED = false
    val version = ""
    val available: UpdateInfo? = null
    val later = 0
    val checking = false
    suspend fun check(context: AppContext, force: Boolean = false): Boolean = true
    fun notNow(context: AppContext) = Unit
    fun download(context: AppContext) = Unit
}
