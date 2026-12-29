package com.deeli.ai

import android.content.Context
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.*
import java.net.*
import java.security.MessageDigest
import java.util.zip.ZipInputStream

private const val voices = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-hi_IN-"
enum class Pack(val title:String,val url:String,val bytes:Long,val hash:String) {
    Print("OCR · English","https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/4.1.0/eng.traineddata",4113088,"7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2"),
    Urdu("OCR · Urdu","https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/4.1.0/urd.traineddata",1398718,"62e8250ce2a994106e313a82e26a516a39e2cf159d0ce3c5b5008387fd0d555f"),
    English("Vosk English 0.15","https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip",41205931,"30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498"),
    Ear("Vosk Hindi 0.22","https://alphacephei.com/vosk/models/vosk-model-small-hi-0.22.zip",44458845,"7c50a10866889f0ac21d912c20537a055a597ed09fc1d3e5bcd798f9f0017e48"),
    Male("Pratham · male",voices+"pratham-medium-int8.tar.bz2",20987965,"20f568c56207c13b9a0d9478aec8b7d1449122e618aeebc7211f6abc942b58b7"),
    Female("Priyamvada · female",voices+"priyamvada-medium-int8.tar.bz2",21097319,"2997c7bbc211e524af83dfdffe7712942f10bd76c079a526af2e09d1f36a92f2"),
    Mind("Qwen 2.5 · 0.5B INT8","https://huggingface.co/litert-community/Qwen2.5-0.5B-Instruct/resolve/49bfd323c25c9dae2118906e1f3ffd16e0729b13/Qwen2.5-0.5B-Instruct_multi-prefill-seq_q8_ekv1280.task",546660344,"e608953f169aeb1bd7b9155fec2559825e08453fc209b84eda3a781ed0452fd2");

    var status by mutableStateOf("")
    var active by mutableStateOf(false)
    @Volatile private var pause=false
    fun path(c:Context)=File(c.filesDir,if(this==Print||this==Urdu)"tessdata/"+url.substringAfterLast('/') else if(this==Mind)"qwen.task" else if(this==Ear)"vosk-model-small-hi-0.22" else name)
    fun ready(c:Context)=when(this){
        Print,Urdu,Mind-> path(c).length()==bytes
        English,Ear->path(c).resolve("am/final.mdl").isFile && path(c).resolve("graph/HCLr.fst").isFile
        else->path(c).resolve("tokens.txt").isFile
    }
    fun partial(c:Context)=File(c.filesDir,"$name.part")
    fun fromFile(c:Context,u:android.net.Uri){
        check(!active && !ready(c))
        active=true
        pause=false
        status="Importing"
        try{
            synchronized(Pack::class.java){
                check(c.filesDir.usableSpace>bytes+100000000){"Free more space"}
                val tmp=partial(c)
                c.contentResolver.openInputStream(u)!!.use{src->
                    tmp.outputStream().use{out->
                        val buf=ByteArray(65536)
                        while(true){
                            check(!pause){"Paused"}
                            val n=src.read(buf)
                            if(n<0)break
                            if(out.channel.position()+n>bytes){tmp.delete();error("Wrong pack")}
                            out.write(buf,0,n)
                            status="Importing ${out.channel.position()*100/bytes}%"
                        }
                    }
                }
                if(tmp.length()!=bytes){tmp.delete();error("Wrong size")}
                install(c)
            }
        }catch(e:Exception){status=e.message?:"Import failed";throw e}
        finally{active=false}
    }
    fun toggle(c:Context){
        if(active){ pause=true; return }
        if(ready(c))return
        active=true
        pause=false
        status="Queued"
        CoroutineScope(Dispatchers.IO).launch {
            try { synchronized(Pack::class.java){install(c.applicationContext)} }
            catch(e:Exception){status=e.message ?: "Retry download"}
            finally {active=false}
        }
    }
    private fun install(c:Context){
        val tmp=partial(c)
        val dir=path(c)
        val reserve=when(this){English,Ear->100000000L; Mind->650000000L;else->50000000L}
        check(c.filesDir.usableSpace>bytes-tmp.length()+reserve){"Free more storage and retry"}
        fun checkpoint(){check(!pause){"Paused"}}
        checkpoint()
        if(tmp.length()<bytes){
            val con=URL(url).openConnection() as HttpURLConnection
            try {
                con.connectTimeout=15000
                con.readTimeout=20000
                con.setRequestProperty("Accept-Encoding","identity")
                val offset=tmp.length()
                if(offset>0) con.setRequestProperty("Range","bytes=$offset-")
                val code=con.responseCode
                check(code==200 || (code==206 && con.getHeaderField("Content-Range")?.startsWith("bytes $offset-")==true)){"Download HTTP $code"}
                con.inputStream.use { src->FileOutputStream(tmp,code==206).use { dst->
                    val buf=ByteArray(65536)
                    while(true){
                        checkpoint()
                        val n=src.read(buf)
                        if(n<0)break
                        check(dst.channel.position()+n<=bytes){"Unexpected file size"}
                        dst.write(buf,0,n)
                        status="${dst.channel.position()*100/bytes}%"
                    }
                }}
            } finally {con.disconnect()}
        }
        check(tmp.length()==bytes){"Incomplete · resume"}
        status="Verifying"
        val digest=MessageDigest.getInstance("SHA-256")
        tmp.inputStream().buffered().use { src->
            val b=ByteArray(65536)
            while(true){checkpoint();val n=src.read(b);if(n<0)break;digest.update(b,0,n)}
        }
        if(digest.digest().joinToString(""){"%02x".format(it)}!=hash){tmp.delete();error("Checksum failed · retry")}
        if(this==Mind||this==Print||this==Urdu){dir.parentFile!!.mkdirs();check(tmp.renameTo(dir))}
        else {
            status="Installing"
            val staging=File(c.filesDir,"$name.stage")
            staging.deleteRecursively()
            staging.mkdirs()
            fun unpack(entry:String,input:InputStream){
                checkpoint()
                val target=staging.resolve(entry.substringAfter('/')).canonicalFile
                require(target.path.startsWith(staging.canonicalPath+"/"))
                target.parentFile!!.mkdirs()
                target.outputStream().use { input.copyTo(it) }
            }
            if(this==Ear||this==English) ZipInputStream(tmp.inputStream().buffered()).use { stream->
                while(true){val e=stream.nextEntry?:break;if(!e.isDirectory)unpack(e.name,stream)}
            } else TarArchiveInputStream(BZip2CompressorInputStream(tmp.inputStream().buffered())).use { stream->
                while(true){val e=stream.nextEntry?:break;if(e.isFile)unpack(e.name,stream)}
            }
            if(dir.exists())dir.deleteRecursively()
            check(staging.renameTo(dir))
            tmp.delete()
        }
        check(ready(c))
        status="Ready"
    }
}
