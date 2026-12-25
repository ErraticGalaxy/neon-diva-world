package com.erraticgalaxy.supermikubros

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import com.erraticgalaxy.supermikubros.data.SaveSlotManager
import com.erraticgalaxy.supermikubros.game.PowerState
import com.erraticgalaxy.supermikubros.model.PlayableCharacter
import com.erraticgalaxy.supermikubros.ui.CharacterSelectActivity
import com.erraticgalaxy.supermikubros.ui.DivaShopActivity
import com.erraticgalaxy.supermikubros.ui.GameActivity
import com.erraticgalaxy.supermikubros.ui.MainMenuActivity
import com.erraticgalaxy.supermikubros.ui.SaveSlotsActivity
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ActivitySmokeTest {

    private fun collectButtons(root: View, out: MutableList<Button>) {
        if (root is Button) out.add(root)
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                collectButtons(root.getChildAt(i), out)
            }
        }
    }

    private fun measureAndLayout(activity: android.app.Activity, w: Int = 1920, h: Int = 1080) {
        val root = activity.window.decorView
        val ws = View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY)
        val hs = View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        root.measure(ws, hs)
        root.layout(0, 0, w, h)
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(bmp))
    }

    @Test
    fun mainMenuAndLoadSaveSlotFlowDoesNotCrash() {
        val app = RuntimeEnvironment.getApplication()
        val saves = SaveSlotManager(app)
        saves.createNewSave(1, PlayableCharacter.TETO, 3)
        saves.updateFromGameplay(1, PlayableCharacter.TETO, 4, 9500, 30, 4, PowerState.DIVA_FIRE, true, 0b101)

        val menu = Robolectric.buildActivity(MainMenuActivity::class.java).create().start().resume().get()
        measureAndLayout(menu)

        val loadIntent = Intent(app, SaveSlotsActivity::class.java).apply {
            putExtra(SaveSlotsActivity.EXTRA_MODE, SaveSlotsActivity.MODE_LOAD)
        }
        val loadAct = Robolectric.buildActivity(SaveSlotsActivity::class.java, loadIntent).create().start().resume().get()
        measureAndLayout(loadAct)

        val buttons = mutableListOf<Button>()
        collectButtons(loadAct.window.decorView, buttons)
        val loadBtn = buttons.firstOrNull { it.text.toString().contains("LOAD") }
        assertTrue("Expected a LOAD button on SaveSlotsActivity", loadBtn != null)
        loadBtn!!.performClick()

        val gameIntent = Intent(app, GameActivity::class.java).apply {
            putExtra(GameActivity.EXTRA_SAVE_SLOT_ID, 1)
            putExtra(GameActivity.EXTRA_LEVEL_INDEX, 5)
            putExtra(GameActivity.EXTRA_RESUME_SAVE, true)
        }
        val gameAct = Robolectric.buildActivity(GameActivity::class.java, gameIntent).create().start().resume().get()
        measureAndLayout(gameAct)
    }

    @Test
    fun characterSelectFlowDoesNotCrash() {
        val charAct = Robolectric.buildActivity(CharacterSelectActivity::class.java).create().start().resume().get()
        measureAndLayout(charAct)
        // Click every clickable card in the scroll grid
        fun clickCards(v: View) {
            if (v.isClickable && v !is Button) {
                v.performClick()
            }
            if (v is ViewGroup) {
                for (i in 0 until v.childCount) clickCards(v.getChildAt(i))
            }
        }
        clickCards(charAct.window.decorView)
        measureAndLayout(charAct)
    }

    @Test
    fun divaShopAndNewMiniGamesDoNotCrash() {
        val shopAct = Robolectric.buildActivity(DivaShopActivity::class.java).create().start().resume().get()
        measureAndLayout(shopAct)
        val buttons = mutableListOf<Button>()
        collectButtons(shopAct.window.decorView, buttons)
        buttons.filter { it.text.toString().contains("LOOKS") || it.text.toString().contains("DYES") || it.text.toString().contains("TRAILS") || it.text.toString().contains("THEMES") }
            .forEach {
                it.performClick()
                measureAndLayout(shopAct)
            }

        val app = RuntimeEnvironment.getApplication()
        val hub = Robolectric.buildActivity(com.erraticgalaxy.supermikubros.ui.MiniGamesActivity::class.java).create().start().resume().get()
        measureAndLayout(hub)

        val drawAct = Robolectric.buildActivity(com.erraticgalaxy.supermikubros.ui.DivaDrawingActivity::class.java).create().start().resume().get()
        measureAndLayout(drawAct)

        for (kind in listOf(
            com.erraticgalaxy.supermikubros.ui.MiniGameKind.CARD_MATCH,
            com.erraticgalaxy.supermikubros.ui.MiniGameKind.WHACK_PLANT,
            com.erraticgalaxy.supermikubros.ui.MiniGameKind.MELODY_MEMORY
        )) {
            val intent = Intent(app, com.erraticgalaxy.supermikubros.ui.MiniGamePlayActivity::class.java).apply {
                putExtra(com.erraticgalaxy.supermikubros.ui.MiniGamePlayActivity.EXTRA_GAME_ID, kind.id)
            }
            val act = Robolectric.buildActivity(com.erraticgalaxy.supermikubros.ui.MiniGamePlayActivity::class.java, intent).create().start().resume().get()
            measureAndLayout(act)
        }
    }
}
