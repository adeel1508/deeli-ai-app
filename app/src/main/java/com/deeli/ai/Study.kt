package com.deeli.ai

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.ui.platform.LocalContext
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.*
import java.io.File
import java.text.DateFormat
import java.util.Date

object Study {
    fun read(c:Context,file:File):String{
        val codes=listOf(Pack.Print,Pack.Urdu).filter{it.ready(c)}.joinToString("+"){it.path(c).nameWithoutExtension}
        check(codes.isNotEmpty()){"Install an OCR pack in Models"}
        val opt=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        BitmapFactory.decodeFile(file.path,opt)
        require(opt.outWidth>0 && opt.outHeight>0){"Unreadable image"}
        opt.inJustDecodeBounds=false
        while(maxOf(opt.outWidth,opt.outHeight)/opt.inSampleSize.coerceAtLeast(1)>2048)opt.inSampleSize=opt.inSampleSize.coerceAtLeast(1)*2
        val bitmap=BitmapFactory.decodeFile(file.path,opt)?:error("Image decode failed")
        val ocr=TessBaseAPI()
        try{
            check(ocr.init(c.filesDir.path+"/",codes)){"OCR initialization failed"}
            ocr.setImage(bitmap)
            return Roman.render(ocr.getUTF8Text().orEmpty())
        }finally{ocr.recycle();bitmap.recycle()}
    }
    data class Card(val prompt:String,val answer:String)
    fun cards(text:String)=text.split(Regex("[.!?۔\\n]+")).mapNotNull{line->
        val sentence=line.trim().take(300)
        val key=Regex("""[\p{L}\p{N}]{3,}""").findAll(sentence).maxByOrNull{it.value.length}?.value?:return@mapNotNull null
        if(sentence.length<key.length+5)null else Card(sentence.replace(key,"____",true),key)
    }.distinctBy{it.prompt}.take(50)
}
@Composable fun Deck(){
    val c=LocalContext.current
    val cards by produceState(emptyList<Study.Card>()){
        value=withContext(Dispatchers.IO){Study.cards(Library.file(c).takeIf{it.isFile}?.readText().orEmpty().ifBlank{AppPrefs.journal(c).joinToString("\n")})}
    }
    var i by remember{mutableIntStateOf(0)}
    var score by remember{mutableIntStateOf(0)}
    var guess by remember{mutableStateOf("")}
    var shown by remember{mutableStateOf(false)}
    Panel{
        Label("ACTIVE RECALL    /    $score CORRECT",Ice)
        if(cards.isEmpty())Text("Import study material in Scan or add a full sentence in Journal.")
        else if(i==cards.size){
            Text("You got $score of $i right.")
            Button({i=0;score=0}){Text("Practice again")}
        }else{
            val card=cards[i]
            Text("Card ${i+1} of ${cards.size}",color=Mist)
            Text(Roman.render(card.prompt))
            if(!shown){
                OutlinedTextField(guess,{guess=it},label={Text("Missing word")})
                Button({shown=true;if(guess.trim().equals(card.answer,true))score++}){Text(if(guess.isBlank())"Reveal answer" else "Check answer")}
            }else{
                Text(if(guess.trim().equals(card.answer,true))"Correct" else "Answer • "+Roman.render(card.answer),color=Ice)
                Button({i++;shown=false;guess=""}){Text("Next")}
            }
        }
    }
}
fun recordLine(c:Context,key:String,line:String){
    AppPrefs.putStr(c,key,(listOf(line.replace('\n',' '))+c.pref(key).lines()).take(80).joinToString("\n").trim())
}
fun stamp(time:Long=System.currentTimeMillis()):String=DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.MEDIUM).format(Date(time))
@Composable fun ExtraPage(page:String,fill:(String)->Unit){
    val c=LocalContext.current
    when(page){
        "Flashcards"->Deck()
        "Commands"->{
            val groups=mapOf("PHONE" to listOf("WhatsApp kholo","open camera","set volume to 40","roshni 50 karo","airplane mode","screenshot","network status","phone ki halat"),
                "ORGANIZE" to listOf("remind me in 10 minutes stretch","alarm 7:30 am","calendar tomorrow 14:30 Client meeting","yaad rakho ke mera shehar Lahore hai","note Read chapter three","study gravity"),
                "CONTACTS" to listOf("call Ali Khan","sms Ali Khan: Running late","WhatsApp Ali Khan: Kal milte hain"),
                "AGENT" to listOf("screen dekho","tap Chats then scroll down","long press Chats","swipe up","type search: library","teach routine reading = scroll down then scroll down","teach phrase: ujala = torch on"))
            groups.forEach{(group,lines)->Panel{Label(group,Ice);lines.forEach{TextButton({fill(it)}){Text(it)}}}}
        }
        else->{
            val lines=when(page){
                "Journal"->AppPrefs.journal(c).asReversed()
                "Reminders"->c.pref("plans").lines()
                else->c.pref("timeline").lines()
            }.filter{it.isNotBlank()}
            Panel{
                Label("LOCAL   /   ${lines.size} ENTRIES",Ice)
                when(page){
                    "Journal"->TextButton({fill("note ")}){Text("Write a note")}
                    "Reminders"->{Text("Scheduled requests • delivery may be delayed. Check Notifications for delivered reminders.");TextButton({fill("remind me in 10 minutes ")}){Text("Set a reminder")}}
                    else->Toggle("Keep the last 80 conversations","history")
                }
            }
            lines.forEach{Panel{Text(Roman.render(it))}}
        }
    }
}
