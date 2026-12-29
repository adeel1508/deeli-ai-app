package com.deeli.ai

import android.accessibilityservice.AccessibilityService
import android.content.*
import android.net.Uri
import android.os.Build
import android.provider.CalendarContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.Settings
import java.util.Calendar

object Extras {
    fun number(c:Context,name:String):String{
        check(c.checkSelfPermission(android.Manifest.permission.READ_CONTACTS)==0){"Allow Contacts in Settings"}
        val matches=mutableSetOf<String>()
        c.contentResolver.query(Phone.CONTENT_URI,arrayOf(Phone.NUMBER),"${Phone.DISPLAY_NAME} = ? COLLATE NOCASE",arrayOf(name.trim()),null)?.use{
            while(it.moveToNext()){
                val raw=it.getString(0).trim()
                matches.add((if(raw.startsWith('+'))"+" else "")+raw.filter(Char::isDigit))
            }
        }
        return matches.singleOrNull()?.takeIf{it.length in 6..16}?:error("Use a unique contact name with one number")
    }
    suspend fun run(c:Context,q:String,s:String,en:Boolean):String?{
        fun launch(i:Intent){c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
        fun answer(a:String,b:String)=if(en)b else a
        val access=DeeliAccessibilityService.instance
        if(s=="network status"||s=="network kya hai"||s=="network")return c.network()
        if(s.contains("airplane mode")||s.contains("flight mode")){
            launch(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
            return answer("Flight mode settings khol di hain.","Opened airplane mode settings.")
        }
        if(s in listOf("screenshot","take screenshot","screenshot lo","take a screenshot")){
            check(c.flag("screenshot")){"Enable local screenshots in Agent"}
            check(Build.VERSION.SDK_INT>=28 && access!=null){"Needs Android 9+ and Accessibility"}
            check(JarvisGuard.screenPackage(c)!=null){"Private or blocked app"}
            check(access.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)){"Screenshot unavailable"}
            return answer("Phone ko screenshot ki darkhwast bhej di.","Screenshot requested. Check your gallery.")
        }
        Regex("""(?i)(?:calendar|event|add event) (today|tomorrow|aaj|kal) ([01]?\d|2[0-3]):([0-5]\d) (.+)""").matchEntire(q)?.let{
            val time=Calendar.getInstance().apply{
                if(it.groupValues[1].lowercase() in listOf("kal","tomorrow"))add(Calendar.DATE,1)
                set(Calendar.HOUR_OF_DAY,it.groupValues[2].toInt());set(Calendar.MINUTE,it.groupValues[3].toInt());set(Calendar.SECOND,0)
            }.timeInMillis
            launch(Intent(Intent.ACTION_INSERT,CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.Events.TITLE,it.groupValues[4])
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,time).putExtra(CalendarContract.EXTRA_EVENT_END_TIME,time+3600000))
            return answer("Calendar mein waqt dekh kar save karein.","Review and save in Calendar.")
        }
        Regex("""(?i)(?:sms|message|text|send message to) ([^:]+):\s*(.+)""").matchEntire(q)?.let{
            val name=it.groupValues[1].removeSuffix(" ko")
            val phone=if(name.matches(Regex("""\+?\d{6,15}""")))name else number(c,name)
            launch(Intent(Intent.ACTION_SENDTO,Uri.fromParts("smsto",phone,null)).putExtra("sms_body",it.groupValues[2]))
            return answer("Paigham tayyar hai. Dekh kar Send dabayein.","Review the draft and press Send in Messages.")
        }
        val call=Regex("""(?i)call (.+)""").matchEntire(q)?:Regex("""(?i)(.+) ko call (?:karo|kro)""").matchEntire(q)
        if(call!=null && call.groupValues[1].none(Char::isDigit)){
            val phone=number(c,call.groupValues[1])
            launch(Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",phone,null)))
            return answer("Number dekh kar call milayein.","Confirm the number in the dialer.")
        }
        Regex("""(?i)(?:teach routine|routine sikhao) (.{1,35}?)\s*=\s*(.+)""").matchEntire(q)?.let{
            val steps=Routes.steps(it.groupValues[2])
            require(steps.none{it.startsWith("type ",true)}){"Search content cannot be saved in routines"}
            AppPrefs.savePhrase(c,it.groupValues[1].trim().lowercase(),steps.joinToString(" then "))
            return answer("Tareeqa yaad rakh liya.","Routine saved.")
        }
        fun route(text:String)=listOf("tap ","long press ","swipe ","scroll ","type search: ").any{text.startsWith(it,true)}||text.startsWith("open whatsapp then ",true)
        if(route(q))return JarvisGuard.run(c,q)
        val phrase=AppPrefs.phrases(c)[s]
        if(phrase!=null && route(phrase))return JarvisGuard.run(c,phrase)
        return null
    }
}
