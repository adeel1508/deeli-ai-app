package com.deeli.ai

import android.accessibilityservice.AccessibilityService
import android.content.*
import android.os.*
import android.view.accessibility.AccessibilityNodeInfo as Node
import android.view.accessibility.AccessibilityEvent
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.net.Uri
import kotlinx.coroutines.*

class DeeliAccessibilityService:AccessibilityService(){
    companion object {
        @Volatile var instance:DeeliAccessibilityService?=null
        fun isRunning()=instance!=null
    }
    override fun onServiceConnected(){instance=this}
    override fun onDestroy(){instance=null;super.onDestroy()}
    override fun onAccessibilityEvent(event:AccessibilityEvent?)=Unit
    override fun onInterrupt()=Unit
}

object JarvisGuard {
    private const val WA="com.whatsapp"
    fun isDangerousGoal(s:String)=Regex("""(?i)\b(delete|erase|move|remove|rename|uninstall|pay|payment|transfer|order|mitao|hatao|kharido|bhej do paise)\b""").containsMatchIn(s)
    fun isScreenLookCommand(s:String)=s in listOf("screen dekho","read screen","read my screen","screen par kya hai","explain screen","screen padho")
    fun allowlistBlockMessage(s:String)="$s blocked · check app access in Settings"
    fun isAppAllowed(c:Context,p:String):Boolean{
        fun list(k:String)=AppPrefs.str(c,k,"").lowercase().split(',', '\n').map{it.trim()}.filter{it.isNotEmpty()}
        val label=runCatching{c.packageManager.getApplicationLabel(c.packageManager.getApplicationInfo(p,0)).toString().lowercase()}.getOrDefault("")
        val names=setOf(p.lowercase(),label)
        return list("excluded_apps").none{it in names} && (!AppPrefs.bool(c,"allowlist_enabled",false)||list("allowed_apps").any{it in names})
    }
    sealed class ScreenLook {
        data class Ok(val text:String):ScreenLook()
        data class Blocked(val message:String):ScreenLook()
    }
    fun screenPackage(c:Context):String?{
        val pkg=DeeliAccessibilityService.instance?.rootInActiveWindow?.packageName?.toString()?:return null
        val known=pkg in setOf(WA,"com.android.settings","com.google.android.youtube","com.android.contacts","com.google.android.contacts","com.google.android.apps.photos","com.google.android.deskclock","com.android.deskclock","com.google.android.apps.maps","com.android.calculator2","com.google.android.calculator","com.deeli.ai","com.whatsapp.w4b")
        return pkg.takeIf{known && isAppAllowed(c,it)}
    }
    internal fun nodes(c:Context,wa:Boolean=false):List<Node>{
        val root=DeeliAccessibilityService.instance?.rootInActiveWindow?:error("Enable Accessibility and open the target app")
        val pkg=root.packageName?.toString()?:error("Unknown app")
        val known=pkg in setOf(WA,"com.android.settings","com.google.android.youtube","com.android.contacts","com.google.android.contacts","com.google.android.apps.photos","com.google.android.deskclock","com.android.deskclock","com.google.android.apps.maps","com.android.calculator2","com.google.android.calculator","com.deeli.ai","com.whatsapp.w4b")
        check(known && (!wa||pkg==WA)&&isAppAllowed(c,pkg)&&!Regex("bank|wallet|jazzcash|easypaisa|authenticator|password|keyguard").containsMatchIn(pkg)){"Private or blocked app"}
        val queue=mutableListOf(root)
        var i=0
        while(i<queue.size && i<250){
            val n=queue[i++]
            check(!n.isPassword && !Routes.sensitive("${n.hintText} ${n.viewIdResourceName} ${n.contentDescription} ${n.text}") && !Regex("(?i)password|passcode|verification code|one.time|\\bpin\\b|otp").containsMatchIn("${n.viewIdResourceName} ${n.hintText} ${n.contentDescription} ${n.text}")){"Private screen"}
            for(j in 0 until n.childCount.coerceAtMost(100)){
                if(queue.size>=250)break
                n.getChild(j)?.takeIf{it.packageName==pkg}?.let{queue.add(it)}
            }
        }
        return queue.filter{it.isVisibleToUser}
    }
    fun screenSnapshot(c:Context):ScreenLook=try{
        check(AppPrefs.bool(c,"screen_look_enabled",false)){"Enable requested screen reading in Settings"}
        val labels=nodes(c).filterNot{it.isEditable}.mapNotNull{(it.text?:it.contentDescription)?.toString()}.distinct()
        check(labels.isNotEmpty()){"No accessible text"}
        ScreenLook.Ok("Screen par yeh likha hai. "+labels.take(15).joinToString(". "))
    }catch(e:Exception){ScreenLook.Blocked(e.message?:"Screen unavailable")}

    suspend fun run(c:Context,goal:String):String {
        val start=SystemClock.elapsedRealtime()
        val log=mutableListOf<String>()
        suspend fun gate(){
            while(Lab.paused) delay(80)
            currentCoroutineContext().ensureActive()
            check(log.size<14){"Step limit"}
        }
        suspend fun step(name:String,action:()->Boolean,verify:()->Boolean){
            AgentLog.confirm(c,name)
            check(name !in log && action()){"Blocked · $name"}
            repeat(12){
                delay(220);gate()
                if(runCatching(verify).getOrDefault(false)){log.add(name);AgentLog.log("✓ "+name);return}
            }
            error("Could not verify $name")
        }
        AgentLog.running=true
        try {
            gate()
            check(!isDangerousGoal(goal)){"Unsafe action"}
            val s=goal.lowercase()
            if(!s.startsWith("whatsapp ")){
                log.add(Routes.navigate(c,goal))
            }else{
                val match=Regex("""(?i)whatsapp (?:message (?:to )?)?([^:]+?)(?: ko(?: message)?)?\s*:\s*(.+)""").matchEntire(goal)
                    ?:error("Use WhatsApp Ali: message")
                val name=match.groupValues[1].trim()
                val body=match.groupValues[2].trim()
                check(isAppAllowed(c,WA) && body.isNotBlank()){"Check WhatsApp access and message"}
                val numbers=mutableSetOf<String>()
                c.contentResolver.query(Phone.CONTENT_URI,arrayOf(Phone.NUMBER),"${Phone.DISPLAY_NAME} = ? COLLATE NOCASE",arrayOf(name),null)?.use{
                    while(it.moveToNext())numbers.add(it.getString(0).filter(Char::isDigit))
                }
                var number=numbers.singleOrNull()?:error("Allow Contacts and use a unique full name")
                if(number.startsWith("03"))number="92"+number.drop(1)
                check(number.length in 10..15)
                fun field():Node{
                    val tree=nodes(c,true)
                    check(tree.any{it.viewIdResourceName=="$WA:id/conversation_contact_name" && it.text?.toString().equals(name,true)})
                    return tree.single{it.viewIdResourceName=="$WA:id/entry" && it.isEditable && it.isEnabled && !it.isPassword && Routes.safeText(it.inputType,"${it.viewIdResourceName} ${it.hintText} ${it.contentDescription}")}
                }
                step("Open $name",{
                    c.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://wa.me/$number")).setPackage(WA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));true
                },{field();true})
                step("Draft for $name",{
                    val f=field()
                    f.refresh() && !f.isPassword && f.packageName==WA && f.isEditable && Routes.safeText(f.inputType,"${f.viewIdResourceName} ${f.hintText} ${f.contentDescription}") && (f.text.isNullOrEmpty()||f.isShowingHintText)&&f.performAction(Node.ACTION_SET_TEXT,Bundle().apply{putCharSequence(Node.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,body)})
                },{field().text.toString()==body})
                log.add(if(c.flag("english"))"Review the name and draft, then tap Send yourself." else "Draft tayyar hai. Naam aur paigham dekh kar khud Send dabayein.")
            }
        }catch(e:CancellationException){AgentLog.log("Stopped");throw e}
        catch(e:Exception){log.add(if(e is SecurityException)"Grant Contacts access" else e.message?:"Stopped safely")}
        finally{AgentLog.running=false}
        return log.joinToString(" → ")+" · ${SystemClock.elapsedRealtime()-start} ms".also{AgentLog.log(log.joinToString(" → ")+it)}
    }
}
