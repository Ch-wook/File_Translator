package kr.documentstudio

import android.view.FrameMetrics
import android.view.Window
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import kr.documentstudio.data.DocumentRepository
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.UUID

/** Same input driver on baseline/candidate. Window frame times are not physical-device FPS. */
class ReaderScrollPerformanceTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private val context get()=compose.activity
    private val vm get()=ViewModelProvider(context)[EditorViewModel::class.java]
    private val device get()=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private fun ready(){compose.waitUntil(30000){!vm.state.value.busy&&vm.state.value.session!=null};compose.waitForIdle()}
    private fun sample(name: String,file: File){
        val hash=DocumentRepository.digest(file)
        val uri=FileProvider.getUriForFile(context,context.packageName+".testfiles",file)
        compose.runOnUiThread {vm.open(uri)};ready()
        if(name=="pdf")compose.waitUntil(30000){compose.onAllNodesWithContentDescription("연속 보기 1페이지").fetchSemanticsNodes().isNotEmpty()}
        val data=java.util.Collections.synchronizedList(mutableListOf<Double>())
        val thread=HandlerThread("reader-frame-measurement").apply {start()}
        val parts=java.util.Collections.synchronizedList(mutableListOf<JSONObject>())
        var dropped=0
        val listener=Window.OnFrameMetricsAvailableListener {_,metrics,count->
            val ms=metrics.getMetric(FrameMetrics.TOTAL_DURATION)/1e6
            if(ms>0&&ms<10000&&data.size<5000){
                data.add(ms)
                parts.add(JSONObject().put("total",ms).put("input",metrics.getMetric(FrameMetrics.INPUT_HANDLING_DURATION)/1e6)
                    .put("animation",metrics.getMetric(FrameMetrics.ANIMATION_DURATION)/1e6)
                    .put("measure",metrics.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION)/1e6).put("draw",metrics.getMetric(FrameMetrics.DRAW_DURATION)/1e6)
                    .put("sync",metrics.getMetric(FrameMetrics.SYNC_DURATION)/1e6).put("commands",metrics.getMetric(FrameMetrics.COMMAND_ISSUE_DURATION)/1e6)
                    .put("swap",metrics.getMetric(FrameMetrics.SWAP_BUFFERS_DURATION)/1e6)
                    .put("gpu",if(android.os.Build.VERSION.SDK_INT>=android.os.Build.VERSION_CODES.S) metrics.getMetric(FrameMetrics.GPU_DURATION)/1e6 else -1.0))
            }
            dropped+=count
        }
        fun findTextScrollY(): Int {
            fun scan(v: android.view.View): Int? {
                if(v is kr.documentstudio.ui.LineNumberEditText) return v.scrollY
                if(v is android.view.ViewGroup) for(i in 0 until v.childCount) scan(v.getChildAt(i))?.let {return it}
                return null
            }
            return scan(context.window.decorView) ?: -1
        }
        compose.runOnUiThread {context.window.addOnFrameMetricsAvailableListener(listener,Handler(thread.looper))}
        val root=context.window.decorView;val point=IntArray(2)
        var startScrollY=-1;var endScrollY=-1
        compose.runOnUiThread {root.getLocationOnScreen(point);if(name=="text")startScrollY=findTextScrollY()}
        val started=SystemClock.elapsedRealtime()
        try{
            repeat(6){
                assertTrue(device.swipe(root.width/2,root.height*3/4,root.width/2,root.height/3,12))
                SystemClock.sleep(180)
            }
            SystemClock.sleep(300)
            compose.runOnUiThread {if(name=="text")endScrollY=findTextScrollY()}
        }finally{compose.runOnUiThread {context.window.removeOnFrameMetricsAvailableListener(listener)};thread.quitSafely();thread.join(5000)}
        val values=synchronized(data){data.toList().sorted()}
        assertTrue("A frame comparison needs actual window frame samples",values.size>=10)
        assertEquals(hash,DocumentRepository.digest(file));assertFalse(vm.state.value.session!!.dirty)
        val result=JSONObject().put("samples",values.size).put("medianMs",values[values.size/2])
            .put("p95Ms",values[(kotlin.math.ceil(values.size*.95).toInt()-1).coerceIn(0,values.lastIndex)])
            .put("over16_67ms",values.count {it>16.667}).put("over32ms",values.count {it>32}).put("callbackDrops",dropped)
            .put("framePartsMs",JSONArray(synchronized(parts){parts.toList()})).put("durationMs",SystemClock.elapsedRealtime()-started).put("frameMs",JSONArray(values))
            .put("sourceUnchanged",true).put("physicalDeviceTested",false).put("bytes",file.length()).put("sixActualAndroidSwipes",true)
        if(name=="text" && startScrollY>=0 && endScrollY>=0) {
            result.put("startScrollY",startScrollY).put("endScrollY",endScrollY).put("scrollDistancePx",endScrollY-startScrollY)
        }
        File(context.getExternalFilesDir(null),"reader-scroll/$name.json").apply {parentFile!!.mkdirs();writeText(result.toString(2))}
    }
    @Test fun textWindowFrameSamples(){
        val file=File(context.cacheDir,"tests/scroll-${UUID.randomUUID()}.txt").apply {parentFile!!.mkdirs();writeText((1..10000).joinToString("\n"){"줄 $it 한국어 ABC 123"})}
        sample("text",file)
    }
    @Test fun pdfWindowFrameSamples(){
        val file=File(context.cacheDir,"tests/scroll-${UUID.randomUUID()}.pdf").apply {parentFile!!.mkdirs()}
        com.tom_roush.pdfbox.pdmodel.PDDocument().use {doc->
            repeat(100){index->val page=com.tom_roush.pdfbox.pdmodel.PDPage();doc.addPage(page)
                com.tom_roush.pdfbox.pdmodel.PDPageContentStream(doc,page).use {stream->
                    stream.setNonStrokingColor(20,60,150);stream.addRect(60f,400f,400f,200f);stream.fill()
                    stream.beginText();stream.setFont(com.tom_roush.pdfbox.pdmodel.font.PDType1Font.HELVETICA,18f);stream.newLineAtOffset(60f,700f);stream.showText("PAGE "+(index+1));stream.endText()
                }
            };doc.save(file)
        }
        sample("pdf",file)
    }
}
