package com.deeli.ai

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlin.math.*

@Composable fun Label(text:String,color:Color=Mist){
    Text(text,color=color,fontSize=11.sp,lineHeight=15.sp,letterSpacing=1.sp,fontFamily=FontFamily.Monospace)
}
fun Modifier.grid()=drawBehind{
    val step=28.dp.toPx()
    for(i in 0..(size.width/step).toInt())drawLine(Ice.copy(.035f),Offset(i*step,0f),Offset(i*step,size.height))
    for(i in 0..(size.height/step).toInt())drawLine(Ice.copy(.035f),Offset(0f,i*step),Offset(size.width,i*step))
}
fun Modifier.glass()=background(Brush.linearGradient(listOf(Color(0xdd102339),Color(0xe20c142a),Color(0xd2151732))),RoundedCornerShape(18.dp))
    .border(1.dp,Brush.linearGradient(listOf(Ice.copy(.32f),Mist.copy(.06f),Lilac.copy(.28f))),RoundedCornerShape(18.dp))
    .drawBehind{
        val p=8.dp.toPx()
        drawLine(Ice.copy(.77f),Offset(2*p,0f),Offset(4*p,0f),2f)
        drawLine(Lilac.copy(.6f),Offset(size.width-4*p,size.height),Offset(size.width-2*p,size.height),2f)
    }

@Composable fun Panel(body:@Composable ColumnScope.()->Unit){
    Column(Modifier.fillMaxWidth().glass().padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp),content=body)
}

@Composable fun Glyph(id:String,tint:Color=Ice,side:Int=22){
    Canvas(Modifier.size(side.dp)){
        val u=size.width/24
        val w=u*1.65f
        fun pt(x:Int,y:Int)=Offset(u*x,u*y)
        fun line(x:Int,y:Int,a:Int,b:Int)=drawLine(tint,pt(x,y),pt(a,b),w,StrokeCap.Round)
        fun ring(x:Int,y:Int,r:Int)=drawCircle(tint,u*r,pt(x,y),style=Stroke(w))
        fun box(x:Int,y:Int,a:Int,b:Int)=drawRoundRect(tint,pt(x,y),Size(u*a,u*b),CornerRadius(2*u),Stroke(w))
        when(id){
            "Home"->{line(2,11,12,3);line(12,3,22,11);line(5,9,5,21);line(5,21,19,21);line(19,21,19,9);line(12,16,12,21)}
            "Chat"->{box(2,3,20,15);line(6,18,6,22);line(6,22,11,18);for(x in 7..17 step 5)drawCircle(tint,u*1.2f,pt(x,11))}
            "Scan"->{repeat(4){rotate(it*90f){line(3,9,3,3);line(3,3,9,3)}};line(5,12,19,12)}
            "Battery"->{box(2,6,18,12);line(23,10,23,14);for(x in 6..12 step 3)line(x,10,x,14)}
            "Weather"->{ring(12,12,5);repeat(8){rotate(it*45f){line(12,2,12,4)}}}
            "Network"->{for(i in 0..3)line(4+i*5,20,4+i*5,16-i*4)}
            "Settings"->{ring(12,12,8);ring(12,12,3);repeat(8){rotate(it*45f){line(12,1,12,4)}}}
            "Controls"->{for(i in 0..2){val x=if(i==1)15 else 8;val y=5+i*7;line(2,y,x-3,y);ring(x,y,2);line(x+3,y,22,y)}}
            "Mic"->{box(9,2,6,13);drawArc(tint,0f,180f,false,pt(5,5),Size(14*u,14*u),style=Stroke(w));line(12,19,12,22)}
            "Menu"->{line(3,5,21,5);line(3,12,16,12);line(3,19,21,19)}
            "Next"->{line(9,5,16,12);line(16,12,9,19)}
            "Back"->{line(16,5,9,12);line(9,12,16,19)}
            else->{ring(12,12,9);for(x in 6..18 step 3)line(x,12-abs(3-(x%6)),x,12+abs(3-(x%6)))}
        }
    }
}

@Composable fun BottomBar(page:String,go:(String)->Unit){
    Row(Modifier.fillMaxWidth().padding(vertical=7.dp).glass().padding(vertical=3.dp)){
        for(id in listOf("Home","Chat","Scan","Controls","Settings")){
            val ink=if(id==page)Ice else Mist
            Column(Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).clickable{go(id)}.padding(vertical=6.dp),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(3.dp)){
                Glyph(id,ink,20)
                Text(id,color=ink,fontSize=11.sp,lineHeight=14.sp)
            }
        }
    }
}

@Composable fun activityLabel()=when{
    Lab.paused->"Paused"
    Voice.speaking->"Speaking"
    Lab.busy->Lab.state
    Lab.mode.isNotBlank()->Lab.mic
    else->"Standby"
}
@Composable fun Orb(height:Dp,activate:()->Unit){
    val mode=activityLabel()
    val active=mode!="Standby" && mode!="Paused"
    val ink=when(mode){"Speaking"->Lilac;"Thinking","Preparing voice"->Color(0xffffba80);"Listening"->Color(0xff44ffd3);else->Ice}
    val phase=remember{mutableFloatStateOf(0f)}
    LaunchedEffect(active){
        while(isActive){
            delay(if(active)32L else 160L)
            phase.floatValue=(phase.floatValue+if(active)1.5f else 1.8f)%360f
        }
    }
    Box(Modifier.height(height).fillMaxWidth().graphicsLayer().clickable(onClickLabel="Listen once",onClick=activate),contentAlignment=Alignment.Center){
        Canvas(Modifier.fillMaxSize()){
            val t=phase.floatValue
            val pulse=if(active) Lab.level.coerceIn(0f,1f) else 0f
            val r=size.minDimension*(.273f+.022f*pulse)
            val brush=Brush.sweepGradient(listOf(ink,Lilac,Color(0xff645dff),ink,Color(0xffedfcff),ink),center)
            fun radial(col:Color,p:Offset,rr:Float)=drawCircle(Brush.radialGradient(listOf(col,Color.Transparent),p,rr),rr,p)
            radial(ink.copy(.15f),center,r*1.8f)
            drawCircle(Brush.radialGradient(0f to Deep,.62f to Deep,.86f to ink.copy(.18f),1f to Color.Transparent,center=center,radius=r*1.15f),r*1.15f)
            fun point(d:Float,k:Float):Offset{
                val angle=d*PI.toFloat()/180
                return center+Offset(cos(angle),sin(angle))*k*r
            }
            repeat(96){i->
                val a=i*3.75f
                drawLine(ink.copy(if(i%8==0).65f else .23f),point(a,1.46f),point(a,if(i%8==0)1.39f else 1.435f),1.dp.toPx())
            }
            for(i in 0..2){
                rotate(18f+60*i+t*.1f){
                    val rx=1.59f*r;val ry=(.59f+i*.08f)*r
                    drawOval(brush,center-Offset(rx,ry),Size(rx*2,ry*2),alpha=.52f,style=Stroke(.8.dp.toPx()))
                    val a=(t*(i+1)+i*133)*PI.toFloat()/180
                    val e=center+Offset(cos(a)*rx,sin(a)*ry)
                    radial(if(i==1)Lilac else ink,e,11.dp.toPx())
                    drawCircle(Color.White,2.5.dp.toPx(),e)
                }
            }
            rotate(t){
                for(i in 1..5)drawCircle(brush,r,alpha=.095f,style=Stroke(r*i*.062f))
                for(i in 0..8){
                    val path=Path()
                    for(j in 0..144){
                        val a=j*2.5f
                        val k=1+(.042f+.055f*pulse)*sin((a*5+i*24+t)*PI.toFloat()/180)+.027f*cos((a*9-i*28)*PI.toFloat()/180)
                        val p=point(a,k+i*.009f-.04f)
                        if(j==0)path.moveTo(p.x,p.y) else path.lineTo(p.x,p.y)
                    }
                    drawPath(path,brush,alpha=.65f,style=Stroke(.95.dp.toPx()))
                }
                drawCircle(brush,r,style=Stroke(1.6.dp.toPx()))
                repeat(3){i->drawArc(brush,i*120f,63f,false,center-Offset(r,r)*1.21f,Size(r,r)*2.42f,style=Stroke(1.4.dp.toPx()))}
            }
            if(active)for(i in -10..10){
                val h=(.02f+(.055f+pulse*.15f)*abs(sin(i*.7f+t*.12f)))*(1-abs(i)*.06f)*r
                val p=center+Offset(i*r*.047f,0f)
                drawLine(ink,p-Offset(0f,h),p+Offset(0f,h),2.dp.toPx(),StrokeCap.Round)
            }
        }
        if(!active)Glyph("Mic",ink,29)
    }
}
@Composable fun Home(go:(String)->Unit,start:(String)->Unit){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    val status=activityLabel()
    var temp by rememberSaveable{mutableStateOf("…")}
    var network by remember{mutableStateOf(c.network())}
    var battery by remember{mutableStateOf("—")}
    var hour by remember{mutableIntStateOf(12)}
    LaunchedEffect(Unit){runCatching{temp=weather()}.onFailure{temp="Retry"};while(true){
        hour=java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        network=c.network()
        val v=c.getSystemService(android.os.BatteryManager::class.java).getIntProperty(4)
        battery=if(v in 0..100)"$v%" else "—"
        delay(5000)
    }}
    val greeting=when(hour){in 5..11->"morning";in 12..17->"afternoon";else->"evening"}
    Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally){
        Label("GOOD ${greeting.uppercase()}, ${Roman.render(c.pref("user_name","Adeel")).uppercase()}",Mist)
        Text(Roman.render(c.pref("assistant_name","Deeli")).ifBlank{"Deeli"},fontSize=36.sp,lineHeight=44.sp,letterSpacing=1.sp,fontWeight=FontWeight.Light)
        Orb((LocalConfiguration.current.screenHeightDp*.39f).coerceIn(188f,354f).dp){start("Once")}
        Text(if(status=="Standby")"Tap orb once · Continuous for hands-free" else status,color=Ice,fontSize=15.sp)
        if(Lab.partial.isNotEmpty())Text(Lab.partial)
        TextButton({start("Continuous")}){Glyph("wave",Ice,18);Spacer(Modifier.width(8.dp));Text(if(Lab.mode=="")"Continuous" else "Stop microphone")}
    }
    Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
        for((label,v) in listOf("Battery" to battery,"Weather" to temp,"Network" to network)){
            Column(Modifier.weight(1f).glass().clickable{
                when(label){
                    "Weather"->scope.launch{temp="…";temp=runCatching{weather()}.getOrDefault("Retry")}
                    "Battery"->Lab.submit(c,"phone report")
                    else->go("Controls")
                }
            }.padding(11.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                Glyph(label,if(label=="Weather")Lilac else Ice,19)
                Text(label,color=Mist,fontSize=12.sp,lineHeight=16.sp)
                Text(v,color=Color.White,fontFamily=FontFamily.Monospace,fontSize=17.sp,lineHeight=22.sp)
            }
        }
    }
    Text("Lahore weather via Open-Meteo • tap to refresh",fontSize=11.sp,lineHeight=14.sp,color=Mist)
    if(!c.hearing().ready(c)||!c.persona().ready(c))TextButton({go("Models")}){Text("Set up offline voice  →")}
    Lab.history.lastOrNull()?.let{Panel{Text(it.first,color=Mist);Text(it.second)}}
}
