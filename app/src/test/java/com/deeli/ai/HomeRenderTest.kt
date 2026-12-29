package com.deeli.ai

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.graphics.asAndroidBitmap
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="w360dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeRenderTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    @Test fun render(){
        rule.onNodeWithText("Use typed commands").performScrollTo().performClick()
        rule.mainClock.advanceTimeBy(650)
        rule.waitForIdle()
        for(t in listOf("Battery","Weather","Network"))rule.onNodeWithText(t).assertIsDisplayed()
        for(t in listOf("Music","Study","Date","Journal","Memories"))rule.onNodeWithText(t).assertIsNotDisplayed()
        val bitmap=rule.runOnIdle{ val decor=rule.activity.window.decorView;Bitmap.createBitmap(decor.width,decor.height,Bitmap.Config.ARGB_8888).also{decor.draw(android.graphics.Canvas(it))} }
        val f=File("build/evidence/home.png")
        f.parentFile!!.mkdirs()
        f.outputStream().use{bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
    }

    @Test fun pages(){
        for((page,last) in listOf("Welcome" to "Battery → Unrestricted","Chat" to "Microphone","Scan" to "Ask a question","Controls" to "Power","Models" to "Choose voice and language","Account" to "Conversation preferences","Agent" to "VERIFIED ROUTES","Journal" to "Write a note","Reminders" to "Set a reminder","Commands" to "teach phrase: ujala = torch on","History" to "Keep the last 80 conversations","Self Check" to "Allow microphone test","Settings" to "Excluded apps, comma separated")){
            rule.onNodeWithContentDescription("Open navigation").performClick()
            rule.mainClock.advanceTimeBy(900)
            rule.onNode(hasText(page) and hasAnyAncestor(hasScrollAction()) and hasClickAction()).performScrollTo().performClick()
            rule.mainClock.advanceTimeBy(950)
            rule.onAllNodesWithText(last)[0].performScrollTo().assertIsDisplayed()
            println("Reached $page / $last")
        }
    }
    @Test fun offlineText(){
        val c=rule.activity
        android.provider.Settings.Global.putInt(c.contentResolver,android.provider.Settings.Global.AIRPLANE_MODE_ON,1)
        kotlinx.coroutines.runBlocking {
            val greeting=Brain.reply(c,"Assalam o alaikum")
            Assert.assertTrue(greeting.startsWith("Wa alaikum"))
            Assert.assertNotEquals(greeting,Brain.reply(c,"Assalam o alaikum"))
            Assert.assertEquals("Jawab: 72",Brain.reply(c,"18 x 4"))
            Brain.reply(c,"yaad rakho ke mera naam Ali hai")
            Assert.assertEquals("Aap ka naam Ali hai.",Brain.reply(c,"mera naam kya hai"))
            Assert.assertEquals("Your name is Ali.",Brain.reply(c,"what is my name"))
        }
    }
    @Test fun preserve(){
        val c=rule.activity
        AppPrefs.addMemory(c,"Lahore")
        AppPrefs.addJournal(c,"physics notes")
        AppPrefs.putBool(c,"female",true)
        AppPrefs.putBool(c,"local_v1",false)
        Migration.run(c)
        Assert.assertTrue(c.flag("female"))
        Assert.assertEquals("Lahore",AppPrefs.memories(c).last())
        Assert.assertEquals("physics notes",AppPrefs.journal(c).last())
        Assert.assertEquals("",Lab.mode)
    }
}
