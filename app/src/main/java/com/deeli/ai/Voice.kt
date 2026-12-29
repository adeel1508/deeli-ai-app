package com.deeli.ai

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.media.*
import android.os.*
import com.k2fsa.sherpa.onnx.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object Voice {
    private val cache=android.util.LruCache<String,GeneratedAudio>(8)
    private val lock=Mutex()
    private var engine:OfflineTts?=null
    private var loaded:Pack?=null
    var speaking by androidx.compose.runtime.mutableStateOf(false)
    @Volatile var quietUntil=0L
    @Volatile var echo=""
    private val words="wa=व|alaikum=अलैकुम|assalam=अस्सलाम|salam=सलाम|adeel=अदील|deeli=डीली|kya=क्या|haal=हाल|hai=है|hain=हैं|main=मैं|hoon=हूँ|theek=ठीक|aap=आप|kaise=कैसे|kaisi=कैसी|ka=का|ki=की|ke=के|khol=खोल|raha=रहा|rahi=रही|sun=सुन|bolo=बोलो|ji=जी|jee=जी|batao=बताओ|bataiye=बताइए|yaad=याद|rakh=रख|liya=लिया|jawab=जवाब|nahi=नहीं|abhi=अभी|men=में|mein=में|whatsapp=वॉट्सऐप|battery=बैटरी|percent=परसेंट|torch=टॉर्च|on=ऑन|off=ऑफ़|di=दी|aur=और|aaj=आज|se=से|yeh=ये|par=पर|kar=कर|gaya=गया|gayi=गई|baj=बज|minute=मिनट|subah=सुबह|shaam=शाम".split('|').associate{it.substringBefore('=') to it.substringAfter('=')}
    private val latin by lazy {if(Build.VERSION.SDK_INT>=29)runCatching{android.icu.text.Transliterator.getInstance("Latin-Devanagari")}.getOrNull() else null}
    private fun phonetics(text:String)=Regex("[a-z]+").replace(text.lowercase()){
        words[it.value]?:if(Build.VERSION.SDK_INT>=29) latin?.transliterate(it.value.replace("aa","ā").replace("ee","ī").replace("oo","ū"))?:it.value else it.value
    }
    private fun prepare(c:Context,pack:Pack){
            check(pack.ready(c)){"Install ${pack.title} in Models"}
            if(loaded!=pack){
                loaded=null
                engine?.release()
                engine=null
                val dir=pack.path(c)
                val model=OfflineTtsVitsModelConfig(model=dir.listFiles()!!.single{it.extension=="onnx"}.path,
                    tokens=dir.resolve("tokens.txt").path,dataDir=dir.resolve("espeak-ng-data").path)
                engine=OfflineTts(null,OfflineTtsConfig(model=OfflineTtsModelConfig(vits=model,numThreads=2)))
                loaded=pack
            }
    }
    suspend fun warm(c:Context,pack:Pack)=withContext(Dispatchers.IO){
        if(pack.ready(c))lock.withLock {runCatching{prepare(c,pack)}}
    }
    suspend fun say(c:Context,text:String,pack:Pack):Long=withContext(Dispatchers.IO){
        lock.withLock {
            val start=SystemClock.elapsedRealtime()
            prepare(c,pack)
            var first=-1L
            for(sentence in text.take(520).split(Regex("(?<=[.!?])\\s+|\\n"))){
                for(chunk in sentence.split(" ").chunked(10)){
                    ensureActive()
                    val line=chunk.joinToString(" ").trim().take(140)
                    if(line.isBlank())continue
                    val speed=if(c.flag(if(pack==Pack.Male)"quickMale" else "quickFemale"))1.15f else 1f
                    val key=pack.name+"|"+speed+"|"+line
                    val audio=cache.get(key)?:engine!!.generate(phonetics(line),0,speed).also{
                        if(it.samples.size in 1..90000 && line.length<=54)cache.put(key,it)
                    }
                    ensureActive()
                    val pcm=audio.samples
                    check(pcm.isNotEmpty()){"Empty synthesis"}
                    val track=AudioTrack.Builder().setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setSampleRate(audio.sampleRate).build())
                        .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.size*4).build()
                    try{
                        check(track.write(pcm,0,pcm.size,AudioTrack.WRITE_BLOCKING)==pcm.size)
                        echo=line.lowercase()
                        speaking=true
                        track.play()
                        if(first<0){
                            first=SystemClock.elapsedRealtime()-start
                            Lab.audioMs=first
                            if(Lab.lastSpeechEnd>0)Lab.speechMs=SystemClock.elapsedRealtime()-Lab.lastSpeechEnd
                        }
                        withTimeout(2000L+pcm.size*1000L/audio.sampleRate){
                            while(track.playbackHeadPosition<pcm.size){
                                if(Lab.mode==""){
                                    val offset=track.playbackHeadPosition.coerceIn(0,pcm.lastIndex)
                                    Lab.level=(kotlin.math.abs(pcm[offset])*5).coerceAtMost(1f)
                                }
                                delay(30)
                            }
                        }
                    }finally{
                        quietUntil=SystemClock.elapsedRealtime()+250
                        speaking=false
                        Lab.level=0f
                        track.release()
                    }
                }
            }
            check(first>=0)
            first
        }
    }
}
