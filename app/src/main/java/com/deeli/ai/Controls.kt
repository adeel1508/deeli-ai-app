package com.deeli.ai

import android.accessibilityservice.AccessibilityService
import android.app.ActivityManager
import android.content.*
import android.hardware.*
import android.media.AudioManager
import android.os.*
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.*

object Controls{
    val actions=linkedMapOf("Notifications" to "notifications kholo","Recents" to "recent apps","Home" to "go home","Back" to "go back",
        "Torch +" to "torch on","Torch −" to "torch off","Wi-Fi" to "wifi settings","Bluetooth" to "bluetooth settings",
        "Play" to "play music","Pause" to "pause music","Next" to "next song","Sound" to "sound settings",
        "GPS" to "location settings","Data" to "data settings","Display" to "display settings","Power" to "battery saver settings")
    private val screens=mapOf("wifi settings" to Settings.ACTION_WIFI_SETTINGS,"bluetooth settings" to Settings.ACTION_BLUETOOTH_SETTINGS,
        "location settings" to Settings.ACTION_LOCATION_SOURCE_SETTINGS,"data settings" to Settings.ACTION_WIRELESS_SETTINGS,
        "battery saver settings" to Settings.ACTION_BATTERY_SAVER_SETTINGS,"sound settings" to Settings.ACTION_SOUND_SETTINGS,
        "display settings" to Settings.ACTION_DISPLAY_SETTINGS,"hotspot settings" to Settings.ACTION_WIRELESS_SETTINGS)
    fun run(c:Context,s:String,en:Boolean):String?{
        val key=when(s){
            "wifi kholo","wifi","wi-fi","open wifi","wi fi settings","wi fi kholo","wifi on","wifi off","turn on wifi","turn off wifi"->"wifi settings"
            "bluetooth kholo","bluetooth","open bluetooth","bluetooth on","bluetooth off","turn on bluetooth","turn off bluetooth"->"bluetooth settings"
            "location kholo","gps kholo"->"location settings"
            "data kholo"->"data settings"
            "screen ki roshni","display kholo"->"display settings"
            else->s
        }
        screens[key]?.let{
            c.startActivity(Intent(it).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return if(en)"Opened $key." else "Settings khol di hain."
        }
        val id=when(s){
            "notifications kholo","show notifications","open notifications"->AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
            "quick settings","quick settings kholo","open quick settings"->AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS
            "recent apps","recent apps kholo","show recent apps"->AccessibilityService.GLOBAL_ACTION_RECENTS
            "go home","home","ghar jao","home screen"->AccessibilityService.GLOBAL_ACTION_HOME
            "go back","back","wapas","wapas jao"->AccessibilityService.GLOBAL_ACTION_BACK
            else->null
        }
        if(id!=null)return if(DeeliAccessibilityService.instance?.performGlobalAction(id)==true)if(en)"Done." else "Ho gaya." else "Enable Accessibility"
        if(s in listOf("phone health","phone ki halat","device report","phone report","battery temperature","battery ka temperature","system report")){
            val info=ActivityManager.MemoryInfo()
            c.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
            val temp=c.registerReceiver(null,IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,-1)
            return "RAM ${info.availMem/1000000} MB ${if(en)"available" else "khali"}. Battery ${if(temp!=null&&temp>0)"${temp/10f}°C" else "—"}. ${c.network()}."
        }
        Regex("""(?:set )?(volume|awaz|brightness|roshni)(?: to)? (\d{1,3})(?: ?%| percent)?(?: karo)?""").matchEntire(s)?.let{
            val v=it.groupValues[2].toInt().coerceIn(0,100)
            if(it.groupValues[1] in listOf("volume","awaz")){
                val audio=c.getSystemService(AudioManager::class.java)
                audio.setStreamVolume(3,(audio.getStreamMaxVolume(3)*v/100f).roundToInt(),0)
            }else{
                if(!Settings.System.canWrite(c)){
                    c.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,android.net.Uri.parse("package:${c.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    return "Allow Modify system settings"
                }
                check(Settings.System.putInt(c.contentResolver,Settings.System.SCREEN_BRIGHTNESS,(v*255/100).coerceAtLeast(5)))
            }
            return "${it.groupValues[1]} $v%"
        }
        return null
    }
}

@Composable fun Instruments(){
    val c=LocalContext.current
    var lux by remember{mutableStateOf("—")}
    var bearing by remember{mutableStateOf("—")}
    var tilt by remember{mutableStateOf("—")}
    DisposableEffect(c){
        val sm=c.getSystemService(SensorManager::class.java)
        val listener=object:SensorEventListener{
            override fun onAccuracyChanged(s:Sensor?,a:Int)=Unit
            override fun onSensorChanged(e:SensorEvent){
                val v=e.values
                when(e.sensor.type){
                    Sensor.TYPE_LIGHT->lux="${v[0].toInt()} lx"
                    Sensor.TYPE_ACCELEROMETER->tilt="${Math.toDegrees(atan2(hypot(v[0],v[1]),abs(v[2])).toDouble()).roundToInt()}°"
                    Sensor.TYPE_ROTATION_VECTOR->{
                        val matrix=FloatArray(9)
                        SensorManager.getRotationMatrixFromVector(matrix,v)
                        bearing="${(Math.toDegrees(SensorManager.getOrientation(matrix,FloatArray(3))[0].toDouble()).roundToInt()+360)%360}°"
                    }
                }
            }
        }
        listOf(1,5,11).forEach{sm.getDefaultSensor(it)?.let{sensor->sm.registerListener(listener,sensor,180000)}}
        onDispose{sm.unregisterListener(listener)}
    }
    Panel{
        Text("SENSOR ARRAY    /    LIVE",color=Ice)
        Text("Light   $lux     Tilt   $tilt     North   $bearing")
        Text("Hold flat in portrait. A dash means no reading.",color=Mist)
    }
    Panel{
        for(name in listOf("Volume","Brightness")){
            var value by remember{mutableFloatStateOf(if(name=="Volume"){
                val a=c.getSystemService(AudioManager::class.java)
                a.getStreamVolume(3)*100f/a.getStreamMaxVolume(3)
            }else Settings.System.getInt(c.contentResolver,Settings.System.SCREEN_BRIGHTNESS,127)*100f/255)}
            Text("$name   ${value.roundToInt()}%")
            Slider(value,{value=it},valueRange=0f..100f,onValueChangeFinished={Lab.submit(c,"$name ${value.roundToInt()}")})
        }
    }
    Controls.actions.entries.chunked(2).forEach{pair->
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            for((name,cmd) in pair)OutlinedButton({Lab.submit(c,cmd)},Modifier.weight(1f)){Text(name)}
        }
    }
}
