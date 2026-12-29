package com.deeli.ai

import kotlin.math.max

/** Evaluate 16 kHz mono frames. Never feed the assistant's own baseline into ASR. */
class EchoGate {
    var baseline=0.0
        private set
    private var start=-1L
    private var duration=0
    fun reset(){start=-1;baseline=0.0;duration=0}
    fun interrupt(now:Long,rms:Double,samples:Int):Boolean{
        if(start<0)start=now
        if(now-start<700){
            baseline=max(rms,baseline*.97)
            return false
        }
        if(rms>max(900.0,baseline*1.8+220)){
            duration+=samples
        }else{
            duration=0
            baseline=baseline*.94+rms*.06
        }
        return duration>=2240
    }
}
