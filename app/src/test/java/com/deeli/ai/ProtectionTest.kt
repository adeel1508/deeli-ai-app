package com.deeli.ai

import org.junit.Assert.*
import org.junit.Test

class ProtectionTest {
    @Test fun typing(){
        assertTrue(Routes.safeText(1,"Search"))
        for(i in listOf(2,18,129,145,225))assertFalse(Routes.safeText(i,"Search"))
        for(d in listOf("password","pin","OTP","verification code","Payment","pinEntry","Card CVV"))assertFalse(Routes.safeText(1,d))
    }
    @Test fun routing(){
        for(x in listOf("tap send","tap pay","long press delete","tap confirm","type pin: 123","tap install","tap Chats then send","swipe down then rename"))assertTrue(runCatching{Routes.steps(x)}.isFailure)
        assertEquals(14,Routes.steps(List(14){"scroll down"}.joinToString(" then ")).size)
        assertTrue(runCatching{Routes.steps(List(15){"scroll down"}.joinToString(" then "))}.isFailure)
    }
    @Test fun echo(){
        val gate=EchoGate()
        repeat(10){assertFalse(gate.interrupt(it*60L,1400.0,960))}
        repeat(5){assertFalse(gate.interrupt(700L+it*60,1600.0,960))}
        assertFalse(gate.interrupt(1100,3400.0,1280))
        assertTrue(gate.interrupt(1180,3400.0,1280))
        gate.reset()
        assertFalse(gate.interrupt(1400,4400.0,2400))
    }
    @Test fun quiz(){
        val cards=Study.cards("Gravity attracts masses. Lahore is in Pakistan.")
        assertEquals(2,cards.size)
        assertEquals("Pakistan",cards[1].answer)
        assertFalse(cards[1].prompt.contains("Pakistan"))
    }
    @Test fun mathLatency(){
        repeat(20){CommandEngine.handleCalculator("18 x 4")}
        val times=List(100){
            val t=System.nanoTime()
            assertEquals("Jawab: 72",CommandEngine.handleCalculator(CommandEngine.normalizeCommand("18 x 4"))?.reply)
            (System.nanoTime()-t)/1000
        }.sorted()
        println("Host normalize and calculate (microseconds) median=${times[49]} p95=${times[94]} max=${times.last()}")
    }
}
