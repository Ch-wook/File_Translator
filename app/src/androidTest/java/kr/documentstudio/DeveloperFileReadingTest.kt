package kr.documentstudio

import android.widget.EditText
import android.webkit.WebView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import kr.documentstudio.core.Format
import kr.documentstudio.data.DocumentRepository
import kr.documentstudio.ui.LineNumberEditText
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.UUID

class DeveloperFileReadingTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private val context get()=compose.activity
    private val vm get()=ViewModelProvider(context)[EditorViewModel::class.java]
    private val device get()=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private fun input(name: String,text: String)=File(context.cacheDir,"tests/developer-${UUID.randomUUID()}/$name").apply {parentFile!!.mkdirs();writeText(text)}
    private fun uri(file: File)=FileProvider.getUriForFile(context,context.packageName+".testfiles",file)
    private fun ready(){compose.waitUntil(30000){!vm.state.value.busy&&vm.state.value.session!=null};compose.waitForIdle()}
    private fun <T: android.view.View> find(root: android.view.View,type: Class<T>): T? {
        if(type.isInstance(root))return type.cast(root)
        if(root is android.view.ViewGroup)for(i in 0 until root.childCount)find(root.getChildAt(i),type)?.let {return it}
        return null
    }
    private fun evidence(name: String,value: JSONObject){File(context.getExternalFilesDir(null),"native-reading-ux/$name.json").apply {parentFile!!.mkdirs();writeText(value.toString(2))}}
    @Test fun envOpensReadonlyAndPreservesFilenameEncodingAndSavedContent(){
        val source="NAME=한글\r\nHEADER=%PDF-1.7\r\nSYNTHETIC_VALUE=fixture-only\r\n"
        val original=input(".env",source);val hash=DocumentRepository.digest(original)
        compose.runOnUiThread {vm.open(uri(original))};ready()
        assertEquals(Format.TXT,vm.state.value.session!!.format);assertEquals(".env",vm.state.value.session!!.name)
        lateinit var editor: LineNumberEditText
        compose.runOnUiThread {editor=find(context.window.decorView,LineNumberEditText::class.java)!!;assertTrue(editor.documentReadOnly);assertEquals(source,editor.text.toString())}
        compose.onNodeWithTag("edit-document").performClick();compose.waitForIdle()
        val expected=source+"ADDED=새 값\r\n"
        compose.runOnUiThread {assertFalse(editor.documentReadOnly);editor.text.append("ADDED=새 값\r\n")};compose.waitForIdle()
        assertEquals(expected,vm.state.value.session!!.edits.text)
        val target=input(".env.local","")
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        var request: android.content.Intent?=null
        val monitor=object: android.app.Instrumentation.ActivityMonitor(){
            override fun onStartActivity(intent: android.content.Intent): android.app.Instrumentation.ActivityResult? {
                if(intent.action!=android.content.Intent.ACTION_CREATE_DOCUMENT)return null
                request=android.content.Intent(intent)
                return android.app.Instrumentation.ActivityResult(android.app.Activity.RESULT_OK,android.content.Intent().setData(uri(target)))
            }
        }
        instrumentation.addMonitor(monitor)
        try{
            compose.onNodeWithContentDescription("문서 메뉴").performClick()
            compose.onNodeWithText("다른 이름으로 저장").performClick()
            compose.waitUntil(30000){!vm.state.value.busy && vm.state.value.session?.uri==uri(target).toString()}
            assertEquals("application/octet-stream",request?.type)
            assertEquals(".env",request?.getStringExtra(android.content.Intent.EXTRA_TITLE))
        }finally{instrumentation.removeMonitor(monitor)}
        ready()
        assertEquals(expected,target.readText());assertEquals(hash,DocumentRepository.digest(original))
        val reopened=runBlocking {vm.repository.open(uri(target))}
        assertEquals(".env.local",reopened.name);assertEquals(Format.TXT,reopened.format);assertEquals(expected,reopened.edits.text)
        evidence("developer-env",JSONObject().put("readonlyFirst",true).put("preservedCrLfAndKorean",true).put("sourceUnchanged",true).put("savedAndReopened",true).put("originalFilenamePreserved",true).put("createDocumentContractPreservesExtension",true))
    }
    @Test fun readonlyTextFlingContinuesAfterFingerReleaseWithoutMutation(){
        val original=input("trace.log",(1..8000).joinToString("\n"){"줄 $it 한글 문서 보기 ABC"})
        val hash=DocumentRepository.digest(original)
        compose.runOnUiThread {vm.open(uri(original))};ready()
        lateinit var editor: LineNumberEditText
        compose.runOnUiThread {editor=find(context.window.decorView,LineNumberEditText::class.java)!!;assertTrue(editor.documentReadOnly);editor.clearFocus()}
        val point=IntArray(2);compose.runOnUiThread {editor.getLocationOnScreen(point)}
        val atRelease=java.util.concurrent.atomic.AtomicInteger(-1)
        val positions=java.util.Collections.synchronizedList(mutableListOf<Int>())
        compose.runOnUiThread {
            editor.setOnTouchListener {view,event->if(event.actionMasked==android.view.MotionEvent.ACTION_UP)atRelease.set(view.scrollY);false}
            editor.setOnScrollChangeListener {_,_,y,_,_->if(atRelease.get()>=0&&positions.size<500)positions.add(y)}
        }
        try{
            assertTrue(device.swipe(point[0]+editor.width/2,point[1]+editor.height*4/5,point[0]+editor.width/2,point[1]+editor.height/4,8))
            assertTrue("Actual finger UP reaches the reader",atRelease.get()>=0)
            compose.waitUntil(5000){var y=0;compose.runOnUiThread {y=editor.scrollY};y>atRelease.get()+20}
            val samples=synchronized(positions){positions.toList()}
            assertTrue("The reader must not jump back during its coast",samples.zipWithNext().all {(a,b)->b>=a-2})
        }finally{
            compose.runOnUiThread {editor.stopReaderScroll();editor.setOnTouchListener(null);editor.setOnScrollChangeListener(null)}
            evidence("text-kinetic-observation",JSONObject().put("atActualFingerUp",atRelease.get()).put("positionsAfterUp",org.json.JSONArray(synchronized(positions){positions.toList()})).put("height",editor.height).put("layoutHeight",editor.layout?.height ?: -1))
        }
        assertEquals(hash,DocumentRepository.digest(original));assertFalse(vm.state.value.session!!.dirty)
        evidence("text-kinetic-scroll",JSONObject().put("actualAndroidTouch",true).put("afterReleaseMotion",true).put("sourceUnchanged",true))
    }
    @Test fun markdownRestoresPositionAfterItsRealBodyLoads(){
        val original=input("README.md",(1..400).joinToString("\n\n"){"## 절 $it\n\n긴 한글 설명 문단 ABC 123"})
        val hash=DocumentRepository.digest(original);val session=runBlocking {vm.repository.open(uri(original))}
        context.getSharedPreferences("reading-position",0).edit().putInt(session.id+":mdY",1500).commit()
        compose.runOnUiThread {vm.restore(session.id)};ready()
        compose.waitUntil(30000){var loaded=false;compose.runOnUiThread {val web=find(context.window.decorView,WebView::class.java);loaded=web!=null&&web.contentHeight>5000&&web.scrollY>=1450};loaded}
        assertEquals(hash,DocumentRepository.digest(original));assertFalse(vm.state.value.session!!.dirty)
        evidence("markdown-reopen-position",JSONObject().put("realBodyLoaded",true).put("restoredAfterParse",true).put("sourceUnchanged",true))
    }
}
