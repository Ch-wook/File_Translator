package kr.documentstudio.ui
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RenderNode
import android.os.Build
import android.text.Layout
import android.widget.EditText

// The Compose host uses a platform theme; AppCompat is used only by the isolated Office activity.
@android.annotation.SuppressLint("AppCompatCustomView")
class LineNumberEditText(context: Context): EditText(context) {
    var showLineNumbers: Boolean=true
        set(value) {if(field!=value){field=value;discardChunks()}}
    var wrapLines: Boolean=true
        set(value) {if(field!=value){field=value;discardChunks()}}
    var darkPage: Boolean=false
        set(value) {if(field!=value){field=value;discardChunks()}}
    var documentReadOnly: Boolean=true
        set(value) {if(field!=value){stopReaderScroll();discardChunks();field=value;invalidate()}}
    private val touchSlop: Int
    private val minFlingVelocity: Int
    private val maxFlingVelocity: Int
    init {
        val cfg=android.view.ViewConfiguration.get(context)
        touchSlop=cfg.scaledTouchSlop
        minFlingVelocity=cfg.scaledMinimumFlingVelocity
        maxFlingVelocity=cfg.scaledMaximumFlingVelocity
    }
    private var readerScroller: android.widget.OverScroller?=null
    private var flingActive=false
    private var selectingByLongPress=false
    private var velocity: android.view.VelocityTracker?=null
    private var downX=0f;private var downY=0f;private var lastX=0f;private var lastY=0f
    private var lastMoveTime=0L;private var lastMoveDx=0f;private var lastMoveDy=0f;private var lastMoveDt=0L
    private var readerDragging=false
    private fun maxScrollY(): Int {
        val current=layout ?: return 0
        return (current.height+compoundPaddingTop+compoundPaddingBottom-height).coerceAtLeast(0)
    }
    private fun maxScrollX(): Int {
        if(wrapLines)return 0
        val current=layout ?: return 0
        var maxX=0
        val first=current.getLineForVertical(scrollY.coerceAtLeast(0))
        val last=current.getLineForVertical((scrollY+height).coerceAtLeast(0))
        for(line in first..last)
            maxX=maxOf(maxX,kotlin.math.ceil(current.getLineRight(line).toDouble()).toInt()+compoundPaddingLeft+compoundPaddingRight-width)
        return maxX.coerceAtLeast(0)
    }
    private val flingStep: Runnable?=object: Runnable {
        override fun run() {
            val fling=readerScroller
            if(!documentReadOnly || fling==null || !fling.computeScrollOffset()) {
                flingActive=false;return
            }
            val maxX=maxScrollX();val maxY=maxScrollY()
            val targetX=fling.currX.coerceIn(0,maxX)
            val targetY=fling.currY.coerceIn(0,maxY)
            val oldX=scrollX;val oldY=scrollY
            if(targetX!=oldX || targetY!=oldY) scrollTo(targetX,targetY)
            val atXEdge=(targetX==0 && fling.finalX<=0) || (targetX==maxX && fling.finalX>=maxX)
            val atYEdge=(targetY==0 && fling.finalY<=0) || (targetY==maxY && fling.finalY>=maxY)
            val stoppedAtEdge=targetX==oldX && targetY==oldY && atXEdge && atYEdge
            if(!fling.isFinished && !stoppedAtEdge) postOnAnimation(this)
            else {fling.forceFinished(true);flingActive=false}
        }
    }
    fun stopReaderScroll(){
        flingActive=false
        flingStep?.let {removeCallbacks(it)}
        readerScroller?.forceFinished(true)
    }
    override fun isSuggestionsEnabled(): Boolean = !documentReadOnly && super.isSuggestionsEnabled()
    override fun performLongClick(): Boolean {selectingByLongPress=true;stopReaderScroll();return super.performLongClick()}
    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        if(!documentReadOnly || event.pointerCount>1){stopReaderScroll();velocity?.recycle();velocity=null;readerDragging=false;return super.onTouchEvent(event)}
        when(event.actionMasked){
            android.view.MotionEvent.ACTION_DOWN->{
                stopReaderScroll();selectingByLongPress=false;readerDragging=false
                downX=event.x;downY=event.y;lastX=event.x;lastY=event.y
                lastMoveTime=event.eventTime;lastMoveDx=0f;lastMoveDy=0f;lastMoveDt=0L
                velocity?.recycle();velocity=android.view.VelocityTracker.obtain().also {it.addMovement(event)}
            }
            android.view.MotionEvent.ACTION_MOVE->{
                velocity?.addMovement(event)
                if(!selectingByLongPress && !readerDragging && kotlin.math.hypot(event.x-downX,event.y-downY)>touchSlop){
                    readerDragging=true;cancelLongPress();parent?.requestDisallowInterceptTouchEvent(true)
                    val cancel=android.view.MotionEvent.obtain(event);cancel.action=android.view.MotionEvent.ACTION_CANCEL
                    try{super.onTouchEvent(cancel)}finally{cancel.recycle()}
                }
                if(readerDragging){
                    val dx=event.x-lastX;val dy=event.y-lastY
                    if(dx!=0f || dy!=0f){
                        val dt=(event.eventTime-lastMoveTime).coerceAtLeast(1L)
                        lastMoveDx=dx;lastMoveDy=dy;lastMoveDt=dt;lastMoveTime=event.eventTime
                    }
                    val nextX=(scrollX-dx).toInt().coerceIn(0,maxScrollX())
                    val nextY=(scrollY-dy).toInt().coerceIn(0,maxScrollY())
                    if(nextX!=scrollX || nextY!=scrollY) scrollTo(nextX,nextY)
                    lastX=event.x;lastY=event.y;return true
                }
            }
            android.view.MotionEvent.ACTION_UP->{
                val dragged=readerDragging;readerDragging=false
                if(dragged){
                    velocity?.computeCurrentVelocity(1000,maxFlingVelocity.toFloat())
                    var vx=velocity?.xVelocity ?: 0f;var vy=velocity?.yVelocity ?: 0f
                    if(kotlin.math.hypot(vx,vy)<minFlingVelocity && lastMoveDt in 1L..400L && event.eventTime-lastMoveTime<=150L){
                        val cap=maxFlingVelocity.toFloat()
                        vx=((lastMoveDx*1000f)/lastMoveDt).coerceIn(-cap,cap)
                        vy=((lastMoveDy*1000f)/lastMoveDt).coerceIn(-cap,cap)
                    }
                    val maxX=maxScrollX();val maxY=maxScrollY()
                    if(kotlin.math.hypot(vx,vy)>=minFlingVelocity){
                        val fling=readerScroller ?: android.widget.OverScroller(context).also {readerScroller=it}
                        fling.fling(scrollX,scrollY,(-vx).toInt(),(-vy).toInt(),0,maxX,0,maxY)
                        flingActive=true;flingStep?.let {removeCallbacks(it);postOnAnimation(it)}
                    }
                }
                velocity?.recycle();velocity=null;parent?.requestDisallowInterceptTouchEvent(false)
                if(dragged)return true
            }
            android.view.MotionEvent.ACTION_CANCEL->{stopReaderScroll();readerDragging=false;velocity?.recycle();velocity=null}
        }
        return super.onTouchEvent(event)
    }
    override fun onScrollChanged(l: Int,t: Int,oldl: Int,oldt: Int) {
        super.onScrollChanged(l,t,oldl,oldt)
        if(documentReadOnly && !hasSelection() && (l!=oldl || t!=oldt)) invalidate()
    }
    override fun onWindowFocusChanged(focused: Boolean){if(!focused)stopReaderScroll();super.onWindowFocusChanged(focused)}
    override fun onDetachedFromWindow(){stopReaderScroll();discardChunks();velocity?.recycle();velocity=null;super.onDetachedFromWindow()}
    var onSelectionUpdate: ((Int,Int)->Unit)?=null
    override fun onCreateInputConnection(info: android.view.inputmethod.EditorInfo): android.view.inputmethod.InputConnection? =
        if(documentReadOnly) null else super.onCreateInputConnection(info)
    override fun onTextContextMenuItem(id: Int): Boolean {
        if(documentReadOnly && id in listOf(android.R.id.cut,android.R.id.paste,android.R.id.pasteAsPlainText))return false
        return super.onTextContextMenuItem(id)
    }
    override fun onSelectionChanged(start: Int,end: Int) {
        super.onSelectionChanged(start,end)
        if(start!=end && documentReadOnly){discardChunks();invalidate()}
        if(start>=0 && end>=0)onSelectionUpdate?.invoke(start,end)
    }
    private var logicalStarts: IntArray?=null
    private val numberPaint=Paint(Paint.ANTI_ALIAS_FLAG).apply {color=android.graphics.Color.GRAY;textAlign=Paint.Align.RIGHT}
    private val lineNumBuf=CharArray(12)
    private var cachedLayout: Layout?=null
    private var cachedWidth=0;private var cachedLeftPad=0;private var cachedRightPad=0;private var cachedTopPad=0
    private var cachedTextSize=0f;private var cachedColor=0;private var cachedTypeface: android.graphics.Typeface?=null
    private var cachedShowLineNumbers=true;private var cachedWrapLines=true;private var cachedDark=false
    private var chunkNodes: LinkedHashMap<Int,RenderNode>?=null
    private fun ensureChunkNodes(): LinkedHashMap<Int,RenderNode> =
        chunkNodes ?: object: LinkedHashMap<Int,RenderNode>(16,0.75f,true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int,RenderNode>): Boolean {
                if(size>MAX_CACHED_CHUNKS){eldest.value.discardDisplayList();return true}
                return false
            }
        }.also {chunkNodes=it}
    internal fun cachedChunkCount(): Int = chunkNodes?.size ?: 0
    private fun discardChunks() {
        val map=chunkNodes
        if(map!=null && map.isNotEmpty()){
            for(node in map.values) node.discardDisplayList()
            map.clear()
        }
        cachedLayout=null
    }
    private fun syncChunkCache(current: Layout) {
        val color=currentTextColor
        if(cachedLayout!==current || cachedWidth!=width || cachedLeftPad!=compoundPaddingLeft ||
            cachedRightPad!=compoundPaddingRight || cachedTopPad!=extendedPaddingTop ||
            cachedTextSize!=textSize || cachedColor!=color || cachedTypeface!==typeface ||
            cachedShowLineNumbers!=showLineNumbers || cachedWrapLines!=wrapLines || cachedDark!=darkPage) {
            discardChunks()
            cachedLayout=current;cachedWidth=width;cachedLeftPad=compoundPaddingLeft
            cachedRightPad=compoundPaddingRight;cachedTopPad=extendedPaddingTop
            cachedTextSize=textSize;cachedColor=color;cachedTypeface=typeface
            cachedShowLineNumbers=showLineNumbers;cachedWrapLines=wrapLines;cachedDark=darkPage
        }
    }
    override fun onTextChanged(text: CharSequence?,start: Int,lengthBefore: Int,lengthAfter: Int) {
        stopReaderScroll();discardChunks()
        super.onTextChanged(text,start,lengthBefore,lengthAfter)
        if(text!=null) {
            val previous=logicalStarts ?: intArrayOf(0)
            val inserted=ArrayList<Int>()
            for(i in start until (start+lengthAfter).coerceAtMost(text.length)) if(text[i]=='\n') inserted.add(i+1)
            fun upperBound(value: Int): Int {var lo=0;var hi=previous.size;while(lo<hi){val mid=(lo+hi) ushr 1;if(previous[mid]<=value)lo=mid+1 else hi=mid};return lo}
            val prefix=upperBound(start);val suffix=upperBound(start+lengthBefore)
            val next=IntArray(prefix+inserted.size+previous.size-suffix)
            System.arraycopy(previous,0,next,0,prefix)
            for(i in inserted.indices)next[prefix+i]=inserted[i]
            val delta=lengthAfter-lengthBefore
            for(i in suffix until previous.size)next[prefix+inserted.size+i-suffix]=previous[i]+delta
            logicalStarts=next
        }
    }
    internal fun logicalLineNumberAt(offset: Int): Int? = (logicalStarts ?: intArrayOf(0)).binarySearch(offset).takeIf {it>=0}?.plus(1)
    private fun drawLineNumbersRange(canvas: Canvas,current: Layout,firstLine: Int,lastLine: Int,x: Float,yOffset: Float) {
        if(!showLineNumbers || firstLine>lastLine) return
        val starts=logicalStarts ?: intArrayOf(0)
        if(starts.isEmpty()) return
        numberPaint.textSize=textSize*0.75f
        var idx=starts.binarySearch(current.getLineStart(firstLine))
        if(idx<0) idx=-idx-1
        for(line in firstLine..lastLine) {
            val lineStart=current.getLineStart(line)
            while(idx<starts.size && starts[idx]<lineStart) idx++
            if(idx<starts.size && starts[idx]==lineStart) {
                val len=formatPositiveInt(idx+1,lineNumBuf)
                canvas.drawText(lineNumBuf,lineNumBuf.size-len,len,x,current.getLineBaseline(line)+yOffset,numberPaint)
                idx++
            }
        }
    }
    private fun getOrCreateChunk(chunkIndex: Int,current: Layout): RenderNode? {
        val map=ensureChunkNodes()
        val existing=map[chunkIndex]
        if(existing!=null && existing.hasDisplayList()) return existing
        val startLine=chunkIndex*CHUNK_LINES
        if(startLine>=current.lineCount) return null
        val endLine=minOf(current.lineCount-1,startLine+CHUNK_LINES-1)
        val top=current.getLineTop(startLine)
        val bottom=current.getLineBottom(endLine)
        val chunkHeight=bottom-top
        if(chunkHeight<=0 || width<=0 || chunkHeight>MAX_LAYER_DIMENSION || width>MAX_LAYER_DIMENSION) return null
        val node=existing ?: RenderNode("txt-chunk-$chunkIndex").also {map[chunkIndex]=it}
        node.setPosition(0,0,width,chunkHeight)
        val rc=node.beginRecording(width,chunkHeight)
        try {
            val textPaint=paint
            textPaint.color=currentTextColor
            textPaint.drawableState=drawableState
            val save=rc.save()
            rc.clipRect(compoundPaddingLeft,0,(width-compoundPaddingRight).coerceAtLeast(compoundPaddingLeft),chunkHeight)
            rc.translate(compoundPaddingLeft.toFloat(),-top.toFloat())
            current.draw(rc)
            rc.restoreToCount(save)
            drawLineNumbersRange(rc,current,startLine,endLine,paddingLeft-10f,-top.toFloat())
        } finally {
            node.endRecording()
        }
        return node
    }
    private fun drawVisibleDirect(canvas: Canvas,current: Layout,firstLine: Int,lastLine: Int,topPad: Int,clipTop: Int,clipBottom: Int) {
        val textPaint=paint
        textPaint.color=currentTextColor
        textPaint.drawableState=drawableState
        val textSave=canvas.save()
        canvas.clipRect(scrollX+compoundPaddingLeft,clipTop,(scrollX+width-compoundPaddingRight).coerceAtLeast(scrollX+compoundPaddingLeft),clipBottom)
        canvas.translate(compoundPaddingLeft.toFloat(),topPad.toFloat())
        current.draw(canvas)
        canvas.restoreToCount(textSave)
        drawLineNumbersRange(canvas,current,firstLine,lastLine,scrollX+paddingLeft-10f,topPad.toFloat())
    }
    private fun drawReadOnlyVisible(canvas: Canvas,current: Layout) {
        if(current.lineCount<=0 || width<=0 || height<=0) return
        val topPad=extendedPaddingTop
        val bottomPad=extendedPaddingBottom
        val visTop=scrollY.coerceAtLeast(0)
        val visBottom=(scrollY+height-topPad-bottomPad).coerceAtLeast(visTop)
        val firstLine=current.getLineForVertical(visTop).coerceIn(0,current.lineCount-1)
        val lastLine=current.getLineForVertical(visBottom).coerceIn(firstLine,current.lineCount-1)
        val canUseChunks=Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q && canvas.isHardwareAccelerated && wrapLines && scrollX==0
        val clipTop=scrollY+topPad
        val clipBottom=(scrollY+height-bottomPad).coerceAtLeast(clipTop)
        val clipSave=canvas.save()
        canvas.clipRect(scrollX,clipTop,scrollX+width,clipBottom)
        if(canUseChunks) {
            syncChunkCache(current)
            val firstChunk=firstLine/CHUNK_LINES
            val lastChunk=lastLine/CHUNK_LINES
            for(chunk in firstChunk..lastChunk) {
                val node=getOrCreateChunk(chunk,current)
                val cStart=chunk*CHUNK_LINES
                val chunkTop=current.getLineTop(cStart)
                if(node!=null) {
                    val s=canvas.save()
                    canvas.translate(0f,(topPad+chunkTop).toFloat())
                    canvas.drawRenderNode(node)
                    canvas.restoreToCount(s)
                } else {
                    val cEnd=minOf(current.lineCount-1,cStart+CHUNK_LINES-1)
                    val cClipTop=maxOf(clipTop,topPad+chunkTop)
                    val cClipBottom=minOf(clipBottom,topPad+current.getLineBottom(cEnd))
                    if(cClipBottom>cClipTop) drawVisibleDirect(canvas,current,cStart,cEnd,topPad,cClipTop,cClipBottom)
                }
            }
            canvas.restoreToCount(clipSave)
            return
        }
        drawVisibleDirect(canvas,current,firstLine,lastLine,topPad,clipTop,clipBottom)
        canvas.restoreToCount(clipSave)
    }
    override fun onDraw(canvas: Canvas) {
        val current=layout
        if(documentReadOnly && !hasSelection() && current!=null) {
            drawReadOnlyVisible(canvas,current)
            return
        }
        super.onDraw(canvas)
        if(!showLineNumbers || current==null) return
        val first=current.getLineForVertical(scrollY.coerceAtLeast(0)).coerceIn(0,(current.lineCount-1).coerceAtLeast(0))
        val last=current.getLineForVertical((scrollY+height).coerceAtLeast(0)).coerceIn(first,(current.lineCount-1).coerceAtLeast(0))
        drawLineNumbersRange(canvas,current,first,last,scrollX+paddingLeft-10f,totalPaddingTop.toFloat())
    }
    companion object {
        private const val CHUNK_LINES=16
        private const val MAX_CACHED_CHUNKS=16
        private const val MAX_LAYER_DIMENSION=4096
        internal fun formatPositiveInt(value: Int,buf: CharArray): Int {
            var n=value
            var pos=buf.size
            do {
                buf[--pos]=('0'.code + (n%10)).toChar()
                n/=10
            } while(n>0 && pos>0)
            return buf.size-pos
        }
    }
}

