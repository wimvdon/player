package to.wim.player.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackStackTest {
    private val settings = Destination.Top(Screen.SETTINGS)
    private val spotify = Destination.Page(SettingsPage.Spotify)

    @Test
    fun `every settings page is found by its name`() {
        SettingsPage.entries.forEach { assertEquals(it, SettingsPage.fromName(it.name)) }
    }

    @Test
    fun `an unknown name gives no page`() {
        assertNull(SettingsPage.fromName("Gone"))
        assertNull(SettingsPage.fromName(""))
    }

    @Test
    fun `every screen and page comes back from its saved key`() {
        val all = Screen.entries.map { Destination.Top(it) } + SettingsPage.entries.map { Destination.Page(it) }
        all.forEach { assertEquals(it, Destination.fromKey(it.key)) }
        assertEquals(all.size, all.map { it.key }.toSet().size)
    }

    @Test
    fun `the keys of the screens are the ones older versions saved`() {
        assertEquals("GENERATOR", Destination.Start.key)
        assertEquals("SETTINGS", settings.key)
        assertEquals("SETTINGS/Spotify", spotify.key)
    }

    @Test
    fun `an unknown key gives no screen`() {
        assertNull(Destination.fromKey("SETTINGS/Gone"))
        assertNull(Destination.fromKey("SETTINGS_PAGE"))
        assertNull(Destination.fromKey(""))
    }

    @Test
    fun `the app starts on the generator`() {
        assertEquals(Destination.Start, BackStack.current(BackStack.Initial))
        assertEquals(Destination.Top(Screen.GENERATOR), Destination.Start)
    }

    @Test
    fun `opening a page and going back returns to the list of settings`() {
        var stack = BackStack.push(BackStack.Initial, settings)
        stack = BackStack.push(stack, spotify)
        assertEquals(spotify, BackStack.current(stack))
        stack = BackStack.pop(stack)
        assertEquals(settings, BackStack.current(stack))
        stack = BackStack.pop(stack)
        assertEquals(Destination.Start, BackStack.current(stack))
    }

    @Test
    fun `a page opened from the start screen goes back to the start screen`() {
        val stack = BackStack.startWith(spotify)
        assertEquals(listOf("GENERATOR", "SETTINGS/Spotify"), stack)
        assertEquals(Destination.Start, BackStack.current(BackStack.pop(stack)))
    }

    @Test
    fun `opening a screen that is already open moves it to the top`() {
        val stack = BackStack.push(BackStack.push(BackStack.push(BackStack.Initial, settings), spotify), settings)
        assertEquals(listOf("GENERATOR", "SETTINGS/Spotify", "SETTINGS"), stack)
    }

    @Test
    fun `the start screen stays when going back`() {
        assertEquals(BackStack.Initial, BackStack.pop(BackStack.Initial))
    }

    @Test
    fun `a saved stack this version cannot read shows the start screen`() {
        assertEquals(Destination.Start, BackStack.current(listOf("GENERATOR", "SETTINGS/Gone")))
        assertEquals(Destination.Start, BackStack.current(emptyList()))
    }

    @Test
    fun `screens further from the start open forward`() {
        val path = listOf(Destination.Start, Destination.Top(Screen.PREVIEW), Destination.Top(Screen.QUEUE), settings, spotify, Destination.Top(Screen.DEBUG))
        assertTrue(path.zipWithNext().all { (from, to) -> to.order > from.order })
    }
}
