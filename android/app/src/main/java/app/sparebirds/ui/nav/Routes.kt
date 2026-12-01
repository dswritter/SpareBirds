package app.sparebirds.ui.nav

object Routes {
    const val NOT_CONFIGURED = "not-configured"
    const val AUTH = "auth"
    const val PREFS = "prefs/{mode}"
    fun prefs(onboarding: Boolean) = "prefs/" + if (onboarding) "onboarding" else "edit"
    const val EXPLORE = "explore"
    const val MY_SLOTS = "my-slots"
    const val POST = "post"
    const val COMMUNITY = "community"
    const val PROFILE = "profile"
    const val SLOT = "slot/{id}"
    fun slot(id: String) = "slot/$id"
    const val POSTED = "posted/{id}"
    fun posted(id: String) = "posted/$id"
    const val GALLERY = "gallery"
    const val GALLERY_ITEM = "gallery/{i}"

    val tabs = setOf(EXPLORE, MY_SLOTS, COMMUNITY, PROFILE)
}
