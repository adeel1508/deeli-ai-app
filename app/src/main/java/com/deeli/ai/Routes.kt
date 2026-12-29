package com.deeli.ai
import android.content.Context
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityNodeInfo as Node
import android.os.Bundle
import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*

object AgentLog{
    var preview by mutableStateOf("")
    var lines by mutableStateOf(listOf<String>())
    @Volatile var running=false
    fun log(text:String){lines=(listOf(stamp()+"  "+Roman.render(text))+lines).take(60)}
    fun approve(){if(!Lab.paused)preview=""}
    suspend fun gate(){
        while(Lab.paused)delay(80)
        currentCoroutineContext().ensureActive()
    }
    suspend fun confirm(c:Context,label:String){
        gate()
        if(c.flag("preview")){
            preview="Allow • $label?"
            try{
                val start=SystemClock.elapsedRealtime()
                while(preview.isNotEmpty()){
                    gate()
                    check(SystemClock.elapsedRealtime()-start<90000){"Approval timed out"}
                    delay(80)
                }
            }finally{preview=""}
        }
        gate()
    }
}
@Composable fun AgentPage(){
    val c=LocalContext.current
    Panel{
        Label("CONTROL  /  14 STEPS MAX",Ice)
        Text("Use Continuous with the overlay to approve steps outside Deeli. Say “tap Chats then scroll down”. Final actions stay in the target app.")
        Toggle("Preview every step","preview")
        Toggle("Read text only on request","screen_look_enabled")
        Toggle("Allowed apps only","allowlist_enabled")
        Field("Allowed apps","allowed_apps")
        Field("Excluded apps","excluded_apps")
        Toggle("Allow local screenshot command","screenshot")
        Text("Screenshots stay on the phone. Sharing requires the Android share sheet.",color=Mist)
    }
    Panel{
        Label("STEP JOURNAL",Ice)
        AgentLog.lines.ifEmpty{listOf("No steps this session")}.forEach{Text(it)}
    }
    Panel{
        Label("VERIFIED ROUTES",Ice)
        val routes=AppPrefs.learnedRoutes(c).asReversed()
        if(routes.isEmpty())Text("Successful navigation routines appear here.")
        routes.forEach{route->TextButton({Lab.submit(c,route)}){Text(Roman.render(route))}}
    }
}
object Routes{
    val tabs=setOf("chats","calls","updates","settings","search","home","library","playlists","photos","albums","contacts","favorites","favourites","recent","recents","notifications","display","sound","connections","network & internet","bluetooth","wifi","wi-fi","account","help","back")
    fun steps(goal:String):List<String>{
        require(!JarvisGuard.isDangerousGoal(goal)){"Blocked action"}
        val parts=goal.split(Regex("(?i) +(?:then|phir) +")).map{it.trim()}
        require(parts.size in 1..14){"Use at most 14 steps"}
        for(part in parts){
            val s=part.lowercase()
            require(s in listOf("scroll down","scroll up","swipe up","swipe down","swipe left","swipe right","open whatsapp") ||
                (s.startsWith("tap ")||s.startsWith("long press "))&&s.removePrefix("tap ").removePrefix("long press ") in tabs ||
                s.startsWith("type search: ") && s.length in 14..150){"Only navigation labels and search fields are supported"}
        }
        return parts
    }
    fun sensitive(s:String)=Regex("""(?i)password|passcode|verification|one.time|\bpin\b|_pin|otp|cvv|pass.word|security.code|account.number|credit.card|debit.card|authentication|\bpay\b|checkout|payment|pinentry""").containsMatchIn(s)
    fun safeText(input:Int,description:String)=input and 15==1 && input and 4080 in listOf(0,64,80) && !sensitive(description)
    private fun fingerprint(tree:List<Node>)=tree.map{n->
        val r=android.graphics.Rect()
        n.getBoundsInScreen(r)
        listOf(n.packageName,n.viewIdResourceName,n.text?.toString(),n.contentDescription?.toString(),r.top,r.left,n.isSelected,n.isChecked)
    }.hashCode()
    suspend fun navigate(c:Context,goal:String):String{
        val plan=steps(goal)
        val visited=mutableSetOf<Pair<Int,String>>()
        var expected:String?=null
        for((i,step) in plan.withIndex()){
            AgentLog.confirm(c,"${i+1} / ${plan.size}  $step")
            val s=step.lowercase()
            if(s=="open whatsapp"){
                check(JarvisGuard.isAppAllowed(c,"com.whatsapp"))
                expected="com.whatsapp"
                val launch=c.packageManager.getLaunchIntentForPackage(expected)?:error("WhatsApp unavailable")
                c.startActivity(launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                var ok=false
                for(j in 1..15){
                    delay(170);AgentLog.gate()
                    if(DeeliAccessibilityService.instance?.rootInActiveWindow?.packageName==expected){ok=true;break}
                }
                check(ok){"Could not verify app"}
            }else{
                val tree=JarvisGuard.nodes(c)
                val pkg=tree.first().packageName.toString()
                check(expected==null||pkg==expected){"App changed"}
                expected=pkg
                val before=fingerprint(tree)
                check(visited.add(before to s)){"Repeated screen"}
                val service=DeeliAccessibilityService.instance?:error("Enable Accessibility")
                currentCoroutineContext().ensureActive()
                val success=when{
                    s.startsWith("scroll ")->tree.firstOrNull{it.isScrollable}?.performAction(if(s.endsWith("up"))Node.ACTION_SCROLL_BACKWARD else Node.ACTION_SCROLL_FORWARD)==true
                    s.startsWith("swipe ")->{
                        val rect=android.graphics.Rect()
                        service.rootInActiveWindow?.getBoundsInScreen(rect)
                        val x=rect.exactCenterX();val y=rect.exactCenterY()
                        val dx=when(s){"swipe left"->-.22f;"swipe right"->.22f;else->0f}*rect.width()
                        val dy=when(s){"swipe up"->-.2f;"swipe down"->.2f;else->0f}*rect.height()
                        val line=Path().apply{moveTo(x-dx,y-dy);lineTo(x+dx,y+dy)}
                        check(service.rootInActiveWindow?.packageName==pkg)
                        service.dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(line,0,340)).build(),null,null)
                    }
                    s.startsWith("type search: ")->{
                        val f=tree.singleOrNull{it.isEditable&&it.isFocused&&it.viewIdResourceName?.substringAfterLast('/') in setOf("search","search_src_text","search_box","search_input","search_edit_text")}
                            ?:error("Focus a single empty search field")
                        check(f.refresh()&&f.isFocused&&f.isEnabled&&!f.isPassword&&(f.text.isNullOrEmpty()||f.isShowingHintText)&&safeText(f.inputType,"${f.hintText} ${f.viewIdResourceName} ${f.contentDescription}"))
                        f.performAction(Node.ACTION_SET_TEXT,Bundle().apply{putCharSequence(Node.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,step.substringAfter(": "))})
                    }
                    else->{
                        val target=s.removePrefix("tap ").removePrefix("long press ")
                        val n=tree.singleOrNull{n->listOf(n.text,n.contentDescription).any{it?.toString()?.lowercase()==target} && n.isEnabled && !n.isEditable && !n.isCheckable}
                            ?:error("No unique visible navigation label")
                        check(n.refresh() && listOf(n.text,n.contentDescription).any{it?.toString()?.lowercase()==target})
                        val meta="${n.viewIdResourceName} ${n.contentDescription} ${n.text}".lowercase()
                        check(!sensitive(meta)&&!Regex("send|pay|order|delete|erase|remove|rename|move|buy|confirm|install|transfer").containsMatchIn(meta))
                        n.performAction(if(s.startsWith("tap "))Node.ACTION_CLICK else Node.ACTION_LONG_CLICK)
                    }
                }
                check(success){"Action unavailable"}
                var verified=false
                for(j in 1..12){
                    delay(160);AgentLog.gate()
                    val after=JarvisGuard.nodes(c)
                    check(after.first().packageName==expected){"Unexpected app change"}
                    if(if(s.startsWith("type "))after.any{it.isEditable&&it.text?.toString()==step.substringAfter(": ")} else fingerprint(after)!=before){verified=true;break}
                }
                check(verified){"No visible change"}
            }
            AgentLog.log("✓ ${i+1} • "+if(s.startsWith("type "))"Search text" else step)
        }
        if(plan.none{it.startsWith("type ",true)})AppPrefs.addLearnedRoute(c,goal)
        return "${plan.size} qadam mukammal."
    }
}
