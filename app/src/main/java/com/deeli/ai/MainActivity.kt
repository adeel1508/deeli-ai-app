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
@Composable fun Panel(body:@Composable ColumnScope.()->Unit){
    val shape=RoundedCornerShape(21.dp)
    Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xb61b3450),Color(0x95201c40))),shape)
        .border(1.dp,Brush.linearGradient(listOf(Ice.copy(.35f),Lilac.copy(.15f))),shape).padding(14.dp),verticalArrangement=Arrangement.spacedBy(7.dp),content=body)
}
@Composable fun Orb(){
    val phase=rememberInfiniteTransition(label="atom").animateFloat(0f,360f,infiniteRepeatable(tween(8200,easing=LinearEasing)),label="orbit")
    Canvas(Modifier.fillMaxWidth().height(202.dp)){
        val t=phase.value
        val r=size.minDimension*(.36f+.045f*Lab.level+.02f*sin(t*.06f))
        val hue=if(Voice.speaking)Lilac else if(Lab.busy)Color(0xff9082ff) else Ice
        drawCircle(Brush.radialGradient(listOf(hue.copy(.52f),Color(0x35224fdb),Color.Transparent),center,r*1.55f),r*1.55f)
        repeat(60){rotate(it*6f){drawLine(hue.copy(.45f),center-Offset(0f,r*1.15f),center-Offset(0f,r*(if(it%5==0)1.09f else 1.13f)),1.6f)}}
        repeat(3){i->
            rotate(t+60*i){
                val h=r*.43f
                drawOval(Brush.linearGradient(listOf(Ice,Lilac)),center-Offset(r,h),Size(2*r,2*h),style=Stroke(1.3.dp.toPx()))
                val a=t*.05236f+i*2.1f
                val spot=center+Offset(r*cos(a),h*sin(a))
                drawCircle(hue.copy(.24f),9.dp.toPx(),spot)
                drawCircle(Color.White,3.dp.toPx(),spot)
            }
        }
        drawCircle(Brush.radialGradient(listOf(Color.White,hue,Color(0xff342988)),center,r*.34f),r*.34f)
    }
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
@Composable fun Home(go:(String)->Unit){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    var weather by rememberSaveable{mutableStateOf("Fetch")}
    var network by remember{mutableStateOf(c.network())}
    var battery by remember{mutableStateOf("—")}
    LaunchedEffect(Unit){while(true){
        network=c.network()
        val v=c.getSystemService(BatteryManager::class.java).getIntProperty(4)
        battery=if(v in 0..100)"$v%" else "—"
        delay(5000)
    }}
    val time=when(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)){in 5..11->"morning";in 12..17->"afternoon";else->"evening"}
    Text("Good $time, ${c.pref("user_name","Adeel")}",color=Mist)
    Text(c.pref("assistant_name","Deeli").ifBlank{"Deeli"},fontSize=34.sp,fontWeight=FontWeight.Light)
    Orb()
    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
        listOf("Battery" to battery,"Weather" to weather,"Network" to network).forEachIndexed{i,(label,v)->
            Column(Modifier.weight(1f).background(Color(0xff111e37),RoundedCornerShape(15.dp)).clickable{
                when(i){
                    1->scope.launch{weather="…";weather=runCatching{weather()}.getOrDefault("Retry")}
                    0->Lab.submit(c,"phone report")
                    else->go("Controls")
                }
            }.padding(10.dp)){
                Text(label,color=Mist,fontSize=12.sp)
                Text(v,color=Ice,fontFamily=FontFamily.Monospace,fontSize=16.sp)
            }
        }
    }
    Text("Weather requests Lahore online · Open-Meteo",fontSize=11.sp,color=Mist)
    if(!c.hearing().ready(c)||!c.persona().ready(c))TextButton({go("Models")}){Text("Install offline speech packs  →")}
    Lab.history.lastOrNull()?.let{Panel{Text(it.first,color=Mist);Text(it.second)}}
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
    var requested by rememberSaveable{mutableStateOf("")}
    val permissions=rememberLauncherForActivityResult(RequestMultiplePermissions()){result->
        if(requested.isNotEmpty()){
            if(c.checkSelfPermission(Manifest.permission.RECORD_AUDIO)==0)Ear.start(c,requested) else Lab.state="Allow microphone access"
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
    fun go(p:String){
        keyboard?.hide()
        if(page=="Self Check" && p!=page)test?.cancel()
        page=p
        scope.launch{drawer.close()}
    }
    fun start(m:String){
        if(test!=null)return
        if(Lab.mode.isNotBlank()){Lab.stop(c);return}
        if(!c.hearing().ready(c)){go("Models");return}
        requested=m
        permissions.launch(if(Build.VERSION.SDK_INT>=33)arrayOf(Manifest.permission.RECORD_AUDIO,Manifest.permission.POST_NOTIFICATIONS) else arrayOf(Manifest.permission.RECORD_AUDIO))
    }
    fun system(a:String,pkg:Boolean=false){
        runCatching{c.startActivity(if(pkg)Intent(a,Uri.parse("package:${c.packageName}")) else Intent(a))}.onFailure{Lab.state="Open this permission in Android Settings"}
    }
    BackHandler(page!="Home"||drawer.isOpen){go("Home")}
    val sections=listOf("Home","Chat","Controls","Scan","Memories","Models","Settings","Profile","Notifications","Self Check","Welcome")
    ModalNavigationDrawer(drawerState=drawer,drawerContent={
        ModalDrawerSheet(drawerContainerColor=Deep){
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)){
                Text("QUANTUM   /   LAB",color=Ice,letterSpacing=3.sp,modifier=Modifier.padding(15.dp))
                sections.forEach{p->NavigationDrawerItem({Text(p)},page==p,{go(p)})}
            }
        }
    }){
        Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Deep,Color(0xff101632),Deep))).safeDrawingPadding().imePadding().padding(horizontal=14.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                TextButton({scope.launch{drawer.open()}}){Text("☰",fontSize=23.sp)}
                Text(if(page=="Home")"ORBIT  /  01" else page,Modifier.weight(1f),letterSpacing=1.sp,color=Ice,fontFamily=FontFamily.Monospace)
                Text(if(Lab.paused)"Paused" else if(Voice.speaking)"Speaking" else if(Lab.busy)"Thinking" else if(Lab.mode!="")Lab.mic else "Local",
                    Modifier.background(Color(0xff113447),RoundedCornerShape(50)).padding(horizontal=11.dp,vertical=6.dp),color=Ice,fontSize=12.sp)
            }
            key(page){
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical=6.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    when(page){
                        "Home"->Home(::go)
                        "Welcome"->{
                            Text("Meet Deeli",fontSize=32.sp)
                            Panel{
                                Text("Your phone, offline.",color=Ice)
                                Text("Type immediately or install voice packs. One tap listens once. Continuous keeps the mic open across apps until Stop or task removal. Nearby speech can trigger commands. Enable Hey Deeli in Settings for a wake gate.")
                                Button({AppPrefs.putBool(c,"lab_intro",true);go("Models")}){Text("Choose models")}
                                TextButton({AppPrefs.putBool(c,"lab_intro",true);go("Home")}){Text("Use typed commands")}
                            }
                            Panel{
                                Text("For hands-free control",color=Lilac)
                                Text("Allow notifications, display over other apps and set Deeli battery use to Unrestricted. Swipe away to end the session.")
                                TextButton({go("Settings")}){Text("Set up phone access")}
                            }
                        }
                        "Controls"->Instruments()
                        "Chat"->{
                            Text("SESSION   /   NEWEST FIRST",color=Mist)
                            if(Lab.history.isEmpty())Text("Try “phone ki halat”, “set volume to 40” or “18 x 4”.")
                            Lab.history.asReversed().forEach{(a,b)->Panel{Text(a,color=Lilac);Text(b)}}
                        }
                        "Models"->{
                            Text("Choose a recognizer, a voice and optional conversation. Download or import each matching file from the master ZIP. Keep this app open during installation.")
                            Text("Hindi Piper voices · approximate Urdu pronunciation · personal, noncommercial use. Vosk Hindi covers shared spoken vocabulary. English uses a separate pack.",color=Mist)
                            if(upload.isNotEmpty())Text(upload,color=Ice)
                            Pack.entries.forEach{p->
                                Panel{
                                    Text(p.title,color=Ice)
                                    Text("${p.bytes} bytes",fontFamily=FontFamily.Monospace)
                                    val status=p.status
                                    if(p.ready(c))Text("Installed",color=Lilac)
                                    else{
                                        Text(status.ifBlank{"${p.partial(c).length()} bytes cached"})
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
                                Text("SPEECH   /   ON DEVICE",color=Ice)
                                Toggle("English listening and replies • off for Roman Urdu","english"){Lab.stop(c)}
                                Toggle("Female voice • off for male","female"){Lab.interrupt()}
                                Toggle("Require Hey Deeli in Continuous","wake")
                                TextButton({go("Models")}){Text("Manage models")}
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
                        "Profile"->Panel{
                            Text("LOCAL PROFILE",color=Ice)
                            Field("Your name","user_name","Adeel")
                            Field("Assistant","assistant_name","Deeli")
                            Field("Conversation preferences","custom_instructions")
                        }
                        "Scan"->Panel{
                            Text("STUDY   /   TEXT EXTRACTION",color=Ice)
                            Text("Replace the current study file with text or a searchable PDF. First 60 pages, 12 MB maximum. Ask “study photosynthesis” in Chat.")
                            Button({packName="";document.launch(arrayOf("application/pdf","text/plain"))}){Text("Choose document")}
                            Text(upload,color=Ice)
                            if(Library.file(c).exists())Text(Roman.render(Library.file(c).bufferedReader().use{it.readLine().orEmpty().take(260)}))
                            TextButton({go("Chat")}){Text("Ask a question")}
                        }
                        "Memories","Notifications"->{
                            val list=if(page=="Memories")AppPrefs.memories(c)+AppPrefs.journal(c)+AppPrefs.skills(c).map{it.first+" · "+it.second}+AppPrefs.phrases(c).map{it.key+" → "+it.value} else AppPrefs.notifications(c)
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
            if(Lab.partial.isNotEmpty()||Lab.state!="Ready")Text(Lab.partial.ifBlank{Lab.state},fontSize=12.sp,maxLines=2,color=Mist)
            if(Lab.mode!=""||Lab.busy||test!=null||Lab.paused){
                Row{
                    if(test==null)TextButton({Lab.pause()}){Text(if(Lab.paused)"Resume" else "Pause")}
                    TextButton({test?.cancel();Lab.stop(c)}){Text("■  Stop",color=Color(0xffffb4b0))}
                }
            }
            if(test==null && page in listOf("Home","Chat","Scan","Memories")){
                Row(verticalAlignment=Alignment.CenterVertically){
                    OutlinedTextField(input,{input=it.take(800)},Modifier.weight(1f),placeholder={Text("Ask Deeli")},maxLines=2,shape=RoundedCornerShape(22.dp))
                    TextButton({
                        if(input.isBlank())start("Once") else{Lab.submit(c,input);input="";keyboard?.hide();if(page!="Home")go("Chat")}
                    }){Text(if(input.isBlank())"Mic" else "Run")}
                }
            }
            if(!WindowInsets.isImeVisible){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically){
                    TextButton({go(if(page=="Home")"Chat" else "Home")}){Text(if(page=="Home")"Chat" else "Home",fontSize=13.sp)}
                    Button({start("Continuous")},contentPadding=PaddingValues(11.dp)){Text(if(Lab.mode!="")"Stop mic" else "Continuous",fontSize=13.sp)}
                    TextButton({go("Controls")}){Text("Controls",fontSize=13.sp)}
                }
            }
        }
    }
}
