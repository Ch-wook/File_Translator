package kr.documentstudio.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kr.documentstudio.data.*
import kotlin.math.*

private val readerSlots=Semaphore(2)

/** Isolated composable so reading liveScale during a pinch never recomposes the LazyColumn. */
@Composable
internal fun PdfZoomBadge(visible: Boolean,percentProvider: ()->Int,modifier: Modifier=Modifier) {
    AnimatedVisibility(
        visible=visible,
        enter=fadeIn(tween(110)),
        exit=fadeOut(tween(180)),
        modifier=modifier
    ) {
        val pct=percentProvider()
        Surface(
            shape=RoundedCornerShape(20.dp),
            color=Color(0xE01C1C1E),
            shadowElevation=4.dp
        ) {
            Text(
                "$pct%",
                color=Color.White,
                style=MaterialTheme.typography.labelMedium,
                fontWeight=FontWeight.SemiBold,
                modifier=Modifier.padding(horizontal=14.dp,vertical=6.dp)
            )
        }
    }
}

/** All logical pages remain in the lazy list; only nearby composed pages own rasters. */
@Composable
@OptIn(kotlinx.coroutines.FlowPreview::class)
fun PdfContinuousReader(s: Session,page: Int,navigationRequest: Int,busy: Boolean,horizontal: Boolean=false,
                        onVisiblePage: (Int)->Unit,onEditPage: ((Int)->Unit)?,initialZoom: Float=1f,
                        onZoomChanged: (Float)->Unit={},initialOffset: Int=0,initialAnchorPage: Int=page,
                        onPositionChanged: (Int,Int)->Unit={_,_->},controller: PdfEditorController?=null) {
    val count=s.pdf!!.pages
    val darkDesk=isSystemInDarkTheme()
    var renderer by remember(s.id) {mutableStateOf<PdfReadRenderer?>(null)}
    var rendererFailure by remember(s.id) {mutableStateOf(false)}
    var openRetry by remember(s.id) {mutableIntStateOf(0)}
    LaunchedEffect(s.base,s.edits.values,openRetry) {
        var opened: PdfReadRenderer?=null
        renderer=null;rendererFailure=false
        try {
            // One immutable working snapshot and native renderer per revision,
            // rather than reopening/re-serializing the whole PDF for every page.
            withContext(Dispatchers.IO){opened=PdfReadRenderer.open(s)}
            renderer=opened
            awaitCancellation()
        } catch(e: CancellationException){throw e}
        catch(e: Exception){rendererFailure=true}
        finally {
            if(renderer===opened)renderer=null
            withContext(NonCancellable+Dispatchers.IO){opened?.close()}
        }
    }
    val list=rememberLazyListState(initialAnchorPage.coerceIn(0,count-1),initialOffset.coerceAtLeast(0))
    val pan=rememberScrollState()
    val scope=rememberCoroutineScope()
    var panJob by remember {mutableStateOf<Job?>(null)}
    var zoomAnimJob by remember(s.id) {mutableStateOf<Job?>(null)}
    var zoomBadgeJob by remember(s.id) {mutableStateOf<Job?>(null)}
    val density=LocalDensity.current
    var seenNavigation by remember {mutableIntStateOf(navigationRequest)}
    val pager=rememberPagerState(initialPage=page.coerceIn(0,count-1),pageCount={count})
    var zoom by rememberSaveable(s.id) {mutableFloatStateOf(initialZoom.coerceIn(.5f,4f))}
    var targetZoom by remember(s.id) {mutableFloatStateOf(zoom)}
    var liveScale by remember(s.id) {mutableFloatStateOf(1f)}
    var liveTranslation by remember(s.id) {mutableStateOf(Offset.Zero)}
    var isPinching by remember(s.id) {mutableStateOf(false)}
    var zoomBadgeVisible by remember(s.id) {mutableStateOf(false)}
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
    val visiblePage by rememberUpdatedState(onVisiblePage)
    val positionChanged by rememberUpdatedState(onPositionChanged)
    LaunchedEffect(s.base,navigationRequest,horizontal) {
        if(seenNavigation!=navigationRequest){
            if(horizontal)pager.scrollToPage(page.coerceIn(0,count-1))
            else list.scrollToItem(page.coerceIn(0,count-1))
            seenNavigation=navigationRequest
        }
    }
    LaunchedEffect(list,pager,count,horizontal) {
        var previousPage=-1
        snapshotFlow {
            if(horizontal)pager.currentPage
            else {
                val anchor=list.firstVisibleItemIndex
                // At the bottom, a short/landscape last page can be wholly visible
                // while the previous page still occupies the viewport's top edge.
                if(!list.canScrollForward&&list.layoutInfo.visibleItemsInfo.any {it.index==count-1})count-1 else anchor
            }
        }.collect {index->
            val current=index.coerceIn(0,count-1)
            if(previousPage!=current){visiblePage(current);previousPage=current}
        }
    }
    // A scroll offset is not document state. Do not recompose the entire editor
    // for each pixel; the final live anchor is also sampled directly on close.
    LaunchedEffect(list,pager,horizontal) {
        snapshotFlow {if(horizontal)pager.currentPage to 0 else list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset}
            .distinctUntilChanged().debounce(180).collect {(anchor,offset)->positionChanged(anchor.coerceIn(0,count-1),offset)}
    }
    val moving by remember(list,pager,horizontal) {derivedStateOf {isPinching || if(horizontal)pager.isScrollInProgress else list.isScrollInProgress}}
    BoxWithConstraints(Modifier.fillMaxSize().background(if(darkDesk) Color(0xFF111216) else Color(0xFFECECF1))) {
        val viewportWidth=with(density){maxWidth.toPx()}
        val viewportHeight=with(density){maxHeight.toPx()}
        val gutter=with(density){12.dp.toPx()}
        val baseWidth=(maxWidth-24.dp).coerceAtLeast(1.dp)
        val basePixels=with(density){baseWidth.toPx()}
        fun changeZoom(value: Float,oldFocus: Offset,newFocus: Offset) {
            if(!value.isFinite())return
            val old=zoom
            val next=value.coerceIn(.5f,4f)
            val ratio=next/old
            targetZoom=next
            if(!horizontal) {
                val info=list.layoutInfo
                val anchor=info.visibleItemsInfo.firstOrNull {oldFocus.y>=it.offset && oldFocus.y<=it.offset+it.size}
                    ?: info.visibleItemsInfo.minByOrNull {abs((it.offset+it.size/2f)-oldFocus.y)}
                val first=info.visibleItemsInfo.firstOrNull {it.index==list.firstVisibleItemIndex}
                val padding=list.firstVisibleItemScrollOffset+(first?.offset ?: 0)
                if(anchor!=null) {
                    val within=(oldFocus.y-anchor.offset).coerceIn(0f,anchor.size.toFloat())
                    list.requestScrollToItem(anchor.index,(padding+within*ratio-newFocus.y).roundToInt().coerceAtLeast(0))
                }
                val oldLeft=max(gutter,(viewportWidth-basePixels*old)/2f)
                val newLeft=max(gutter,(viewportWidth-basePixels*next)/2f)
                val maxPan=(max(viewportWidth,basePixels*next+2f*gutter)-viewportWidth).coerceAtLeast(0f)
                val targetX=((pan.value+oldFocus.x-oldLeft)*ratio+newLeft-newFocus.x).coerceIn(0f,maxPan).roundToInt()
                val currentPan=pan.value
                val panDelta=targetX-currentPan
                zoom=next
                liveScale=1f
                if(panDelta!=0) {
                    // Compensate horizontally on the exact layout frame before ScrollState updates,
                    // preventing any 1-frame snap-back flash when pinch or double-tap commits.
                    liveTranslation=Offset(-panDelta.toFloat(),0f)
                    panJob?.cancel()
                    panJob=scope.launch {
                        withFrameNanos{}
                        pan.scrollTo(targetX)
                        liveTranslation=Offset.Zero
                    }
                } else {
                    panJob?.cancel()
                    liveTranslation=Offset.Zero
                }
            } else {
                zoom=next
                liveScale=1f
                liveTranslation=Offset.Zero
            }
        }
        fun animateZoomTo(target: Float,focus: Offset) {
            val end=target.coerceIn(.5f,4f)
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
                    changeZoom(end,focus,focus)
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
        val zoomAction by rememberUpdatedState<(Float,Offset,Offset)->Unit>(::changeZoom)
        val animateZoomAction by rememberUpdatedState<(Float,Offset)->Unit>(::animateZoomTo)
        val zoomValue by rememberUpdatedState(zoom)
        val center=Offset(viewportWidth/2f,viewportHeight/2f)
        SideEffect {
            controller?.readPosition={if(horizontal)pager.currentPage to 0 else list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset}
            controller?.zoom=targetZoom
            controller?.selected=null
            controller?.setZoom={next->
                val clamped=next.coerceIn(.5f,4f)
                targetZoom=clamped
                controller.zoom=clamped
                animateZoomAction(clamped,center)
            }
            controller?.fitPage={
                zoomAnimJob?.cancel()
                val index=if(horizontal)pager.currentPage else page.coerceIn(0,count-1)
                val size=s.pdf?.pageSizes?.getOrNull(index)
                val fit=if(size!=null)(viewportHeight-2*gutter)/(basePixels*size.height/size.width) else 1f
                zoomAction(min(1f,fit),center,center)
                if(!horizontal)list.requestScrollToItem(index,0)
                releaseZoomBadge()
            }
        }
        val gestures=Modifier.pointerInput(s.id,busy,horizontal) {
            if(busy)return@pointerInput
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed=false,pass=PointerEventPass.Initial)
                var activePinch=false
                var startZoom=1f
                var anchorFocus=Offset.Zero
                var currentFocus=Offset.Zero
                var scale=1f
                fun commitPinch() {
                    if(!activePinch) return
                    activePinch=false
                    val finalZoom=(startZoom*scale).coerceIn(.5f,4f)
                    zoomAction(finalZoom,anchorFocus,currentFocus)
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
                                panJob?.cancel()
                                activePinch=true
                                isPinching=true
                                startZoom=zoomValue
                                anchorFocus=if(prevCentroid.x.isFinite() && prevCentroid.y.isFinite()) prevCentroid else if(validCentroid) centroid else center
                                currentFocus=if(validCentroid) centroid else anchorFocus
                                scale=factor.coerceIn(.5f/startZoom,4f/startZoom)
                                holdZoomBadge()
                            } else {
                                scale=(scale*factor).coerceIn(.5f/startZoom,4f/startZoom)
                                if(validCentroid) currentFocus=centroid
                            }
                            liveScale=scale
                            liveTranslation=Offset(
                                currentFocus.x-anchorFocus.x*scale,
                                currentFocus.y-anchorFocus.y*scale
                            )
                            event.changes.forEach {it.consume()}
                        } else if(activePinch) {
                            commitPinch()
                        }
                    } while(event.changes.any {it.pressed})
                } finally {
                    commitPinch()
                }
            }
        }.pointerInput(s.id,busy) {
            if(!busy)detectTapGestures(onDoubleTap={point->animateZoomAction(if(zoomValue<1.8f)2f else 1f,point)})
        }
        val documentWidth=baseWidth*zoom
        val surfaceWidth=maxOf(maxWidth,documentWidth+24.dp)
        Box(Modifier.fillMaxSize().then(gestures)) {
            if(rendererFailure) {
                Column(Modifier.align(Alignment.Center).padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    Text("PDF 페이지를 준비하지 못했습니다. 원본 파일은 변경하지 않았습니다.")
                    TextButton({openRetry++},enabled=!busy){Text("다시 불러오기")}
                }
                return@Box
            }
            Box(Modifier.fillMaxSize().graphicsLayer {
                transformOrigin=TransformOrigin(0f,0f)
                scaleX=liveScale
                scaleY=liveScale
                translationX=liveTranslation.x
                translationY=liveTranslation.y
            }) {
                if(horizontal) HorizontalPager(pager,modifier=Modifier.fillMaxSize().semantics {contentDescription="PDF 가로 페이지 목록"},userScrollEnabled=!busy && zoom<=1f) {index->
                    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()).padding(12.dp)) {
                        ContinuousPage(s,index,busy,renderer,onEditPage?.let {callback->{callback(index)}},Modifier.width(documentWidth),moving)
                    }
                } else Box(Modifier.fillMaxSize().horizontalScroll(pan)) {
                    LazyColumn(Modifier.width(surfaceWidth).fillMaxHeight().semantics {
                        contentDescription="PDF 연속 페이지 목록"
                        stateDescription="${list.firstVisibleItemIndex}:${list.firstVisibleItemScrollOffset}"
                    },state=list,contentPadding=PaddingValues(12.dp),verticalArrangement=Arrangement.spacedBy(14.dp),userScrollEnabled=!busy) {
                        items(count,key={it}) {index->
                            Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.TopCenter) {
                                ContinuousPage(s,index,busy,renderer,onEditPage?.let {callback->{callback(index)}},Modifier.width(documentWidth),moving)
                            }
                        }
                    }
                }
            }
            PdfZoomBadge(
                visible=zoomBadgeVisible,
                percentProvider={((zoom*liveScale).coerceIn(.5f,4f)*100f).roundToInt()},
                modifier=Modifier.align(Alignment.TopCenter).padding(top=12.dp)
            )
        }
    }
}

@Composable
private fun ContinuousPage(s: Session,index: Int,busy: Boolean,renderer: PdfReadRenderer?,edit: (()->Unit)?,modifier: Modifier=Modifier,moving: Boolean=false) {
    val density=LocalDensity.current
    var viewportPixels by remember {mutableIntStateOf(with(density){360.dp.roundToPx()})}
    var retry by remember {mutableIntStateOf(0)}
    var failure by remember(s.base,index,retry) {mutableStateOf<String?>(null)}
    val ink=remember(s.edits.strokes,s.edits.layers,index) {kr.documentstudio.core.InkLayers.ordered(s.edits).filter {it.anchor=="pdf:$index"}}
    var bitmap by remember(s.base,index) {mutableStateOf<Bitmap?>(null)}
    var lastRequestedWidth by remember(s.base,index) {mutableIntStateOf(512)}
    // Newly visible pages paint a small real preview during a fling. Keep an
    // existing raster, then request the final resolution when movement settles.
    val desiredWidth=PdfRasterBudget.requestedWidth(viewportPixels.coerceAtLeast(1),1f)
    val rasterWidth=if(moving)if(bitmap!=null)lastRequestedWidth else minOf(512,desiredWidth) else desiredWidth
    val size=s.pdf?.pageSizes?.getOrNull(index)
    val aspect=if(size!=null)size.width/size.height else 595f/842f
    val owned=remember(s.base,index) {mutableSetOf<Bitmap>()}
    DisposableEffect(s.base,index) {onDispose {owned.forEach {it.recycle()};owned.clear()}}
    LaunchedEffect(s.base,index,s.edits.values,ink,retry,rasterWidth,renderer) {
        if(renderer==null)return@LaunchedEffect
        var produced: Bitmap?=null
        try {
            if(bitmap!=null)delay(180)
            readerSlots.withPermit {
                withContext(Dispatchers.IO) {
                    produced=renderer.render(index,rasterWidth)
                    val image=produced!!;val canvas=Canvas(image)
                    ink.forEach {drawStroke(canvas,it,image.width.toFloat(),image.height.toFloat())}
                }
            }
            val image=produced!!
            owned+=image;lastRequestedWidth=rasterWidth;bitmap=image;produced=null
        } catch(e: CancellationException) {produced?.recycle();throw e}
        catch(e: Exception) {produced?.recycle();failure="페이지를 표시하지 못했습니다. 다시 불러오세요."}
    }
    Surface(
        modifier=modifier.onSizeChanged {viewportPixels=it.width}.aspectRatio(aspect),
        shape=RoundedCornerShape(4.dp),
        color=Color.White,
        shadowElevation=3.dp
    ) {
        Box(Modifier.fillMaxSize()) {
            bitmap?.let {image->
                DisposableEffect(image) {onDispose {owned.remove(image);image.recycle()}}
                Image(image.asImageBitmap(),"연속 보기 ${index+1}페이지",modifier=Modifier.fillMaxSize())
            } ?: Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center) {
                if(failure==null)CircularProgressIndicator(strokeWidth=2.5.dp,modifier=Modifier.size(28.dp))
                else Column(Modifier.padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Text("${index+1} 페이지: $failure",color=Color(0xFF1C1C1E))
                    TextButton({failure=null;retry++},enabled=!busy) {Text("다시 불러오기")}
                }
            }
            Surface(
                modifier=Modifier.align(Alignment.BottomEnd).padding(8.dp),
                color=Color(0xBF1C1C1E),
                shape=RoundedCornerShape(10.dp)
            ) {
                if(edit!=null)TextButton(edit,enabled=!busy){Text("${index+1}페이지 필기",color=Color.White)}
                else Text("${index+1}",style=MaterialTheme.typography.labelSmall,color=Color.White,modifier=Modifier.padding(horizontal=8.dp,vertical=3.dp))
            }
        }
    }
}
