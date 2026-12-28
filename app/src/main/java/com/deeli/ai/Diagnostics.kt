package com.deeli.ai

import android.content.Context
import android.os.*
import android.provider.Settings
import android.net.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withLock
import org.vosk.Recognizer
import org.json.JSONObject
import java.net.URL
import java.net.HttpURLConnection

fun Context.unrestricted()=getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
fun Context.network():String{
    val m=getSystemService(ConnectivityManager::class.java)
    val net=m.getNetworkCapabilities(m.activeNetwork)?:return "Offline"
    return when{
        net.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)->"Wi-Fi"
        net.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)->"Mobile"
        else->"Linked"
    }
}
suspend fun weather()=withContext(Dispatchers.IO){
    val connection=URL("https://api.open-meteo.com/v1/forecast?latitude=31.52&longitude=74.36&current=temperature_2m").openConnection() as HttpURLConnection
    try{
        connection.connectTimeout=6000;connection.readTimeout=6000
        val value=JSONObject(connection.inputStream.bufferedReader().use{it.readText()}).getJSONObject("current").getDouble("temperature_2m")
        "${value.toInt()}°C"
    }finally{connection.disconnect()}
}
suspend fun diagnostics(c:Context,update:(String)->Unit)=withContext(Dispatchers.IO){
    suspend fun test(label:String,action:suspend ()->String){
        val result=try{"PASS   "+action()}catch(e:CancellationException){throw e}catch(e:Throwable){"FAIL   "+(e.message?:e.javaClass.simpleName).take(120)}
        withContext(Dispatchers.Main){update("$label\n$result")}
    }
    test("Accessibility"){check(DeeliAccessibilityService.isRunning()){"Enable Deeli under Accessibility"};"Connected"}
    test("Overlay"){check(Settings.canDrawOverlays(c)){"Enable display over other apps"};"Allowed"}
    test("Power"){check(c.unrestricted()){"Allow unrestricted battery"};"Exempt"}
    test("Storage"){
        val mb=c.filesDir.usableSpace/1000000
        check(mb>650){"$mb MB free · clear space"}
        "$mb MB free"
    }
    test("Microphone"){
        check(Lab.mode==""){"Stop listening first"}
        Ear.owner.withLock{
            val r=Ear.recorder()
            try{
                r.startRecording()
                val b=ShortArray(1600)
                var peak=0
                repeat(20){
                    delay(75)
                    val n=r.read(b,0,b.size,android.media.AudioRecord.READ_NON_BLOCKING)
                    for(i in 0 until n)peak=maxOf(peak,kotlin.math.abs(b[i].toInt()))
                }
                check(peak>50){"Speak during test and check mic privacy"}
                "Peak $peak"
            }finally{r.release()}
        }
    }
    test(c.hearing().title){
        check(c.hearing().ready(c)){"Download Vosk"}
        Recognizer(Ear.load(c),16000f).use{it.acceptWaveForm(ShortArray(1600),1600);it.finalResult}
        "Decoded silence"
    }
    for(v in listOf(Pack.Male,Pack.Female))test(v.title+" · Piper medium INT8"){
        val t=Voice.say(c,"Assalam alaikum, Adeel. Main sun ${if(v==Pack.Female)"rahi" else "raha"} hoon.",v)
        "Playback · $t ms to queue. Check by ear."
    }
    test(Pack.Mind.title){
        Mind.answer(c,"Write the first five numbers in English.")
        Mind.rate
    }
}
