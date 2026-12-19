package kr.documentstudio.ui

import android.widget.EditText
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kr.documentstudio.core.MarkdownEditing

/** Commands are attached by the active native workspace; reading never opens editing tools. */
class ReaderActions {
    var search: ()->Unit={}
    var settings: ()->Unit={}
}
/** Shared compact chrome for the existing native PDF/TXT/Markdown workspaces. */
data class MobileDockItem(val title: String,val icon: ImageVector)
data class QuickEditAction(val label: String,val description: String,val active: Boolean=false,val onClick: ()->Unit)

@Composable
fun QuickEditBar(items: List<QuickEditAction>,enabled: Boolean) {
    Surface(color=MaterialTheme.colorScheme.surfaceContainerLow,tonalElevation=1.dp) {
        Column {
            HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.5f))
            Row(
                Modifier.fillMaxWidth().height(40.dp).horizontalScroll(rememberScrollState()).padding(horizontal=6.dp).testTag("quick-edit-bar"),
                verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.spacedBy(4.dp)
            ) {
                items.forEach {action->
                    val container=if(action.active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                    val content=if(action.active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    Surface(
                        onClick=action.onClick,
                        enabled=enabled,
                        shape=RoundedCornerShape(8.dp),
                        color=container,
                        modifier=Modifier.height(32.dp).defaultMinSize(minWidth=36.dp).focusProperties {canFocus=false}.semantics {contentDescription=action.description}
                    ) {
                        Box(Modifier.padding(horizontal=10.dp),contentAlignment=Alignment.Center) {
                            Text(action.label,style=MaterialTheme.typography.labelMedium,fontWeight=if(action.active) FontWeight.SemiBold else FontWeight.Medium,color=content,maxLines=1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MobileEditorDock(items: List<MobileDockItem>,selected: String?,enabled: Boolean,onSelect: (String)->Unit) {
    Surface(tonalElevation=2.dp) {
        Column {
            HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.5f))
            Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal=2.dp).testTag("mobile-editor-dock"),verticalAlignment=Alignment.CenterVertically) {
                items.forEach {item->
                    val isSelected=selected==item.title
                    TextButton(
                        onClick={onSelect(item.title)},
                        enabled=enabled,
                        modifier=Modifier.weight(1f).height(42.dp).padding(horizontal=1.dp).focusProperties {canFocus=false},
                        shape=RoundedCornerShape(10.dp),
                        contentPadding=PaddingValues(horizontal=4.dp,vertical=2.dp),
                        colors=ButtonDefaults.textButtonColors(
                            containerColor=if(isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha=.65f) else androidx.compose.ui.graphics.Color.Transparent,
                            contentColor=if(isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(item.icon,null,Modifier.size(18.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(item.title,style=MaterialTheme.typography.labelSmall,fontWeight=if(isSelected) FontWeight.SemiBold else FontWeight.Normal,maxLines=1)
                    }
                }
            }
        }
    }
}
@Composable
fun MobileEditorSheet(title: String,maxHeight: Dp,onClose: ()->Unit,content: @Composable ColumnScope.()->Unit) {
    Surface(
        tonalElevation=2.dp,
        shadowElevation=6.dp,
        shape=RoundedCornerShape(topStart=16.dp,topEnd=16.dp),
        modifier=Modifier.fillMaxWidth().heightIn(max=maxHeight).testTag("mobile-editor-sheet")
    ) {
        Column {
            var drag by remember {mutableFloatStateOf(0f)}
            Column(Modifier.fillMaxWidth().pointerInput(onClose) {
                detectVerticalDragGestures(onDragStart={drag=0f},onDragEnd={if(drag>45.dp.toPx())onClose()},onVerticalDrag={change,amount->drag+=amount;change.consume()})
            },horizontalAlignment=Alignment.CenterHorizontally) {
                Box(Modifier.padding(top=6.dp).width(34.dp).height(4.dp).background(MaterialTheme.colorScheme.outlineVariant,RoundedCornerShape(2.dp)))
                Row(Modifier.fillMaxWidth().height(36.dp),verticalAlignment=Alignment.CenterVertically) {
                    Text(title,style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f).padding(horizontal=14.dp))
                    IconButton(onClose,Modifier.size(44.dp).focusProperties {canFocus=false}) {Icon(Icons.Default.KeyboardArrowDown,"설정 닫기")}
                }
            }
            HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.5f))
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=12.dp,vertical=6.dp),content=content)
        }
    }
}
class NativeEditorController {
    var editor: EditText?=null
    private var range: Pair<Int,Int>?=null
    fun attach(view: EditText){if(editor!==view){editor=view;restore();capture()}}
    fun detach(view: EditText){if(editor===view){capture();editor=null}}
    fun selectionChanged(start: Int,end: Int){range=start to end}
    fun capture(){editor?.let {(it as? LineNumberEditText)?.stopReaderScroll();range=it.selectionStart.coerceAtLeast(0) to it.selectionEnd.coerceAtLeast(0)}}
    fun restore(){editor?.let {v->range?.let {(a,b)->v.setSelection(a.coerceIn(0,v.length()),b.coerceIn(0,v.length()))}}}
    fun focus(){restore();editor?.let {v->if(v.keyListener!=null){v.requestFocus();(v.context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).showSoftInput(v,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)}}}
    fun clipboard(id: Int){restore();editor?.let {it.onTextContextMenuItem(if(id==android.R.id.paste)android.R.id.pasteAsPlainText else id);capture()}}
    fun select(start: Int,end: Int){editor?.let {v->v.setSelection(start.coerceIn(0,v.length()),end.coerceIn(0,v.length()));v.bringPointIntoView(v.selectionStart);capture()}}
    fun replace(value: String,start: Int,end: Int){editor?.let {v->
        val old=v.text.toString();var first=0
        while(first<old.length && first<value.length && old[first]==value[first])first++
        var tail=0;while(tail<old.length-first && tail<value.length-first && old[old.length-tail-1]==value[value.length-tail-1])tail++
        v.beginBatchEdit();try {v.text.replace(first,old.length-tail,value.substring(first,value.length-tail));select(start,end)} finally {v.endBatchEdit()}
    }}
    fun insertSnippet(prefix: String,suffix: String=""){restore();editor?.let {v->
        val start=v.selectionStart.coerceIn(0,v.length())
        val end=v.selectionEnd.coerceIn(0,v.length())
        val a=minOf(start,end);val b=maxOf(start,end)
        val selected=v.text.subSequence(a,b).toString()
        val inserted=prefix+selected+suffix
        v.beginBatchEdit()
        try {
            v.text.replace(a,b,inserted)
            val caretStart=a+prefix.length
            val caretEnd=if(selected.isEmpty()) caretStart else caretStart+selected.length
            select(caretStart,caretEnd)
        } finally {v.endBatchEdit()}
        v.requestFocus()
    }}
    fun indentLines(outdent: Boolean=false){restore();editor?.let {v->
        val text=v.text.toString()
        val rawStart=v.selectionStart.coerceIn(0,text.length)
        val rawEnd=v.selectionEnd.coerceIn(0,text.length)
        val a=minOf(rawStart,rawEnd);val b=maxOf(rawStart,rawEnd)
        val lineStart=text.lastIndexOf('\n',startIndex=(a-1).coerceAtLeast(0)).let {if(a==0 || it<0) 0 else it+1}
        val lineEnd=text.indexOf('\n',startIndex=b).let {if(it<0) text.length else it}
        val block=text.substring(lineStart,lineEnd)
        val lines=block.split('\n')
        var firstDelta=0
        var totalDelta=0
        val updated=lines.mapIndexed {index,line->
            if(!outdent) {
                if(index==0) firstDelta=2
                totalDelta+=2
                "  "+line
            } else {
                val removed=when {
                    line.startsWith("\t")->1
                    line.startsWith("  ")->2
                    line.startsWith(" ")->1
                    else->0
                }
                if(index==0) firstDelta=-removed
                totalDelta-=removed
                line.drop(removed)
            }
        }.joinToString("\n")
        if(updated!=block) {
            v.beginBatchEdit()
            try {
                v.text.replace(lineStart,lineEnd,updated)
                val nextA=(a+firstDelta).coerceIn(lineStart,lineStart+updated.length)
                val nextB=(b+totalDelta).coerceIn(nextA,lineStart+updated.length)
                select(nextA,nextB)
            } finally {v.endBatchEdit()}
        }
        v.requestFocus()
    }}
    fun markdown(command: String){restore();editor?.let {v->
        val edit=MarkdownEditing.apply(v.text.toString(),v.selectionStart,v.selectionEnd,command)
        replace(edit.text,edit.first,edit.last);v.requestFocus()
    }}
    fun navigate(end: Boolean){editor?.let {v->(v as? LineNumberEditText)?.stopReaderScroll();v.setSelection(if(end)v.length() else 0);v.requestFocus();v.bringPointIntoView(v.selectionStart);capture()}}
}
