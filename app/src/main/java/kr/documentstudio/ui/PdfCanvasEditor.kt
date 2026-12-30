package kr.documentstudio.ui

import android.content.Context
import android.graphics.*
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kr.documentstudio.DocumentActions
import kr.documentstudio.core.DocumentChange
import kr.documentstudio.data.*
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

class PdfEditorController {
    var readPosition: (() -> Pair<Int,Int>)?=null
    var selected by mutableStateOf<Any?>(null)
    var zoom by mutableFloatStateOf(1f)
    var setZoom: (Float)->Unit={}
    var fitPage: ()->Unit={}
    var apply: ()->Unit={}
    var cancel: ()->Unit={}
    var deleteImage: ()->Unit={}
}

/** Interactive PDF scene: hit regions reference exact content-stream strings and image occurrences. */
class PdfObjectCanvas(context: Context): FrameLayout(context) {
    var bitmap: Bitmap?=null
    var textRuns: List<PdfBodyRun> = emptyList()
    var images: List<PdfImagePlacement> = emptyList()
    var editable=false
        set(value) {
            if(field==value) return
            field=value
            if(!value) {
                input?.clearFocus()
                (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(windowToken,0)
                clearSelection(false)
            }
            input?.isEnabled=value
        }
    var selection: Any?=null;private set
    var onSelection: (Any?)->Unit={}
    var onScale: (Float)->Unit={}
    var onScaleStart: (() -> Unit)?=null
    var onScaleAt: ((Float,Float,Float)->Unit)?=null
    var onScaleEnd: (() -> Unit)?=null
    var onDoubleTapAt: ((Float,Float)->Unit)?=null
    private var doubleTapZooming=false
    private val tapDetector=android.view.GestureDetector(context,object: android.view.GestureDetector.SimpleOnGestureListener(){
        override fun onDown(e: MotionEvent)=!editable
        override fun onDoubleTap(e: MotionEvent): Boolean {if(editable)return false;doubleTapZooming=true;onDoubleTapAt?.invoke(e.x,e.y);return true}
    })
    private var scaling=false
    private var scaleEnded=true
    private val scaleDetector=android.view.ScaleGestureDetector(context,object: android.view.ScaleGestureDetector.SimpleOnScaleGestureListener(){
        override fun onScaleBegin(detector: android.view.ScaleGestureDetector): Boolean {scaling=true;scaleEnded=false;onScaleStart?.invoke();return true}
        override fun onScale(detector: android.view.ScaleGestureDetector): Boolean {onScaleAt?.invoke(detector.scaleFactor,detector.focusX,detector.focusY) ?: onScale(detector.scaleFactor);return true}
        override fun onScaleEnd(detector: android.view.ScaleGestureDetector) {if(!scaleEnded){scaleEnded=true;onScaleEnd?.invoke()}}
    })
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        if(!editable)tapDetector.onTouchEvent(event)
        if(doubleTapZooming){if(event.actionMasked==MotionEvent.ACTION_UP || event.actionMasked==MotionEvent.ACTION_CANCEL)doubleTapZooming=false;return true}
        if(event.pointerCount>1 || scaling) {parent?.requestDisallowInterceptTouchEvent(true);if(event.actionMasked==MotionEvent.ACTION_UP || event.actionMasked==MotionEvent.ACTION_CANCEL){scaling=false;if(!scaleEnded){scaleEnded=true;onScaleEnd?.invoke()};parent?.requestDisallowInterceptTouchEvent(false)};return true}
        // Retain the first DOWN so the scale detector receives POINTER_DOWN/MOVE.
        // Parents may still intercept ordinary one-finger scrolling.
        return super.dispatchTouchEvent(event) || (!editable && event.actionMasked==MotionEvent.ACTION_DOWN)
    }
    override fun onSizeChanged(w: Int,h: Int,oldw: Int,oldh: Int) {
        super.onSizeChanged(w,h,oldw,oldh)
        val run=selection as? PdfBodyRun ?: return;val bounds=run.bounds ?: return;val editor=input ?: return
        val rect=rectangle(bounds.x,bounds.y,bounds.width,bounds.height)
        editor.textSize=(rect.height()/resources.displayMetrics.scaledDensity/1.1f).coerceAtLeast(6f)
        editor.layoutParams=LayoutParams((width-rect.left).toInt().coerceAtLeast(1),rect.height().toInt().coerceAtLeast(32)).apply {leftMargin=rect.left.toInt();topMargin=rect.top.toInt()}
    }
    var onPreview: (DocumentChange)->Unit={}
    var onCommit: (DocumentChange)->Unit={}
    var onCancelPreview: ()->Unit={}
    var page=0
    private var input: EditText?=null
    private var dirtyText: String?=null
    private var imageFrame: RectF?=null
    private var down=PointF()
    private var resizing=false
    private var moved=false
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    init {setWillNotDraw(false);contentDescription="PDF 원본 페이지 직접 편집";clipChildren=false}
    private fun rectangle(x: Float,y: Float,w: Float,h: Float)=RectF(x*width/100,y*height/100,(x+w)*width/100,(y+h)*height/100)
    private fun imageChange(image: PdfImagePlacement,rect: RectF)=DocumentChange("pdf.transformImage",page.toString(),mapOf("id" to image.id.toString(),"expected" to image.token,"x" to (rect.left*100/width).toString(),"y" to (rect.top*100/height).toString(),"width" to (rect.width()*100/width).toString(),"height" to (rect.height()*100/height).toString()))
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas);bitmap?.takeUnless {it.isRecycled}?.let {canvas.drawBitmap(it,null,RectF(0f,0f,width.toFloat(),height.toFloat()),paint)}
        val rect=when(val item=selection) {
            is PdfImagePlacement->imageFrame ?: rectangle(item.x,item.y,item.width,item.height)
            is PdfBodyRun->item.bounds?.let {rectangle(it.x,it.y,it.width,it.height)}
            else->null
        }
        rect?.let {paint.color=Color.rgb(0,122,255);paint.style=Paint.Style.STROKE;paint.strokeWidth=2f*resources.displayMetrics.density;canvas.drawRect(it,paint)
            if(selection is PdfImagePlacement) {paint.style=Paint.Style.FILL;canvas.drawCircle(it.right,it.bottom,6f*resources.displayMetrics.density,paint)}
            paint.style=Paint.Style.FILL
        }
    }
    fun clearSelection(commit: Boolean=true) {
        val item=selection
        if(commit && editable && item is PdfBodyRun && dirtyText!=null && dirtyText!=item.text) onCommit(DocumentChange("pdf.replaceText",page.toString(),mapOf("id" to item.id.toString(),"expected" to item.text,"text" to dirtyText!!)))
        input?.let {removeView(it)};input=null;dirtyText=null;selection=null;imageFrame=null;onSelection(null);invalidate()
    }
    fun syncInput(value: String) {
        val editor=input ?: return
        if(editor.text.toString()==value) return
        val start=editor.selectionStart.coerceIn(0,value.length);val end=editor.selectionEnd.coerceIn(0,value.length)
        editor.tag=true;editor.setText(value);editor.setSelection(start,end);editor.tag=false;dirtyText=value
    }
    private fun selectText(run: PdfBodyRun,x: Float) {
        selection=run;dirtyText=null;onSelection(run)
        val bounds=run.bounds ?: return;val rect=rectangle(bounds.x,bounds.y,bounds.width,bounds.height)
        val editor=EditText(context).apply {
            setSingleLine(true);setPadding(0,0,0,0);setBackgroundColor(Color.TRANSPARENT)
            // The PDF renderer paints the exact original-font glyphs; this transparent
            // input supplies selection, IME and cursor only, in the same page rectangle.
            setTextColor(Color.TRANSPARENT);highlightColor=0x44326ac0;gravity=Gravity.TOP
            textSize=(rect.height()/resources.displayMetrics.scaledDensity/1.1f).coerceAtLeast(6f)
            typeface=Typeface.create(run.font.substringAfter('+'),Typeface.NORMAL)
            contentDescription="선택한 PDF 본문";imeOptions=EditorInfo.IME_ACTION_DONE
            setText(run.text);setSelection(((x-rect.left)/rect.width()*run.text.length).toInt().coerceIn(0,run.text.length))
            addTextChangedListener(object: TextWatcher {
                override fun beforeTextChanged(s: CharSequence?,start: Int,count: Int,after: Int) {}
                override fun onTextChanged(s: CharSequence?,start: Int,before: Int,count: Int) {
                    if(tag==true || !editable) return
                    dirtyText=s.toString();onPreview(DocumentChange("pdf.replaceText",page.toString(),mapOf("id" to run.id.toString(),"expected" to run.text,"text" to s.toString())))
                }
                override fun afterTextChanged(s: Editable?) {}
            })
            setOnEditorActionListener {_,action,_->if(action==EditorInfo.IME_ACTION_DONE) {clearSelection();true} else false}
        }
        input=editor;addView(editor,LayoutParams((width-rect.left).toInt().coerceAtLeast(1),rect.height().toInt().coerceAtLeast(32)).apply {leftMargin=rect.left.toInt();topMargin=rect.top.toInt()})
        editor.requestFocus();(context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(editor,InputMethodManager.SHOW_IMPLICIT)
        invalidate()
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if(!editable || width==0 || height==0) return false
        when(event.actionMasked) {
            MotionEvent.ACTION_DOWN->{
                val current=selection as? PdfImagePlacement
                val currentRect=current?.let {rectangle(it.x,it.y,it.width,it.height)}
                val handle=18f*resources.displayMetrics.density
                resizing=currentRect!=null && kotlin.math.hypot(event.x-currentRect.right,event.y-currentRect.bottom)<=handle
                val image=if(resizing) current else images.lastOrNull {rectangle(it.x,it.y,it.width,it.height).contains(event.x,event.y)}
                if(image!=null) {
                    clearSelection();selection=image;onSelection(image);imageFrame=rectangle(image.x,image.y,image.width,image.height)
                    down=PointF(event.x,event.y);moved=false;parent.requestDisallowInterceptTouchEvent(true);invalidate();return true
                }
                val text=textRuns.lastOrNull {it.bounds?.let {b->rectangle(b.x,b.y,b.width,b.height).apply {inset(-4f,-4f)}.contains(event.x,event.y)}==true}
                clearSelection();if(text!=null) {selectText(text,event.x);return true};return false
            }
            MotionEvent.ACTION_MOVE->{val image=selection as? PdfImagePlacement ?: return false
                val original=rectangle(image.x,image.y,image.width,image.height)
                val dx=event.x-down.x;val dy=event.y-down.y
                if(kotlin.math.hypot(dx,dy)<4f && !moved) return true
                moved=true
                val frame=if(resizing) RectF(original.left,original.top,(original.right+dx).coerceIn(original.left+8f,width.toFloat()),(original.bottom+dy).coerceIn(original.top+8f,height.toFloat()))
                    else RectF(original).apply {offset(dx.coerceIn(-original.left,width-original.right),dy.coerceIn(-original.top,height-original.bottom))}
                imageFrame=frame;onPreview(imageChange(image,frame));invalidate();return true
            }
            MotionEvent.ACTION_UP->{val image=selection as? PdfImagePlacement
                if(image!=null && moved) imageFrame?.let {onCommit(imageChange(image,it))}
                parent.requestDisallowInterceptTouchEvent(false);performClick();return image!=null
            }
            MotionEvent.ACTION_CANCEL->{imageFrame=null;moved=false;onCancelPreview();parent.requestDisallowInterceptTouchEvent(false);invalidate();return true}
        };return false
    }
    override fun performClick(): Boolean {super.performClick();return true}
}

@Composable
@OptIn(kotlinx.coroutines.FlowPreview::class)
fun PdfCanvasEditor(s: Session,page: Int,vm: DocumentActions,busy: Boolean,readOnly: Boolean=true,controller: PdfEditorController?=null,initialZoom: Float=1f,onZoomChanged: (Float)->Unit={},initialOffset: Int=0,onPositionChanged: (Int)->Unit={}) {
    val scope=rememberCoroutineScope()
    val darkDesk=isSystemInDarkTheme()
    val density=androidx.compose.ui.platform.LocalDensity.current
    val screenWidth=androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    var viewportPixels by remember {mutableIntStateOf(with(density){screenWidth.dp.roundToPx()})}
    val verticalPosition=key(s.id,page){rememberScrollState(initialOffset.coerceAtLeast(0))}
    val positionChanged by rememberUpdatedState(onPositionChanged)
    LaunchedEffect(verticalPosition){snapshotFlow {verticalPosition.value}.distinctUntilChanged().debounce(180).collect {positionChanged(it)}}
    val horizontalPosition=rememberScrollState()
    var canvas by remember(s.id,page) {mutableStateOf<PdfObjectCanvas?>(null)}
    var selected by remember(s.base,page) {mutableStateOf<Any?>(null)}
    var bitmap by remember(s.base,page) {mutableStateOf<Bitmap?>(null)}
    var runs by remember(s.base,page) {mutableStateOf(emptyList<PdfBodyRun>())}
    var images by remember(s.base,page) {mutableStateOf(emptyList<PdfImagePlacement>())}
    var failure by remember(s.base,page) {mutableStateOf<String?>(null)}
    var previewJob by remember {mutableStateOf<Job?>(null)}
    var previewRevision by remember {mutableIntStateOf(0)}
    var zoom by rememberSaveable {mutableFloatStateOf(initialZoom.coerceIn(.25f,3f))}
    var targetZoom by remember(s.id,page) {mutableFloatStateOf(zoom)}
    var liveScale by remember(s.id,page) {mutableFloatStateOf(1f)}
    var liveTranslation by remember(s.id,page) {mutableStateOf(Offset.Zero)}
    var isPinching by remember(s.id,page) {mutableStateOf(false)}
    var zoomBadgeVisible by remember(s.id,page) {mutableStateOf(false)}
    var scrollSyncJob by remember(s.id,page) {mutableStateOf<Job?>(null)}
    var zoomAnimJob by remember(s.id,page) {mutableStateOf<Job?>(null)}
    var zoomBadgeJob by remember(s.id,page) {mutableStateOf<Job?>(null)}
    fun holdZoomBadge() {
        zoomBadgeJob?.cancel()
        zoomBadgeJob=null
        if(!zoomBadgeVisible) zoomBadgeVisible=true
    }
    fun releaseZoomBadge() {
        zoomBadgeVisible=true
        zoomBadgeJob?.cancel()
        zoomBadgeJob=scope.launch {delay(850);zoomBadgeVisible=false}
    }
    val zoomChanged by rememberUpdatedState(onZoomChanged)
    LaunchedEffect(zoom){zoomChanged(zoom)}
    val requestedRaster=PdfRasterBudget.requestedWidth((viewportPixels-with(density){24.dp.roundToPx()}).coerceAtLeast(1),zoom)
    var renderedRaster by remember(s.base,page) {mutableIntStateOf(0)}
    val owned=remember(s.base,page) {mutableSetOf<Bitmap>()}
    fun display(image: Bitmap,raster: Int=requestedRaster) {val old=bitmap;bitmap=image;renderedRaster=raster;canvas?.bitmap=image;canvas?.invalidate();owned+=image;if(old!==image) {owned.remove(old);canvas?.post {old?.recycle()} ?: old?.recycle()}}
    suspend fun render(values: Map<String,String>,change: DocumentChange?=null): Triple<Bitmap,List<PdfBodyRun>,List<PdfImagePlacement>> {
        var produced: Bitmap?=null
        try {return withContext(Dispatchers.IO) {
            if(change==null && values.isEmpty() && s.edits.strokes.isEmpty()) {
                val text=if(readOnly) emptyList() else PdfBodyText.runs(s.base,page).filter {it.bounds!=null}
                val graphics=if(readOnly) emptyList() else PdfImages.list(s.base,page)
                val image=PdfEngine.renderForViewport(s.base,page,requestedRaster,annotationPages=s.pdf?.annotatedPages);produced=image
                return@withContext Triple(image,text,graphics)
            }
            val file=File.createTempFile("pdf-scene-",".pdf",s.base.parentFile)
            val changed=File.createTempFile("pdf-scene-change-",".pdf",s.base.parentFile)
            try {
                PdfEngine.write(s.base,file,s.edits.strokes,false,values,s.edits.layers)
                val source=if(change!=null) {PdfEngine.change(file,changed,change);changed} else file
                val text=if(readOnly) emptyList() else PdfBodyText.runs(source,page).filter {it.bounds!=null};val graphics=if(readOnly) emptyList() else PdfImages.list(source,page)
                val image=PdfEngine.renderForViewport(source,page,requestedRaster);produced=image
                Triple(image,text,graphics)
            } finally {file.delete();changed.delete()}
        }} catch(e: CancellationException) {produced?.recycle();throw e}
    }
    fun show(scene: Triple<Bitmap,List<PdfBodyRun>,List<PdfImagePlacement>>) {
        display(scene.first)
        // An initial VIEW render may finish after EDIT metadata was loaded.
        // A render that intentionally skipped metadata must not erase that data.
        if(!readOnly || scene.second.isNotEmpty() || scene.third.isNotEmpty()) {runs=scene.second;images=scene.third}
    }
    LaunchedEffect(s.base,page,s.edits.values,s.edits.strokes) {
        delay(120)
        try {show(render(s.edits.values));failure=null}
        catch(e: CancellationException) {throw e}
        catch(e: Exception) {failure=e.message ?: "페이지 편집 결과를 표시하지 못했습니다."}
    }
    LaunchedEffect(bitmap,readOnly,requestedRaster,isPinching,s.base,page,s.edits.values,s.edits.strokes) {
        // Zoom only rerenders the clean native page. It never reparses text/images or
        // serializes pending edits. Edited scenes keep the existing preview until saved.
        if(!isPinching && readOnly && bitmap!=null && s.edits.values.isEmpty() && s.edits.strokes.isEmpty() && renderedRaster!=requestedRaster) {
            delay(180)
            var produced: Bitmap?=null
            try {
                val image=withContext(Dispatchers.IO){PdfEngine.renderForViewport(s.base,page,requestedRaster,annotationPages=s.pdf?.annotatedPages).also {produced=it}}
                display(image,requestedRaster)
            } catch(e: CancellationException){produced?.recycle();throw e}
            catch(e: Exception){failure=e.message ?: "확대 페이지를 표시하지 못했습니다."}
        }
    }
    DisposableEffect(s.base,page) {onDispose {previewJob?.cancel();canvas?.bitmap=null;owned.forEach {it.recycle()};owned.clear()}}
    fun resetPreview() {
        previewJob?.cancel();previewRevision++
        previewJob=scope.launch {try {show(render(s.edits.values));failure=null} catch(e: CancellationException) {throw e} catch(e: Exception) {failure=e.message}}
    }
    fun preview(change: DocumentChange) {
        if(readOnly || busy) return
        if(change.type=="pdf.replaceText") {
            val key=PdfTextEdits.key(page,change.arguments.getValue("id").toInt())
            vm.field(key,PdfTextEdits.value(s.edits.values[key],change.arguments.getValue("expected"),change.arguments.getValue("text")))
            return
        }
        previewJob?.cancel();val revision=++previewRevision
        previewJob=scope.launch {
            delay(120)
            try {
                val scene=render(s.edits.values,change)
                if(revision==previewRevision) {display(scene.first);failure=null} else scene.first.recycle()
            } catch(e: CancellationException) {throw e}
            catch(e: Exception) {failure=e.message ?: "이미지 편집 결과를 표시하지 못했습니다."}
        }
    }
    LaunchedEffect(readOnly,s.base,page) {
        if(readOnly) canvas?.clearSelection(false)
        else if(s.edits.values.isEmpty() && s.edits.strokes.isEmpty()) {
            try {
                val metadata=withContext(Dispatchers.IO) {PdfBodyText.runs(s.base,page).filter {it.bounds!=null} to PdfImages.list(s.base,page)}
                runs=metadata.first;images=metadata.second
            } catch(e: CancellationException) {throw e} catch(e: Exception) {failure=e.message}
        } else resetPreview()
    }
    Column(Modifier.fillMaxSize().background(if(darkDesk) ComposeColor(0xFF111216) else ComposeColor(0xFFECECF1)).testTag("pdf-direct-editor")) {
        SideEffect {
            controller?.selected=selected;controller?.zoom=targetZoom
            controller?.apply={canvas?.clearSelection()}
            controller?.cancel={
                val text=selected as? PdfBodyRun
                if(text!=null){val key=PdfTextEdits.key(page,text.id);vm.field(key,PdfTextEdits.value(s.edits.values[key],text.text,text.text))}
                canvas?.clearSelection(false);resetPreview()
            }
            controller?.deleteImage={if(!readOnly&&!busy)(selected as? PdfImagePlacement)?.let {image->canvas?.clearSelection(false);vm.change(DocumentChange("pdf.deleteImage",page.toString(),mapOf("id" to image.id.toString(),"expected" to image.token)))}}
        }
        failure?.let {Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(8.dp))}
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().then(Modifier.onSizeChanged {viewportPixels=it.width})) {
            val viewportW=with(density){maxWidth.toPx()}
            val viewportH=with(density){maxHeight.toPx()}
            val pageWidth=(maxWidth-24.dp).coerceAtLeast(1.dp)
            val pageWidthPx=with(density){pageWidth.toPx()}
            val padPx=with(density){12.dp.toPx()}
            val viewportCenter=Offset(viewportW/2f,viewportH/2f)
            val image=bitmap
            fun zoomAtViewport(target: Float,oldFocus: Offset,newFocus: Offset) {
                val next=target.coerceIn(.25f,3f);val ratio=next/zoom
                targetZoom=next
                val aspect=if(image!=null && image.width>0) image.height.toFloat()/image.width.toFloat() else 842f/595f
                val nextContentW=pageWidthPx*next+2f*padPx
                val nextContentH=pageWidthPx*next*aspect+2f*padPx
                val maxScrollX=(nextContentW-viewportW).coerceAtLeast(0f)
                val maxScrollY=(nextContentH-viewportH).coerceAtLeast(0f)
                val canvasX=(oldFocus.x-padPx+horizontalPosition.value).coerceAtLeast(0f)
                val canvasY=(oldFocus.y-padPx+verticalPosition.value).coerceAtLeast(0f)
                val sx=(horizontalPosition.value+canvasX*(ratio-1)-(newFocus.x-oldFocus.x)).coerceIn(0f,maxScrollX).toInt()
                val sy=(verticalPosition.value+canvasY*(ratio-1)-(newFocus.y-oldFocus.y)).coerceIn(0f,maxScrollY).toInt()
                val dx=sx-horizontalPosition.value
                val dy=sy-verticalPosition.value
                zoom=next
                liveScale=1f
                if(dx!=0 || dy!=0) {
                    // Offset on the layout frame so there is zero 1-frame snap before ScrollState settles.
                    liveTranslation=Offset(-dx.toFloat(),-dy.toFloat())
                    scrollSyncJob?.cancel()
                    scrollSyncJob=scope.launch {
                        withFrameNanos{}
                        horizontalPosition.scrollTo(sx)
                        verticalPosition.scrollTo(sy)
                        liveTranslation=Offset.Zero
                    }
                } else {
                    scrollSyncJob?.cancel()
                    liveTranslation=Offset.Zero
                }
            }
            fun animateZoomTo(target: Float,focus: Offset) {
                val end=target.coerceIn(.25f,3f)
                targetZoom=end
                val start=zoom
                if(abs(end-start)<0.005f) {
                    liveScale=1f;liveTranslation=Offset.Zero;isPinching=false;releaseZoomBadge();return
                }
                zoomAnimJob?.cancel()
                val initialScale=liveScale
                val initialTx=liveTranslation.x
                val initialTy=liveTranslation.y
                val endScale=end/start
                val endTx=focus.x-focus.x*endScale
                val endTy=focus.y-focus.y*endScale
                zoomAnimJob=scope.launch {
                    isPinching=true
                    holdZoomBadge()
                    val progress=Animatable(0f)
                    var committed=false
                    try {
                        progress.animateTo(1f,tween(165,easing=FastOutSlowInEasing)) {
                            val t=value
                            liveScale=initialScale+(endScale-initialScale)*t
                            liveTranslation=Offset(
                                initialTx+(endTx-initialTx)*t,
                                initialTy+(endTy-initialTy)*t
                            )
                        }
                        zoomAtViewport(end,focus,focus)
                        committed=true
                    } finally {
                        if(!committed) {
                            liveScale=1f
                            liveTranslation=Offset.Zero
                        }
                        isPinching=false
                        releaseZoomBadge()
                    }
                }
            }
            val commitPinchZoom by rememberUpdatedState<(Float,Offset,Offset)->Unit>(::zoomAtViewport)
            val animateZoomAction by rememberUpdatedState<(Float,Offset)->Unit>(::animateZoomTo)
            val currentZoomValue by rememberUpdatedState(zoom)
            SideEffect {
                controller?.setZoom={next->
                    val clamped=next.coerceIn(.25f,3f)
                    targetZoom=clamped
                    controller.zoom=clamped
                    animateZoomAction(clamped,viewportCenter)
                }
                controller?.fitPage={
                    if(image!=null) {
                        val fit=minOf(1f,(maxHeight.value-24).coerceAtLeast(1f)/(pageWidth.value*image.height/image.width)).coerceIn(.25f,3f)
                        targetZoom=fit
                        controller.zoom=fit
                        animateZoomAction(fit,viewportCenter)
                    }
                }
            }
            if(image==null) Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center) {if(failure==null) CircularProgressIndicator(strokeWidth=2.5.dp,modifier=Modifier.size(28.dp)) else Text("페이지를 편집 가능한 상태로 표시하지 못했습니다.")}
            else Box(Modifier.fillMaxSize().pointerInput(s.id,page,busy) {
                if(busy) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed=false,pass=PointerEventPass.Initial)
                    var activePinch=false
                    var startZoom=1f
                    var anchorFocus=Offset.Zero
                    var currentFocus=Offset.Zero
                    var scale=1f
                    fun commit() {
                        if(!activePinch) return
                        activePinch=false
                        val finalZoom=(startZoom*scale).coerceIn(.25f,3f)
                        commitPinchZoom(finalZoom,anchorFocus,currentFocus)
                        isPinching=false
                        releaseZoomBadge()
                    }
                    try {
                        do {
                            val event=awaitPointerEvent(PointerEventPass.Initial)
                            if(event.changes.count {it.pressed}>=2) {
                                val centroid=event.calculateCentroid()
                                val prevCentroid=event.calculateCentroid(useCurrent=false)
                                val validCentroid=centroid.x.isFinite() && centroid.y.isFinite()
                                val factor=event.calculateZoom().takeIf {it.isFinite() && it>0f} ?: 1f
                                if(!activePinch) {
                                    zoomAnimJob?.cancel()
                                    scrollSyncJob?.cancel()
                                    activePinch=true
                                    isPinching=true
                                    startZoom=currentZoomValue
                                    anchorFocus=if(prevCentroid.x.isFinite() && prevCentroid.y.isFinite()) prevCentroid else if(validCentroid) centroid else viewportCenter
                                    currentFocus=if(validCentroid) centroid else anchorFocus
                                    scale=factor.coerceIn(.25f/startZoom,3f/startZoom)
                                    holdZoomBadge()
                                } else {
                                    scale=(scale*factor).coerceIn(.25f/startZoom,3f/startZoom)
                                    if(validCentroid) currentFocus=centroid
                                }
                                liveScale=scale
                                liveTranslation=Offset(
                                    currentFocus.x-anchorFocus.x*scale,
                                    currentFocus.y-anchorFocus.y*scale
                                )
                                event.changes.forEach {it.consume()}
                            } else if(activePinch) {
                                commit()
                            }
                        } while(event.changes.any {it.pressed})
                    } finally {
                        commit()
                    }
                }
            }) {
                Box(Modifier.fillMaxSize().graphicsLayer {
                    transformOrigin=TransformOrigin(0f,0f)
                    scaleX=liveScale
                    scaleY=liveScale
                    translationX=liveTranslation.x
                    translationY=liveTranslation.y
                }.verticalScroll(verticalPosition).horizontalScroll(horizontalPosition).padding(12.dp)) {
                    Surface(shape=RoundedCornerShape(4.dp),color=ComposeColor.White,shadowElevation=3.dp) {
                        AndroidView(factory={context->PdfObjectCanvas(context).also {canvas=it}},update={view->
                            view.bitmap=image;view.page=page
                            view.onScaleStart=null
                            view.onScaleAt=null
                            view.onScaleEnd=null
                            view.onDoubleTapAt={x,y->
                                val target=if(currentZoomValue<1.8f) 2f else 1f
                                val vx=x+padPx-horizontalPosition.value
                                val vy=y+padPx-verticalPosition.value
                                animateZoomAction(target,Offset(vx,vy))
                            }
                            view.onScale={};view.editable=!busy && !readOnly;view.textRuns=runs;view.images=images;view.onSelection={selected=it}
                            (view.selection as? PdfBodyRun)?.let {run->
                                val pending=s.edits.values[PdfTextEdits.key(page,run.id)]
                                val value=pending?.let {org.json.JSONObject(it).getString("text")} ?: runs.firstOrNull {it.id==run.id}?.text
                                if(value!=null) view.syncInput(value)
                            }
                            view.onPreview={preview(it)};view.onCancelPreview={resetPreview()};view.onCommit={if(!readOnly && !busy && it.type!="pdf.replaceText") {previewJob?.cancel();previewRevision++;vm.change(it)}};view.invalidate()
                        },modifier=Modifier.width(pageWidth*zoom).aspectRatio(image.width.toFloat()/image.height))
                    }
                }
                PdfZoomBadge(
                    visible=zoomBadgeVisible,
                    percentProvider={((zoom*liveScale).coerceIn(.25f,3f)*100f).roundToInt()},
                    modifier=Modifier.align(Alignment.TopCenter).padding(top=12.dp)
                )
            }
        }
    }
}
