package com.deeli.ai

import android.app.*
import android.content.*
import android.net.Uri
import android.os.*
import androidx.compose.runtime.*
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.*
import java.io.File
import java.util.Locale

fun Context.pref(key:String,default:String="")=AppPrefs.str(this,key,default)
fun Context.flag(key:String)=AppPrefs.bool(this,key,false)
fun Context.persona()=if(flag("female"))Pack.Female else Pack.Male
object Lab {
    val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    var state by mutableStateOf("Ready")
    var partial by mutableStateOf("")
    var level by mutableFloatStateOf(0f)
    var paused by mutableStateOf(false)
    var mode by mutableStateOf("")
    var mic by mutableStateOf("Off")
    var history by mutableStateOf(listOf<Pair<String,String>>())
    var busy by mutableStateOf(false)
    var lastSpeechEnd=0L
    var speechMs=0L
    var audioMs=0L
    var decisionMs=0L
    var endpointMs=0L
    var greeted=false
    var greetings=0
    private var job:Job?=null
    fun interrupt(){
        job?.cancel()
        busy=false
        state="Ready"
    }
    fun stop(c:Context){
        interrupt()
        mode="";partial="";paused=false;mic="Off";level=0f
        c.stopService(Intent(c,ContinuousVoiceService::class.java))
        c.stopService(Intent(c,OverlayService::class.java))
    }
    fun pause(){
        paused=!paused
        if(paused && (Voice.speaking||state=="Preparing voice"))interrupt()
    }
    fun submit(ctx:Context,input:String){
        val c=ctx.applicationContext
        val started=SystemClock.elapsedRealtime()
        if(started-lastSpeechEnd>1500)lastSpeechEnd=0
        if(lastSpeechEnd!=0L)endpointMs=started-lastSpeechEnd
        val q=Roman.render(if(input.any{it.code in 0x600..0x6ff})CommandEngine.normalizeCommand(input.trim()) else input.trim()).take(800)
        if(q.isBlank())return
        if(isStop(q)){stop(c);return}
        if(paused)return
        interrupt()
        busy=true
        state="Thinking"
        partial=""
        job=scope.launch{
            try{
                val raw=withContext(Dispatchers.IO){Brain.reply(c,q)}
                decisionMs=SystemClock.elapsedRealtime()-started
                while(paused)delay(80)
                val line=Roman.render(if(c.flag("female"))raw.replace("raha hoon","rahi hoon").replace("sakta hoon","sakti hoon").replace("gaya hoon","gayi hoon").replace("doon ga","doon gi") else raw)
                history=(history+(q to line)).takeLast(20)
                if(c.flag("history") && !JarvisGuard.isScreenLookCommand(q.lowercase()))recordLine(c,"timeline",stamp()+" · "+q+" → "+line.take(400))
                state="Preparing voice"
                val ms=Voice.say(c,line,c.persona())
                state="Ready"
            }catch(e:CancellationException){throw e}
            catch(e:Throwable){state=e.message?.take(100)?:"Check Models and permissions"}
            finally{if(isActive)busy=false}
        }
    }
    fun isStop(s:String)=s.lowercase().trim() in setOf("bas","bus","ruko","chup","stop","stop listening","bas karo","bye deeli","bye daily","bai deeli","bye dili","goodbye deeli")
}

object Library {
    fun file(c:Context)=File(c.filesDir,"study.txt")
    fun import(c:Context,u:Uri){
        val data=c.contentResolver.openInputStream(u)!!.use{src->
            val tmp=File(c.cacheDir,"import.tmp")
            try{
                tmp.outputStream().use{out->
                    val buf=ByteArray(32768)
                    while(true){val n=src.read(buf);if(n<0)break;require(out.channel.position()+n<=12000000){"12 MB limit"};out.write(buf,0,n)}
                }
                if(c.contentResolver.getType(u)?.startsWith("image/")==true)Study.read(c,tmp) else if(c.contentResolver.getType(u)=="application/pdf"){
                    PDFBoxResourceLoader.init(c)
                    PDDocument.load(tmp).use { doc->PDFTextStripper().apply{endPage=60}.getText(doc) }
                }else tmp.readText()
            }finally{tmp.delete()}
        }.trim().take(400000)
        check(data.isNotBlank()){"No readable text · choose a text PDF"}
        file(c).writeText(data)
    }
    fun find(c:Context,q:String):String{
        val terms=Regex("""[\p{L}\d]{2,}""").findAll(q.lowercase()).map{it.value}.toSet()-setOf("hai","kya","mera","meri","the","and","what","is","my","study","ask","about","ka","ki","ke")
        val all=AppPrefs.memories(c)+AppPrefs.journal(c)+AppPrefs.skills(c).map{it.first+" "+it.second}+
            (file(c).takeIf{it.exists()}?.readText()?.split(Regex("[.?!۔\\n]+"))?:emptyList())
        return all.asReversed().asSequence().flatMap{it.chunked(360)}.map{line->
            val s=line.lowercase()
            terms.count{s.contains(it)} to line
        }.filter{it.first>0}.sortedByDescending{it.first}.take(2).joinToString(" "){it.second.trim()}
    }
}

object Mind {
    private var engine:LlmInference?=null
    var rate by mutableStateOf("")
    @Synchronized fun answer(c:Context,prompt:String):String{
        check(Pack.Mind.ready(c)){"Install Qwen in Models"}
        val llm=engine?:LlmInference.createFromOptions(c,LlmInference.LlmInferenceOptions.builder()
            .setModelPath(Pack.Mind.path(c).path).setMaxTokens(256).build()).also{engine=it}
        var p=prompt
        while(llm.sizeInTokens(p)>410)p=p.drop(60)
        val start=SystemClock.elapsedRealtime()
        val text=llm.generateResponse(p).trim()
        val ms=(SystemClock.elapsedRealtime()-start).coerceAtLeast(1)
        check(text.isNotEmpty()){"Empty model output"}
        rate=String.format(Locale.US,"%.1f tokens/s · %d ms",llm.sizeInTokens(text)*1000.0/ms,ms)
        return text.take(650)
    }
}

object Brain {
    suspend fun reply(c:Context,q:String):String{
        val s=CommandEngine.normalizeCommand(q)
        val romanUrdu=Regex("""\b(tum|aap|kya|hai|hain|saktee|sakte|sakti|sakta|kar|karo|batao|mujhe|mera|meri|kaise|haal)\b""").containsMatchIn(s)
        val en=!romanUrdu && (!Regex("""\b(kholo|khol|karo|hai|kya|salam|assalam|rakho|batao|kitni|kaise|haal|awaz|roshni|ka|ki|ke|mujhe|aap|dikhao|dekho|kitna|baje)\b""").containsMatchIn(s) && c.flag("english")) || Regex("^(hi|hello|thank|thanks|how|what|where|when|who|why|can|tell|show|open|please|my|remember|note|explain|study|ask|remind|give|write|calculate|read|set|play|turn|close|pause|increase|decrease|volume up|volume down|go|flashlight|device report|how much|next song)\\b").containsMatchIn(s)
        fun pick(a:String,b:String)=if(en)b else a
        if(Regex("^(ass?alam.*|sala+m.*|hello|hi|hey)$").matches(s)){
            if(Lab.greeted){
                val n=Lab.greetings++%3
                return pick(listOf("Ji, bataiye.","Haan, kya karna hai?","Main sun raha hoon.")[n],listOf("I'm listening.","What's on your mind?","Go ahead.")[n])
            }
            Lab.greeted=true
            return pick("Wa alaikum salam, ${c.pref("user_name","Adeel")}. Kaise hain?","Hello, ${c.pref("user_name","Adeel")}.")
        }
        if(s in listOf("what is your name","what is your name?","who are you","tumhara naam kya hai","aap ka naam kya hai")){
            val assistant=c.pref("assistant_name","Deeli")
            return pick("Main $assistant hoon.","I'm $assistant.")
        }
        if(s in listOf("shukriya","thanks","thank you","bohat shukriya"))return if((Lab.history.size%2)==0)pick("Khushi hui.","You're welcome.") else pick("Koi baat nahi.","Glad to help.")
        if(s in listOf("help","what can you do","kya kar sakte ho","tum kya kar sakte ho","tum kya kar sakti ho","tum kya kar sakatee hai","tum kya kar sakte hai","aap kya kar sakte hain","kya kya kar sakte ho","tum kya kar sakta hai") || Regex("^(tum|aap) kya( kya)? kar sak").containsMatchIn(s))return pick("Phone control, hisaab aur notes ke liye boliye. Misal ke taur par, roshni 40 karo.","Try open WhatsApp, set brightness to 40, or remember a note.")
        if(s in listOf("kaise ho","kya haal hai","how are you","how are you?"))return pick("Main theek hoon. Aap kaise hain?","I'm doing well. How are you?")
        if(s in listOf("my name","what is my name","what is my name?","mera naam kya hai")){
            val saved=AppPrefs.memories(c).lastOrNull{it.startsWith("my name is ",true)||it.startsWith("mera naam ",true)}
            val name=saved?.replace(Regex("(?i)^(my name is |mera naam )| hai$"),"")?:c.pref("user_name","Adeel")
            return pick("Aap ka naam $name hai.","Your name is $name.")
        }
        if(s in listOf("kya yaad hai","what do you remember","what do you remember?","meri yaadein","recall","my notes"))return (if(s=="my notes") AppPrefs.journal(c) else AppPrefs.memories(c)).takeLast(5).joinToString(". ").ifBlank{pick("Abhi kuch nahi.","Nothing saved yet.")}
        Regex("(?i)^(?:yaad rakho(?: ke| ki)?|remember(?: that)?|note(?: karo)?)[ :]+(.+)").matchEntire(q)?.let{
            val body=it.groupValues[1]
            if(s.startsWith("note"))AppPrefs.addJournal(c,body) else AppPrefs.addMemory(c,body)
            return pick("Yaad rakh liya.","Saved on this phone.")
        }
        Regex("""(?i)(?:remind me in|reminder|yaad dilao) (\d{1,4}) (?:minutes?|min|minute baad) (.+)""").matchEntire(q)?.let{
            val n=it.groupValues[1].toInt()
            val manager=c.getSystemService(NotificationManager::class.java)
            if(!manager.areNotificationsEnabled())return "Enable notifications first."
            val intent=Intent(c,Reminder::class.java).putExtra("note",it.groupValues[2])
            c.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+n*60000L,
                PendingIntent.getBroadcast(c,SystemClock.elapsedRealtime().toInt(),intent,PendingIntent.FLAG_IMMUTABLE))
            recordLine(c,"plans",stamp(System.currentTimeMillis()+n*60000L)+" • "+it.groupValues[2])
            return pick("Taqreeban $n minute mein yaad dila doon ga.","Reminder set for about $n minutes.")
        }
        val study=s.startsWith("study ")||s.startsWith("ask ")
        if(!study){
            if(JarvisGuard.isDangerousGoal(s))return pick("Yeh kaam band hai.","This action is blocked.")
            Extras.run(c,q,s,en)?.let{return it}
            Controls.run(c,Spoken.normalize(s),en)?.let{return it}
            val message=Regex("""(?i)whatsapp (.+?) ko (?:message |paigham )?(?:bhejo |likho )(?:ke )?(.+)""").matchEntire(q)
                ?:Regex("""(?i)(?:send )?whatsapp message to (.+?) saying (.+)""").matchEntire(q)
            if(message!=null)return JarvisGuard.run(c,"WhatsApp ${message.groupValues[1]}: ${message.groupValues[2]}")
            if(s.startsWith("whatsapp ")&&s.contains(':')||s.startsWith("tap ")||s.startsWith("scroll "))return JarvisGuard.run(c,q)
            if(s.startsWith("close ")||s.endsWith(" band karo") && !Regex("torch|music|gana|light|awaz|volume|wifi|bluetooth").containsMatchIn(s)){
                val requested=s.removePrefix("close ").removeSuffix(" band karo").trim()
                if(requested !in setOf("app","this app","")){
                    val pkg=DeeliAccessibilityService.instance?.rootInActiveWindow?.packageName?.toString()?:return "Enable Accessibility"
                    val label=runCatching{c.packageManager.getApplicationLabel(c.packageManager.getApplicationInfo(pkg,0)).toString()}.getOrNull()
                    if(!requested.equals(label,true) && requested!=pkg.substringAfterLast('.'))return pick("Yeh app saamne nahi hai.","That app is not in front.")
                }
                return if(DeeliAccessibilityService.instance?.performGlobalAction(2)==true)pick("Home khol diya.","Returned home.") else "Enable Accessibility"
            }
            val result=CommandEngine.tryLocalCommand(c,Spoken.normalize(q))
            if(result.needsAgent)return JarvisGuard.run(c,q)
            if(result.handled){
                if(en && s.contains("battery") && !s.contains("settings"))return "Battery at ${c.getSystemService(BatteryManager::class.java).getIntProperty(4)} percent."
                if(en && s.startsWith("what time"))return java.text.SimpleDateFormat("h:mm a",Locale.ENGLISH).format(java.util.Date())
                return if(en)ReplyLanguage.translate(result.reply) else result.reply
            }
        }
        val found=Library.find(c,q)
        if(found.isNotBlank()&&!study)return if(found in AppPrefs.memories(c))pick("Aap ne bataya tha, $found","You told me $found") else found
        if(study&&found.isBlank())return "No matching passage. Try a keyword from the document."
        if(!Pack.Mind.ready(c))return found.ifBlank{pick("Is sawaal ke liye Models mein Qwen install karein.","Install Qwen in Models for conversation.")}
        val language=pick("Roman Urdu, Latin letters only","English")
        val role=if(c.flag("female"))"female" else "male"
        val context=Lab.history.filterNot{JarvisGuard.isScreenLookCommand(it.first.lowercase())}.takeLast(2).joinToString("\n"){it.first+" / "+it.second}.takeLast(300)
        val userName=c.pref("user_name","Adeel")
        val rawMind=Mind.answer(c,"You are ${c.pref("assistant_name","Deeli")}, $role. User name is $userName, never invent another name. Reply ONLY in $language, one short sentence, no greeting, no labels. Never claim actions. ${c.pref("custom_instructions").take(100)}\nContext: $context\nReference: ${found.take(300)}\nQuestion: $q\nAnswer:")
        var clean=rawMind.lines().map{it.trim().removePrefix("History:").removePrefix("Context:").removePrefix("Question:").removePrefix("Answer:").removePrefix("Reference:").trim()}.filter{it.isNotBlank() && !it.startsWith("You are ")}.joinToString(" ")
        clean=Regex("(?i)^(hello|hi|hey),? [A-Z][a-z]+[.!]? ?").replace(clean,"")
        if(!en && Regex("(?i)how may i assist|how can i help").containsMatchIn(clean))clean="Ji $userName, bataiye kya karna hai?"
        if(clean.isBlank())clean=pick("Ji, bataiye.","I'm listening.")
        return clean + if(study)"\nSource: ${found.take(180)}" else ""
    }
}
class Reminder:BroadcastReceiver(){
    override fun onReceive(c:Context,i:Intent){
        val body=i.getStringExtra("note")?:return
        AppPrefs.addNotification(c,body)
        val nm=c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("notes","Reminders",4))
        nm.notify(SystemClock.elapsedRealtime().toInt(),Notification.Builder(c,"notes").setSmallIcon(R.mipmap.ic_launcher).setContentTitle("Deeli reminder").setContentText(body).build())
    }
}
