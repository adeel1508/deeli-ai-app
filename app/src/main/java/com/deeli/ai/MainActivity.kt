package com.deeli.ai

import android.Manifest
import android.content.*
import android.net.Uri
import android.os.*
import android.provider.Settings
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import java.util.Calendar
import kotlin.math.*

val Ice=Color(0xff66e6fe)
val Mist=Color(0xffa2b5d3)
val Deep=Color(0xff060b1c)
val Lilac=Color(0xffb89aff)
class MainActivity:ComponentActivity(){
    override fun onCreate(b:Bundle?){
        super.onCreate(b)
        enableEdgeToEdge()
        Migration.run(this)
        setContent{
            MaterialTheme(colorScheme=darkColorScheme(primary=Ice,secondary=Lilac,background=Deep,surface=Color(0xff101d36),onSurface=Color.White)){
                Surface(color=Deep){Workspace()}
            }
        }
    }
    override fun onStop(){if(!isChangingConfigurations && (Lab.mode=="Once"||isFinishing))Lab.stop(this);super.onStop()}
}
@Composable fun Field(label:String,key:String,default:String=""){
    val c=LocalContext.current
    var v by remember(key){mutableStateOf(c.pref(key,default))}
    OutlinedTextField(v,{v=it;AppPrefs.putStr(c,key,it)},Modifier.fillMaxWidth(),label={Text(label)})
}
@Composable fun Toggle(label:String,key:String,onChange:()->Unit={}){
    val c=LocalContext.current
    var selected by remember(key){mutableStateOf(c.flag(key))}
    Row(verticalAlignment=Alignment.CenterVertically){
        Text(label,Modifier.weight(1f))
        Switch(selected,{selected=it;AppPrefs.putBool(c,key,it);onChange()})
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable fun Workspace(){
    val c=LocalContext.current
    var page by rememberSaveable{mutableStateOf(if(c.flag("lab_intro"))"Home" else "Welcome")}
    val drawer=rememberDrawerState(DrawerValue.Closed)
    val scope=rememberCoroutineScope()
    val keyboard=LocalSoftwareKeyboardController.current
    var input by rememberSaveable{mutableStateOf("")}
    var checks by remember{mutableStateOf(listOf<String>())}
    var test by remember{mutableStateOf<Job?>(null)}
    var upload by remember{mutableStateOf("")}
    var packName by rememberSaveable{mutableStateOf("")}
    var requested by remember{mutableStateOf("")}
    val permissions=rememberLauncherForActivityResult(RequestMultiplePermissions()){result->
        if(requested.isNotEmpty()){
            if(c.checkSelfPermission(Manifest.permission.RECORD_AUDIO)==0 && (c as? MainActivity)?.isFinishing!=true)Ear.start(c,requested) else Lab.state="Allow microphone access"
            requested=""
        }
    }
    val document=rememberLauncherForActivityResult(OpenDocument()){u->
        if(u!=null)scope.launch{
            upload="Importing…"
            upload=runCatching{withContext(Dispatchers.IO){
                if(packName.isEmpty()){Library.import(c,u);"Study file ready"}
                else{Pack.valueOf(packName).fromFile(c,u);"Model installed"}
            }}.getOrElse{it.message?:"Import failed"}
        }
    }
    val haptic=LocalHapticFeedback.current
    fun pulse()=haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
    fun go(p:String){
        pulse()
        keyboard?.hide()
        if(page=="Self Check" && p!=page)test?.cancel()
        page=p
        scope.launch{drawer.close()}
    }
    fun start(m:String){
        pulse();if(test!=null)return
        if(Lab.mode.isNotBlank()){Lab.stop(c);return}
        if(!c.hearing().ready(c)){go("Models");return}
        requested=m
        permissions.launch(if(Build.VERSION.SDK_INT>=33)arrayOf(Manifest.permission.RECORD_AUDIO,Manifest.permission.POST_NOTIFICATIONS) else arrayOf(Manifest.permission.RECORD_AUDIO))
    }
    fun system(a:String,pkg:Boolean=false){
        runCatching{c.startActivity(if(pkg)Intent(a,Uri.parse("package:${c.packageName}")) else Intent(a))}.onFailure{Lab.state="Open this permission in Android Settings"}
    }
    BackHandler(page!="Home"||drawer.isOpen){go("Home")}
    val sections=listOf("Home","Chat","Controls","Scan","Memories","Models","Settings","Account","Notifications","Agent","Commands","Journal","History","Reminders","Flashcards","Self Check","Welcome")
    ModalNavigationDrawer(drawerState=drawer,drawerContent={
        ModalDrawerSheet(drawerContainerColor=Deep){
            Column(Modifier.grid().verticalScroll(rememberScrollState()).padding(16.dp)){
                Text("QUANTUM   /   LAB",color=Ice,letterSpacing=3.sp,modifier=Modifier.padding(15.dp))
                sections.forEachIndexed{i,p->
                    Row(Modifier.fillMaxWidth().clickable{go(p)}.padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
                        Label((i+1).toString().padStart(2,'0'),if(page==p)Ice else Mist)
                        Text(p,color=if(page==p)Ice else Color.White,modifier=Modifier.weight(1f))
                        Glyph("Next",Mist,14)
                    }
                }
            }
        }
    }){
        Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Deep,Color(0xff09152a),Deep))).grid().safeDrawingPadding().imePadding().padding(horizontal=16.dp)){
            Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth().padding(vertical=4.dp)){
                IconButton({pulse();scope.launch{drawer.open()}},Modifier.semantics{contentDescription="Open navigation"}){Glyph("Menu")}
                Column(Modifier.weight(1f)){
                    Label(if(page=="Home")"DEELI  /  AI" else "LAB  /  "+(sections.indexOf(page)+1).toString().padStart(2,'0'),Ice)
                    if(page!="Home")Text(page,fontSize=22.sp,lineHeight=27.sp,fontWeight=FontWeight.Medium)
                }
                Row(Modifier.glass().padding(horizontal=12.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically){
                    Box(Modifier.size(6.dp).background(Ice,RoundedCornerShape(50)))
                    Spacer(Modifier.width(7.dp))
                    Label(activityLabel().uppercase().take(17),Ice)
                }
            }
            key(page){
                val enter=remember{Animatable(0f)}
                LaunchedEffect(Unit){enter.animateTo(1f,tween(240))}
                Column(Modifier.weight(1f).fillMaxWidth().graphicsLayer{alpha=enter.value;translationY=(1-enter.value)*18f}.verticalScroll(rememberScrollState()).padding(vertical=6.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                    when(page){
                        "Home"->Home(::go,::start)
                        "Welcome"->{
                            Label("01   /   FIRST LAUNCH",Ice)
                            Text("Meet Deeli",fontSize=36.sp)
                            Orb(180.dp){go("Models")}
                            Panel{
                                Text("Your phone, offline.",color=Ice)
                                Text("Type immediately or install voice packs. One tap listens once. Continuous keeps the mic open across apps until Stop or task removal. Nearby speech can trigger commands. Enable Hey Deeli in Settings for a wake gate.")
                                Button({AppPrefs.putBool(c,"lab_intro",true);go("Models")}){Text("Choose models")}
                                TextButton({AppPrefs.putBool(c,"lab_intro",true);go("Home")}){Text("Use typed commands")}
                            }
                            Panel{
                                Text("For hands-free control",color=Lilac)
                                Text("Allow notifications, display over other apps and set Deeli battery use to Unrestricted. Swipe away to end the session.")
                                TextButton({system(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,true)}){Text("Allow the floating panel")}
                                TextButton({system(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,true)}){Text("Battery → Unrestricted")}
                                TextButton({go("Settings")}){Text("Set up phone access")}
                            }
                        }
                        "Controls"->Instruments()
                        "Chat"->{
                            Label("SESSION   /   NEWEST FIRST",Ice)
                            Row{TextButton({start("Once")}){Text("Microphone")};TextButton({go("History")}){Text("History")}}
                            if(Lab.busy && !Voice.speaking)Panel{Label(activityLabel(),Ice);LinearProgressIndicator(Modifier.fillMaxWidth())}
                            if(Lab.history.isEmpty())Text("Try “phone ki halat”, “set volume to 40” or “18 x 4”.")
                            Lab.history.asReversed().forEach{(a,b)->Panel{Text(a,color=Lilac);Text(b)}}
                        }
                        "Models"->{
                            Panel{
                                Label("OFFLINE  /  INSTALLATION",Ice)
                                Text("All packs   ${Pack.entries.sumOf{it.bytes}/1000000} MB")
                                Text("Allow 1.6 GB free including cache. Available ${c.filesDir.usableSpace/1000000} MB.",color=Mist)
                                Text("Start with Vosk Hindi and one voice. English, Qwen and image reading are optional. Keep the app open for SHA-256 verification.")
                                TextButton({go("Home")}){Text("Use typed commands")}
                            }
                            Text("Hindi Piper voices · approximate Urdu pronunciation · personal, noncommercial use. Vosk Hindi covers shared spoken vocabulary. English uses a separate pack.",color=Mist)
                            if(upload.isNotEmpty())Text(upload,color=Ice)
                            listOf(Pack.Ear,Pack.Male,Pack.Female,Pack.Mind,Pack.English,Pack.Print,Pack.Urdu).forEach{p->
                                Panel{
                                    Text(p.title,color=Ice)
                                    Text("${p.bytes/1000000} MB",fontFamily=FontFamily.Monospace)
                                    val status=p.status
                                    if(p.ready(c))Text("Installed",color=Lilac)
                                    else{
                                        Text(status.ifBlank{"${p.partial(c).length()/1000000} MB cached"})
                                        if(p.active)LinearProgressIndicator(progress={p.partial(c).length().toFloat()/p.bytes},modifier=Modifier.fillMaxWidth())
                                        Row{
                                            Button({p.toggle(c)}){Text(if(p.active)"Pause" else if(p.partial(c).exists())"Resume" else "Download")}
                                            if(!p.active)TextButton({packName=p.name;document.launch(arrayOf("*/*"))}){Text("Import")}
                                        }
                                    }
                                }
                            }
                            Button({go("Settings")}){Text("Choose voice and language")}
                        }
                        "Settings"->{
                            Panel{
                                Label("SPEECH   /   ON DEVICE",Ice)
                                Text("Pratham • male   /   Priyamvada • female",color=Mist)
                                Text("Both are Hindi neural voices. Roman Urdu pronunciation varies.",color=Mist)
                                Toggle("English microphone • off for Roman Urdu","english"){Lab.stop(c)}
                                Toggle("Female voice • off for male","female"){Lab.interrupt()}
                                Toggle("Faster male delivery","quickMale")
                                Toggle("Faster female delivery","quickFemale")
                                Toggle("Require Hey Deeli in Continuous","wake")
                                TextButton({go("Models")}){Text("Manage models")}
                                TextButton({go("Agent")}){Text("Agent safeguards and routes")}
                                TextButton({go("Account")}){Text("Local profile")}
                                TextButton({go("Self Check")}){Text("Run diagnostics")}
                            }
                            Panel{
                                Text("ACCESS   /   ANDROID",color=Ice)
                                TextButton({permissions.launch(arrayOf(Manifest.permission.READ_CONTACTS))}){Text("Contacts for drafts")}
                                TextButton({system(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,true)}){Text("Display over other apps")}
                                TextButton({system(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)}){Text("Battery exemptions")}
                                TextButton({system(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,true)}){Text("App permissions and battery")}
                                Text("Accessibility reads text only for requested tasks. It can navigate and draft in WhatsApp. You always press Send.")
                                TextButton({system(Settings.ACTION_ACCESSIBILITY_SETTINGS)}){Text("Open Accessibility")}
                                Toggle("Read screen when asked","screen_look_enabled")
                                Toggle("Restrict to allowed apps","allowlist_enabled")
                                Field("Allowed names or packages, comma separated","allowed_apps")
                                Field("Excluded apps, comma separated","excluded_apps")
                            }
                        }
                        "Account"->Panel{
                            Text("LOCAL PROFILE",color=Ice)
                            Field("Your name","user_name","Adeel")
                            Field("Assistant","assistant_name","Deeli")
                            Field("Conversation preferences","custom_instructions")
                        }
                        "Scan"->Panel{
                            Text("STUDY   /   TEXT EXTRACTION",color=Ice)
                            Text("Choose a text file, image or searchable PDF. Replaces current study text. First 60 pages, 12 MB maximum. Install OCR in Models for photos.")
                            Button({packName="";document.launch(arrayOf("application/pdf","text/plain","image/*"))}){Text("Choose document")}
                            Text(upload,color=Ice)
                            if(Library.file(c).exists())Text(Roman.render(Library.file(c).bufferedReader().use{it.readLine().orEmpty().take(260)}))
                            TextButton({go("Flashcards")}){Text("Study cards and quiz")}
                            TextButton({input="study ";go("Chat")}){Text("Ask a question")}
                        }
                        "Agent"->AgentPage()
                        "History","Commands","Reminders","Journal","Flashcards"->ExtraPage(page){input=it;go("Chat")}
                        "Memories","Notifications"->{
                            val list=if(page=="Memories")AppPrefs.memories(c)+AppPrefs.skills(c).map{it.first+" · "+it.second}+AppPrefs.phrases(c).map{it.key+" → "+it.value} else AppPrefs.notifications(c)
                            if(list.isEmpty())Text(if(page=="Memories")"Say “yaad rakho ke…” or write a note." else "No reminders yet.")
                            list.asReversed().forEach{Panel{Text(Roman.render(it))}}
                        }
                        "Self Check"->{
                            Text("Speak during the first two seconds. Both voices will play. Stop Continuous first.")
                            Button({
                                checks=emptyList()
                                test=scope.launch{
                                    try{diagnostics(c){checks=checks+it}}finally{test=null}
                                }
                            },enabled=test==null&&Lab.mode==""&&!Lab.busy&&c.checkSelfPermission(Manifest.permission.RECORD_AUDIO)==0){Text(if(test==null)"Run checks" else "Testing…")}
                            TextButton({permissions.launch(arrayOf(Manifest.permission.RECORD_AUDIO))}){Text("Allow microphone test")}
                            checks.forEach{Panel{Text(it,color=if("FAIL" in it)Color(0xffffaa96) else Ice)}}
                        }
                    }
                }
            }
            if(page!="Home" && (Lab.partial.isNotEmpty()||Lab.state!="Ready"))Text(Lab.partial.ifBlank{Lab.state},fontSize=12.sp,maxLines=2,color=Mist)
            if(AgentLog.preview.isNotBlank())Panel{Text(AgentLog.preview,maxLines=2);TextButton({AgentLog.approve()}){Text("Approve step")}}
            if(Lab.mode!=""||Lab.busy||test!=null||Lab.paused){
                Row{
                    if(test==null)TextButton({Lab.pause()}){Text(if(Lab.paused)"Resume" else "Pause")}
                    TextButton({test?.cancel();Lab.stop(c)}){Text("■  Stop",color=Color(0xffffb4b0))}
                }
            }
            if(test==null && page in listOf("Chat","Scan","Memories","Agent","Journal","Reminders")){
                Row(verticalAlignment=Alignment.CenterVertically){
                    OutlinedTextField(input,{input=it.take(800)},Modifier.weight(1f),placeholder={Text("Ask Deeli")},maxLines=2,shape=RoundedCornerShape(22.dp))
                    TextButton({
                        if(input.isBlank())start("Once") else{Lab.submit(c,input);input="";keyboard?.hide();if(page!="Chat")go("Chat")}
                    }){Text(if(input.isBlank())"Mic" else "Run")}
                }
            }
            if(!WindowInsets.isImeVisible)BottomBar(page,::go)
        }
    }
}
