package kr.documentstudio.ui
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.widget.EditText

// The Compose host uses a platform theme; AppCompat is used only by the isolated Office activity.
@android.annotation.SuppressLint("AppCompatCustomView")
class LineNumberEditText(context: Context): EditText(context) {
    var showLineNumbers: Boolean=true
    var wrapLines: Boolean=true
    var darkPage: Boolean=false
    var documentReadOnly: Boolean=true
        set(value) {if(field!=value)stopReaderScroll();field=value}
    private var readerScroller: android.widget.OverScroller?=null
    private var selectingByLongPress=false
    private var velocity: android.view.VelocityTracker?=null
    private var downX=0f;private var downY=0f;private var lastX=0f;private var lastY=0f
    private var readerDragging=false
    private fun readingBounds(): Pair<Int,Int> {
        val current=layout ?: return 0 to 0
        val maxY=(current.height+compoundPaddingTop+compoundPaddingBottom-height).coerceAtLeast(0)
        var maxX=0
        if(!wrapLines)for(line in current.getLineForVertical(scrollY)..current.getLineForVertical(scrollY+height))
            maxX=maxOf(maxX,kotlin.math.ceil(current.getLineRight(line).toDouble()).toInt()+compoundPaddingLeft+compoundPaddingRight-width)
        return maxX.coerceAtLeast(0) to maxY
    }
    fun stopReaderScroll(){readerScroller?.forceFinished(true)}
    override fun performLongClick(): Boolean {selectingByLongPress=true;stopReaderScroll();return super.performLongClick()}
    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        if(!documentReadOnly || event.pointerCount>1){stopReaderScroll();velocity?.recycle();velocity=null;readerDragging=false;return super.onTouchEvent(event)}
        when(event.actionMasked){
            android.view.MotionEvent.ACTION_DOWN->{
                stopReaderScroll();selectingByLongPress=false;readerDragging=false
                downX=event.x;downY=event.y;lastX=event.x;lastY=event.y
                velocity?.recycle();velocity=android.view.VelocityTracker.obtain().also {it.addMovement(event)}
            }
            android.view.MotionEvent.ACTION_MOVE->{
                velocity?.addMovement(event)
                val slop=android.view.ViewConfiguration.get(context).scaledTouchSlop
                if(!selectingByLongPress && !readerDragging && kotlin.math.hypot(event.x-downX,event.y-downY)>slop){
                    readerDragging=true;cancelLongPress();parent?.requestDisallowInterceptTouchEvent(true)
                    val cancel=android.view.MotionEvent.obtain(event);cancel.action=android.view.MotionEvent.ACTION_CANCEL
                    try{super.onTouchEvent(cancel)}finally{cancel.recycle()}
                }
                if(readerDragging){
                    val (maxX,maxY)=readingBounds()
                    scrollTo((scrollX+lastX-event.x).toInt().coerceIn(0,maxX),(scrollY+lastY-event.y).toInt().coerceIn(0,maxY))
                    lastX=event.x;lastY=event.y;return true
                }
            }
            android.view.MotionEvent.ACTION_UP->{
                val dragged=readerDragging;readerDragging=false
                if(dragged){
                    velocity?.addMovement(event)
                    val config=android.view.ViewConfiguration.get(context)
                    velocity?.computeCurrentVelocity(1000,config.scaledMaximumFlingVelocity.toFloat())
                    val vx=velocity?.xVelocity ?: 0f;val vy=velocity?.yVelocity ?: 0f
                    val (maxX,maxY)=readingBounds()
                    if(kotlin.math.hypot(vx,vy)>=config.scaledMinimumFlingVelocity){
                        val fling=readerScroller ?: android.widget.OverScroller(context).also {readerScroller=it}
                        fling.fling(scrollX,scrollY,(-vx).toInt(),(-vy).toInt(),0,maxX,0,maxY);postInvalidateOnAnimation()
                    }
                }
                velocity?.recycle();velocity=null;parent?.requestDisallowInterceptTouchEvent(false)
                if(dragged)return true
            }
            android.view.MotionEvent.ACTION_CANCEL->{stopReaderScroll();readerDragging=false;velocity?.recycle();velocity=null}
        }
        return super.onTouchEvent(event)
    }
    override fun computeScroll(){
        val fling=readerScroller
        if(documentReadOnly&&fling?.computeScrollOffset()==true){scrollTo(fling.currX,fling.currY);postInvalidateOnAnimation()}
        else super.computeScroll()
    }
    override fun onWindowFocusChanged(focused: Boolean){if(!focused)stopReaderScroll();super.onWindowFocusChanged(focused)}
    override fun onDetachedFromWindow(){stopReaderScroll();velocity?.recycle();velocity=null;super.onDetachedFromWindow()}
    var onSelectionUpdate: ((Int,Int)->Unit)?=null
    override fun onCreateInputConnection(info: android.view.inputmethod.EditorInfo): android.view.inputmethod.InputConnection? =
        if(documentReadOnly) null else super.onCreateInputConnection(info)
    override fun onTextContextMenuItem(id: Int): Boolean {
        if(documentReadOnly && id in listOf(android.R.id.cut,android.R.id.paste,android.R.id.pasteAsPlainText))return false
        return super.onTextContextMenuItem(id)
    }
    override fun onSelectionChanged(start: Int,end: Int) {
        super.onSelectionChanged(start,end)
        if(start>=0 && end>=0)onSelectionUpdate?.invoke(start,end)
    }
    private var logicalStarts: IntArray?=null
    private val numberPaint=Paint(Paint.ANTI_ALIAS_FLAG).apply {color=android.graphics.Color.GRAY;textAlign=Paint.Align.RIGHT}
    override fun onTextChanged(text: CharSequence?,start: Int,lengthBefore: Int,lengthAfter: Int) {
        stopReaderScroll()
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
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas);if(!showLineNumbers)return;val current=layout ?: return;numberPaint.textSize=textSize*0.75f
        for(line in current.getLineForVertical(scrollY)..current.getLineForVertical(scrollY+height)) {
            val logical=logicalLineNumberAt(current.getLineStart(line))
            if(logical!=null) canvas.drawText(logical.toString(),scrollX+paddingLeft-10f,current.getLineBaseline(line)+totalPaddingTop.toFloat(),numberPaint)
        }
    }
}
