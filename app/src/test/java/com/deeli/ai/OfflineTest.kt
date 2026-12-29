package com.deeli.ai

import org.junit.Test
import org.junit.Assert.*

class OfflineTest {
    @Test fun romanCommands(){
        assertEquals("whatsapp kholo", Roman.render("वॉट्सऐप खोलो"))
        assertEquals("battery kitni hai",Roman.render("बैटरी कितनी है"))
        assertEquals("screen dekho",Roman.render("स्क्रीन देखो"))
        assertEquals("bas",Roman.render("बस"))
        assertFalse(Roman.render("میں ٹھیک ہوں आप").any{it.code in 0x600..0x6ff || it.code in 0x900..0x97f})
    }
    @Test fun urduCommands(){
        assertEquals("whatsapp kholo",CommandEngine.normalizeCommand("واٹس ایپ کھولو"))
        assertEquals("screen dekho",CommandEngine.normalizeCommand("اسکرین دیکھو"))
        assertEquals("phone ki halat",CommandEngine.normalizeCommand("فون کی حالت"))
    }
    @Test fun spokenMath(){
        for(q in listOf("18 x 4","eighteen times four","atharah guna chaar",Roman.render("अट्ठारह गुना चार"))){
            assertEquals("Jawab: 72",CommandEngine.handleCalculator(Spoken.normalize(q))?.reply)
        }
        assertEquals("Jawab: 14",CommandEngine.handleCalculator("2+3*4")?.reply)
        assertNull(CommandEngine.handleCalculator("0300-1234567"))
    }
    @Test fun volume(){assertEquals("set volume to 40 percent",Spoken.normalize("set volume to forty percent"))}
    @Test fun injectionGuard(){
        assertFalse(JarvisGuard.isScreenLookCommand("someone said screen dekho"))
        assertTrue(JarvisGuard.isScreenLookCommand("screen dekho"))
        for(term in listOf("delete","uninstall","move","rename","order","transfer","pay"))assertTrue(JarvisGuard.isDangerousGoal("$term now"))
    }
    @Test fun modelFacts(){
        assertEquals(679922210L,Pack.entries.sumOf{it.bytes})
        assertTrue(Pack.entries.all{it.url.startsWith("https://") && it.hash.length==64})
    }
}
