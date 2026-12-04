package to.wim.player.ui

// The app's back stack as plain Kotlin, so it is unit tested (BackStackTest). The stack is a list
// of keys, which is what gets saved across rotation and process death.

enum class Screen { GENERATOR, PREVIEW, QUEUE, SETTINGS, DEBUG }

/** The pages of Settings, in the order of the list that opens them. */
enum class SettingsPage {
    Spotify,
    ListenBrainz,
    Playlist,
    Appearance,
    ;

    companion object {
        /** The page saved under [name], or null when a newer or older version saved another name. */
        fun fromName(name: String): SettingsPage? = entries.firstOrNull { it.name == name }
    }
}

private const val PagePrefix = "SETTINGS/"

/** One entry of the back stack. */
sealed interface Destination {
    /** What the stack saves for this entry. */
    val key: String

    /** How far from the start screen this entry is: a higher one opens "forward". */
    val order: Int

    data class Top(
        val screen: Screen,
    ) : Destination {
        override val key: String get() = screen.name
        override val order: Int get() = screen.ordinal * 2
    }

    /** One page of Settings, opened from the list in [Screen.SETTINGS]. */
    data class Page(
        val page: SettingsPage,
    ) : Destination {
        override val key: String get() = PagePrefix + page.name
        override val order: Int get() = Screen.SETTINGS.ordinal * 2 + 1
    }

    companion object {
        val Start: Destination = Top(Screen.GENERATOR)

        /** The entry saved as [key], or null when this version has no such screen or page. */
        fun fromKey(key: String): Destination? =
            if (key.startsWith(PagePrefix)) {
                SettingsPage.fromName(key.removePrefix(PagePrefix))?.let { Page(it) }
            } else {
                Screen.entries.firstOrNull { it.name == key }?.let { Top(it) }
            }
    }
}

/** The back stack: saved keys, with the start screen at the bottom. */
object BackStack {
    val Initial: List<String> = listOf(Destination.Start.key)

    /** The start screen with [destination] on top of it. */
    fun startWith(destination: Destination): List<String> = push(Initial, destination)

    /** Opens [destination]. A screen that is already on the stack moves to the top. */
    fun push(
        stack: List<String>,
        destination: Destination,
    ): List<String> = stack.filterNot { it == destination.key } + destination.key

    /** Goes back one screen. The start screen stays. */
    fun pop(stack: List<String>): List<String> = if (stack.size > 1) stack.dropLast(1) else stack

    /** The screen on top. A key this version doesn't know shows the start screen. */
    fun current(stack: List<String>): Destination = stack.lastOrNull()?.let(Destination::fromKey) ?: Destination.Start
}
