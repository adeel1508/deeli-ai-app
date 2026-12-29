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
    fun temperature():String{
        val tenths=c.registerReceiver(null,android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,-1)?:-1
        return if(tenths>0)"${tenths/10.0}°C" else "unavailable"
    }
    val timing=listOf("Decision" to Lab.decisionMs,"Speech end → thinking" to Lab.endpointMs,"Reply → playback" to Lab.audioMs,"Speech end → playback" to Lab.speechMs)
    withContext(Dispatchers.Main){update("Last timings • ms\n"+timing.joinToString("\n"){it.first+"  "+if(it.second>0)it.second.toString() else "no sample"})}
    test("Accessibility"){check(DeeliAccessibilityService.isRunning()){"Enable Deeli under Accessibility"};"Connected"}
    test("Overlay"){
        check(Settings.canDrawOverlays(c)){"Enable display over other apps"}
        withContext(Dispatchers.Main){
            val wm=c.getSystemService(android.view.WindowManager::class.java)
            val badge=android.widget.TextView(c).apply{
                text="  DEELI  •  OVERLAY TEST  "
                setBackgroundColor(0xff102440.toInt());setTextColor(0xff6ceeff.toInt());setPadding(12,12,12,12)
            }
            val params=android.view.WindowManager.LayoutParams(-2,-2,2038,24,android.graphics.PixelFormat.TRANSLUCENT)
            wm.addView(badge,params)
            try{delay(450);check(badge.isAttachedToWindow&&badge.isShown){"Overlay hidden"}}finally{wm.removeViewImmediate(badge)}
        }
        "Test bubble attached"
    }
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
    for(pack in Pack.entries)test(pack.title+" • file"){
        check(pack.ready(c)){"Missing • install in Models if needed"}
        "Present • ${pack.bytes/1000000} MB download"
    }
    test(c.hearing().title){
        check(c.hearing().ready(c)){"Download Vosk"}
        check(Ear.owner.tryLock()){"Stop microphone first"}
        try{Recognizer(Ear.load(c),16000f).use{it.acceptWaveForm(ShortArray(1600),1600);it.finalResult}}finally{Ear.owner.unlock()}
        "Decoded silence"
    }
    for(v in listOf(Pack.Male,Pack.Female))test(v.title+" · Piper medium INT8"){
        check(c.getSystemService(android.media.AudioManager::class.java).getStreamVolume(3)>0){"Raise media volume"}
        val t=Voice.say(c,"Assalam alaikum, Adeel. Main sun ${if(v==Pack.Female)"rahi" else "raha"} hoon.",v)
        "Playback · $t ms to queue. Check by ear."
    }
    test(Pack.Mind.title){
        val before=temperature()
        Mind.answer(c,"Write the first five numbers in English.")
        Mind.rate+"\nProcess PSS ${Debug.getPss()/1024} MiB • battery $before → ${temperature()}"
    }
}
