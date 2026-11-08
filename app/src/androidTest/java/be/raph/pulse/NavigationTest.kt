package be.raph.pulse

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class NavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun searchPlaylistsSettingsAndBackRemainUsable() {
        compose.onNodeWithText("Recherche").performClick()
        compose.onNodeWithText("Titre, artiste ou album").performTextInput("inexistant-qa")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Aucun résultat").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Playlists").performClick()
        compose.onNodeWithText("Créer une playlist").performClick()
        compose.onNodeWithText("Nom").performTextInput("Playlist de validation")
        compose.onNodeWithText("Enregistrer").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Playlist de validation").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Playlist de validation").performClick()
        compose.onNodeWithText("Cette playlist est vide").assertIsDisplayed()
        compose.onNodeWithText("Renommer").performClick()
        compose.onNodeWithText("Nom").performTextReplacement("Playlist renommée")
        compose.onNodeWithText("Enregistrer").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Playlist renommée").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Playlist renommée").assertIsDisplayed()
        compose.onNodeWithText("Supprimer").performClick()
        compose.onNodeWithText("Annuler").performClick()
        compose.onNodeWithText("Playlist renommée").assertIsDisplayed()
        compose.onNodeWithContentDescription("Paramètres").performClick()
        compose.onNodeWithText("Retrouver la file au démarrage").assertIsDisplayed()
        compose.onNodeWithContentDescription("Retour").performClick()
        compose.onNodeWithText("Playlist renommée").assertIsDisplayed()
        compose.onNodeWithText("Supprimer").performClick()
        compose.onNode(hasText("Supprimer") and hasAnyAncestor(isDialog())).performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Créer une playlist").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Créer une playlist").assertIsDisplayed()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val directory = File(instrumentation.targetContext.getExternalFilesDir(null), "qa").apply { mkdirs() }
        instrumentation.uiAutomation.takeScreenshot().let { bitmap ->
            File(directory, "playlists.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
