package com.deeli.ai

import android.app.*
import android.content.*
import android.graphics.PixelFormat
import android.media.*
import android.media.audiofx.AcousticEchoCanceler
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import kotlin.math.*

object Ear {
    val owner=Mutex()
    private var model:Model?=null
    private var current:Pack?=null
    @Synchronized fun load(c:Context):Model{
        val wanted=c.hearing()
        if(current!=wanted){model?.close();model=null;current=wanted}
        return model?:Model(wanted.path(c).path).also{model=it}
    }
    fun recorder()=AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION,16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,
        max(12800,AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)))
    fun start(c:Context,mode:String){
        if(Lab.mode.isNotEmpty())return
        if(!c.hearing().ready(c)){Lab.state="Install Vosk in Models";return}
        Lab.mode=mode
        Lab.mic="Starting"
        try{c.startForegroundService(Intent(c,ContinuousVoiceService::class.java).setAction(mode))}
        catch(e:Exception){Lab.stop(c);Lab.state="Start microphone from the open app"}
    }
}

class ContinuousVoiceService:Service(){
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private var listener:Job?=null
    override fun onBind(i:Intent?)=null
    override fun onStartCommand(i:Intent?,flags:Int,id:Int):Int{
        when(i?.action){
            "stop"->Lab.stop(this)
            "pause"->{if(Lab.mode!="") {Lab.pause();notifyState()} else stopSelf()}
            "Continuous","Once"->{
                if(Lab.mode!=i.action){stopSelf();return START_NOT_STICKY}
                notifyState()
                if(Lab.mode=="Continuous" && Settings.canDrawOverlays(this))startService(Intent(this,OverlayService::class.java))
                scope.launch{Voice.warm(applicationContext,persona())}
                listener?.cancel()
                listener=scope.launch {
                    Ear.owner.withLock {
                        var failures=0
                        while(isActive && Lab.mode!="" ){
                            if(Lab.paused){Lab.mic="Paused";delay(100);continue}
                            try{listen();failures=0}
                            catch(e:CancellationException){throw e}
                            catch(e:Throwable){
                                failures++
                                if(Lab.mode=="Once" || checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=0 || !hearing().ready(this@ContinuousVoiceService)){
                                    Lab.state="Mic failed · check permissions, model and other recorders"
                                    break
                                }
                                Lab.mic="Retry $failures"
                                delay(400L*failures.coerceAtMost(10))
                            }
                            if(Lab.mode=="Once")break
                        }
                    }
                    withContext(Dispatchers.Main){
                        Lab.mode="";Lab.mic="Off";Lab.partial="";Lab.level=0f
                        stopSelfResult(id)
                    }
                }
            }
            else->stopSelf()
        }
        return START_NOT_STICKY
    }
    private fun notifyState(){
        val nm=getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("listen","Listening",2))
        fun control(s:String)=PendingIntent.getService(this,0,Intent(this,ContinuousVoiceService::class.java).setAction(s),PendingIntent.FLAG_IMMUTABLE)
        startForeground(1001,Notification.Builder(this,"listen").setSmallIcon(R.mipmap.ic_launcher).setContentTitle("Deeli · ${Lab.mode}")
            .setContentText(if(Lab.paused)"Paused" else "Offline microphone session")
            .setContentIntent(PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE))
            .addAction(0,if(Lab.paused)"Resume" else "Pause",control("pause")).addAction(0,"Stop",control("stop")).setOngoing(true).build())
    }
    private suspend fun listen(){
        val model=Ear.load(this)
        currentCoroutineContext().ensureActive()
        val record=Ear.recorder()
        var aec:AcousticEchoCanceler?=null
        try{
            aec=runCatching{AcousticEchoCanceler.create(record.audioSessionId)?.apply{enabled=true}}.getOrNull()
            Recognizer(model,16000f).use{r->
                record.startRecording()
                check(record.recordingState==AudioRecord.RECORDSTATE_RECORDING)
                Lab.mic="Listening"
                val samples=ShortArray(1280)
                val start=SystemClock.elapsedRealtime()
                var last=start
                var sound=start
                var words=""
                var voiced=false
                var duringSpeech=false
                val guard=EchoGate()
                var interrupted=false
                var armed=0L
                var silence=0
                while(currentCoroutineContext().isActive && !Lab.paused && Lab.mode!=""){
                    val now=SystemClock.elapsedRealtime()
                    if(now-start>500 && Lab.mode=="Continuous" && !Voice.speaking && Lab.partial.isNotBlank() && !voiced && Lab.partial!="Go ahead")Lab.partial=""
                    if(Lab.mode=="Once"&&now-start>12000){Lab.state="No speech · try again";return}
                    if(now-start>180000)return
                    val n=record.read(samples,0,samples.size,AudioRecord.READ_NON_BLOCKING)
                    check(n>=0&&now-last<3000)
                    if(n==0){delay(35);continue}
                    last=now
                    var power=0.0
                    for(j in 0 until n)power+=samples[j].toDouble()*samples[j]
                    val rms=sqrt(power/n)
                    silence=if(power==0.0)silence+n else 0
                    check(silence<16000*12){"Microphone stream silent"}
                    Lab.level=(rms/5000).toFloat().coerceAtMost(1f)
                    if(Voice.speaking){
                        if(!duringSpeech){r.reset();words="";voiced=false;Lab.partial="";duringSpeech=true}
                        if(interrupted || !guard.interrupt(now,rms,n))continue
                        interrupted=true
                        withContext(Dispatchers.Main){Lab.interrupt()}
                    }else if(now<Voice.quietUntil && !interrupted)continue
                    else guard.reset()
                    if(rms>430){sound=now;voiced=true}
                    val done=r.acceptWaveForm(samples,n)
                    val json=JSONObject(if(done)r.result else r.partialResult)
                    val raw=json.optString(if(done)"text" else "partial")
                    if(raw.isNotBlank()&&raw!=words){words=raw;Lab.partial=CommandEngine.displayRoman(raw)}
                    if(!done&&!(voiced && now-sound>=660)&&now-sound<15000)continue
                    val text=Roman.render(if(done)raw.ifBlank{words} else JSONObject(r.finalResult).optString("text").ifBlank{words}).lowercase()
                    r.reset();words="";voiced=false;sound=now;interrupted=false
                    Lab.partial=""
                    val echo=duringSpeech && text.split(' ').all{Voice.echo.contains(it)}
                    duringSpeech=false
                    if(text.isBlank())continue
                    if(Lab.isStop(text)){withContext(Dispatchers.Main){Lab.stop(this@ContinuousVoiceService)};return}
                    if(echo||AgentLog.running)continue
                    Lab.lastSpeechEnd=sound
                    var command=text
                    if(Lab.mode=="Continuous" && flag("wake")){
                        if(text.startsWith("hey deeli")){
                            armed=now+8000
                            command=text.removePrefix("hey deeli").trim()
                            if(command.isEmpty()){Lab.partial="Go ahead";continue}
                        }else if(now>armed)continue
                        armed=0L
                    }
                    if(Lab.isStop(command)){withContext(Dispatchers.Main){Lab.stop(this@ContinuousVoiceService)};return}
                    withContext(Dispatchers.Main){Lab.submit(applicationContext,command)}
                    if(Lab.mode=="Once")return
                }
            }
        }finally{
            runCatching{record.stop()};aec?.release();record.release()
        }
    }
    override fun onDestroy(){
        scope.cancel()
        if(Lab.mode=="Continuous")Lab.interrupt()
        Lab.mic="Off";Lab.mode="";Lab.level=0f;Lab.partial="";Lab.paused=false
        stopService(Intent(this,OverlayService::class.java))
        super.onDestroy()
    }
}
class OverlayService:Service(){
    private var panel:View?=null
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main)
    override fun onBind(i:Intent?)=null
    override fun onCreate(){
        super.onCreate()
        if(!Settings.canDrawOverlays(this)){stopSelf();return}
        val wm=getSystemService(WindowManager::class.java)
        val p=WindowManager.LayoutParams(-2,-2,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT)
        p.gravity=Gravity.TOP or Gravity.START
        p.y=140
        val box=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL
            background=android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,intArrayOf(0xf1102840.toInt(),0xf01d1735.toInt())).apply{
                cornerRadius=18f*resources.displayMetrics.density;setStroke(2,0x9966e6fe.toInt())
            }
            setPadding(22,16,22,12)
        }
        val info=TextView(this).apply{setTextColor(0xff67efff.toInt());maxLines=2;maxWidth=(260*resources.displayMetrics.density).toInt()}
        info.setOnTouchListener(object:View.OnTouchListener{
            var x=0f;var y=0f
            override fun onTouch(v:View,e:MotionEvent):Boolean{
                if(e.action==0){x=e.rawX-p.x;y=e.rawY-p.y}
                if(e.action==2){p.x=(e.rawX-x).toInt();p.y=(e.rawY-y).toInt();wm.updateViewLayout(box,p)}
                return true
            }
        })
        box.addView(info)
        val approve=Button(this).apply{text="Approve step";visibility=View.GONE;setOnClickListener{AgentLog.approve()}}
        box.addView(approve)
        val pauseButton=Button(this).apply{textSize=11f;minWidth=0;setOnClickListener{Lab.pause()}}
        box.addView(LinearLayout(this).apply{
            fun button(label:String,f:()->Unit){addView(Button(this@OverlayService).apply{text=label;textSize=11f;minWidth=0;setOnClickListener{f()}})}
            button("Mic"){if(Lab.paused)Lab.pause();if(!AgentLog.running)Lab.interrupt()}
            addView(pauseButton)
            button("Stop"){Lab.stop(applicationContext)}
        })
        runCatching{wm.addView(box,p);panel=box}.onFailure{stopSelf()}
        scope.launch{while(isActive){
            pauseButton.text=if(Lab.paused)"Resume" else "Pause"
            approve.visibility=if(AgentLog.preview.isBlank())View.GONE else View.VISIBLE
            info.text="⋮  "+AgentLog.preview.ifBlank{Lab.partial}.ifBlank{if(Lab.paused)"Paused" else if(Voice.speaking)"Speaking" else if(Lab.busy)Lab.state else Lab.mic};delay(180)}}
    }
    override fun onDestroy(){scope.cancel();panel?.let{getSystemService(WindowManager::class.java).removeView(it)};super.onDestroy()}
}
