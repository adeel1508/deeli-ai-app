package com.deeli.ai
import android.content.Context
fun Context.hearing()=if(flag("english"))Pack.English else Pack.Ear
object Roman {
    private val chars="اآبپتٹثجچحخدڈذرڑزژسشصضطظعغفقکگلمنںوہھءیئےكيهة".toList().zip("a aa b p t t s j ch h kh d d z r r z zh s sh s z t z a gh f q k g l m n n o h h ' i y e k i h h".split(" ")).toMap()
    private val common=mapOf("میں" to "main","آپ" to "aap","ہیں" to "hain","کیسے" to "kaise","رہا" to "raha","رہی" to "rahi","ہوں" to "hoon","ٹھیک" to "theek","نام" to "naam","میرا" to "mera","لاہور" to "Lahore","کیا" to "kya","ہے" to "hai","اور" to "aur","یہ" to "yeh","کا" to "ka","کی" to "ki","سے" to "se","کو" to "ko","علیکم" to "alaikum","السلام" to "assalam","اسلام" to "salam","سلام" to "salam")
    fun render(s:String):String{
        val text=CommandEngine.displayRoman(s)
        return Regex("[\u0600-\u06ff]+").replace(text){word->common[word.value]?:word.value.map{chars[it]?:when(it){'۔'->".";'،'->",";'؟'->"?";else->it.digitToIntOrNull()?.toString()?:""}}.joinToString("")}
    }
}

object Spoken {
    private val numbers="zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen twenty".split(" ").withIndex().associate{it.value to it.index}+
        mapOf("thirty" to 30,"forty" to 40,"fifty" to 50,"sixty" to 60,"seventy" to 70,"eighty" to 80,"ninety" to 90,"hundred" to 100,"atharah" to 18,"chaar" to 4,"char" to 4,"paanch" to 5,"das" to 10,"saat" to 7)
    fun normalize(input:String):String{
        val t=input.lowercase().replace("what's app","whatsapp").replace("whats app","whatsapp")
        if(!Regex("""\b(times|multiplied by|guna|zarb|plus|minus|divided by|volume|awaz|brightness|roshni|alarm|timer|remind|reminder|minutes?|x)\b""").containsMatchIn(t))return input
        return t.replace("multiplied by","*").replace("divided by","/").split(" ").joinToString(" "){
            when(it){
                "times","guna","zarb"->"*"
                "plus"->"+"
                "minus"->"-"
                else->numbers[it]?.toString()?:it
            }
        }
    }
}

object ReplyLanguage {
    private val english=mapOf(
        "Torch on kar di hai." to "Flashlight on.", "Torch off kar di hai." to "Flashlight off.",
        "Torch control nahi ho saki." to "Could not control the flashlight.",
        "Volume kam kar diya hai." to "Volume lowered.", "Volume barha diya hai." to "Volume raised.",
        "Awaz mute kar di hai." to "Muted.", "Awaz unmute kar di hai." to "Sound restored.",
        "Timer start kar diya hai." to "Timer started.", "Alarm app khol di hai." to "Opened alarms.",
        "Music chala diya hai." to "Play requested.", "Music rok diya hai." to "Pause requested.",
        "Agla gana laga diya hai." to "Next track requested.", "Wi-Fi settings khol di hain." to "Opened Wi-Fi settings.",
        "Bluetooth settings khol di hain." to "Opened Bluetooth settings.", "App kholne mein masla aya." to "Could not open the app.",
        "SMS app khol di hai, message tayyar hai." to "Review the draft in Messages.",
        "Settings khol di hain." to "Opened settings.", "Alarm set karne mein masla aya." to "Could not set the alarm."
    )
    fun translate(s:String)=english[s]?:s.replace("Jawab:","Answer:").replace("khol raha hoon.","is opening.")
        .replace("ka alarm laga diya hai.","alarm requested.").replace("Aaj ","Today is ").replace("Dialer khol diya hai:","Review in the dialer:")
        .replace("Screen par yeh likha hai.","Visible text.").replace("Abhi volume","Volume is")
}
