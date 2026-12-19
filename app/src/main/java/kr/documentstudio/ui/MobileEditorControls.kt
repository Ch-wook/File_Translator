package kr.documentstudio.ui

import android.widget.EditText
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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

/** Apple iPhone Pages/Notes style grouped inspector card. */
@Composable
fun IosInspectorCard(title: String?=null,content: @Composable ColumnScope.()->Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom=8.dp)) {
        if(title!=null) {
            Text(
                title,
                style=MaterialTheme.typography.labelSmall,
                fontWeight=FontWeight.SemiBold,
                color=MaterialTheme.colorScheme.onSurfaceVariant,
                modifier=Modifier.padding(start=8.dp,bottom=4.dp)
            )
        }
        Surface(
            shape=RoundedCornerShape(13.dp),
            color=MaterialTheme.colorScheme.surface,
            tonalElevation=0.dp,
            shadowElevation=0.dp,
            modifier=Modifier.fillMaxWidth()
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(6.dp),content=content)
        }
    }
}

/** Apple iOS segmented pill bar for formatting & quick choices. */
@Composable
fun IosSegmentedBar(items: List<Pair<String,()->Unit>>,selected: String?=null,enabled: Boolean=true) {
    Surface(
        shape=RoundedCornerShape(10.dp),
        color=MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier=Modifier.fillMaxWidth()
    ) {
        Row(Modifier.fillMaxWidth().padding(3.dp),horizontalArrangement=Arrangement.spacedBy(2.dp),verticalAlignment=Alignment.CenterVertically) {
            items.forEach {(label,onClick)->
                val isSelected=selected==label
                Surface(
                    onClick=onClick,
                    enabled=enabled,
                    shape=RoundedCornerShape(8.dp),
                    color=if(isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    shadowElevation=if(isSelected) 1.dp else 0.dp,
                    modifier=Modifier.weight(1f).heightIn(min=36.dp).focusProperties {canFocus=false}
                ) {
                    Box(Modifier.padding(horizontal=4.dp,vertical=6.dp),contentAlignment=Alignment.Center) {
                        Text(
                            label,
                            style=MaterialTheme.typography.labelMedium,
                            fontWeight=if(isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color=if(isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines=1,
                            overflow=TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/** Single-row horizontal scrollable iOS pill strip for sizes, presets, and headings. */
@Composable
fun IosPillStrip(items: List<Pair<String,()->Unit>>,selected: String?=null,enabled: Boolean=true) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically) {
        items.forEach {(label,onClick)->
            val isSelected=selected==label
            Surface(
                onClick=onClick,
                enabled=enabled,
                shape=RoundedCornerShape(18.dp),
                color=if(isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                modifier=Modifier.heightIn(min=36.dp).defaultMinSize(minWidth=44.dp).focusProperties {canFocus=false}
            ) {
                Box(Modifier.padding(horizontal=12.dp,vertical=6.dp),contentAlignment=Alignment.Center) {
                    Text(
                        label,
                        style=MaterialTheme.typography.labelMedium,
                        fontWeight=if(isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color=if(isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        maxLines=1
                    )
                }
            }
        }
    }
}

/** Authentic iPhone Settings-style toggle row. */
@Composable
fun IosToggleRow(label: String,checked: Boolean,onCheckedChange: (Boolean)->Unit,switchModifier: Modifier=Modifier) {
    Row(Modifier.fillMaxWidth().heightIn(min=42.dp).padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically) {
        Text(label,style=MaterialTheme.typography.bodyMedium,modifier=Modifier.weight(1f))
        Switch(checked=checked,onCheckedChange=onCheckedChange,modifier=switchModifier.focusProperties {canFocus=false})
    }
}

/** Authentic iPhone Pages/Settings disclosure row with right chevron. */
@Composable
fun IosDisclosureRow(label: String,enabled: Boolean=true,onClick: ()->Unit) {
    Surface(
        onClick=onClick,
        enabled=enabled,
        shape=RoundedCornerShape(10.dp),
        color=MaterialTheme.colorScheme.surfaceContainerLow,
        modifier=Modifier.fillMaxWidth().heightIn(min=44.dp).focusProperties {canFocus=false}
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically) {
            Text(label,style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.Medium,modifier=Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
            Icon(Icons.Default.ChevronRight,null,Modifier.size(20.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** iPhone Notes/Pages-style keyboard accessory bar with tactile pill keys. */
@Composable
fun QuickEditBar(items: List<QuickEditAction>,enabled: Boolean) {
    Surface(color=MaterialTheme.colorScheme.surfaceContainer) {
        Column {
            HorizontalDivider(thickness=0.5.dp,color=MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().height(42.dp).horizontalScroll(rememberScrollState()).padding(horizontal=8.dp).testTag("quick-edit-bar"),
                verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.spacedBy(6.dp)
            ) {
                items.forEach {action->
                    val container=if(action.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                    val content=if(action.active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    Surface(
                        onClick=action.onClick,
                        enabled=enabled,
                        shape=RoundedCornerShape(8.dp),
                        color=container,
                        shadowElevation=1.dp,
                        modifier=Modifier.height(32.dp).defaultMinSize(minWidth=36.dp).focusProperties {canFocus=false}.semantics {contentDescription=action.description}
                    ) {
                        Box(Modifier.padding(horizontal=10.dp),contentAlignment=Alignment.Center) {
                            Text(action.label,style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.SemiBold,color=content,maxLines=1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MobileEditorDock(items: List<MobileDockItem>,selected: String?,enabled: Boolean,onSelect: (String)->Unit) {
    Surface(color=MaterialTheme.colorScheme.surface,tonalElevation=1.dp) {
        Column {
            HorizontalDivider(thickness=0.5.dp,color=MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal=6.dp).testTag("mobile-editor-dock"),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(2.dp)) {
                items.forEach {item->
                    val isSelected=selected==item.title
                    TextButton(
                        onClick={onSelect(item.title)},
                        enabled=enabled,
                        modifier=Modifier.weight(1f).height(40.dp).focusProperties {canFocus=false},
                        shape=RoundedCornerShape(10.dp),
                        contentPadding=PaddingValues(horizontal=4.dp,vertical=2.dp),
                        colors=ButtonDefaults.textButtonColors(
                            containerColor=if(isSelected) MaterialTheme.colorScheme.primary.copy(alpha=.13f) else Color.Transparent,
                            contentColor=if(isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(item.icon,null,Modifier.size(18.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(item.title,style=MaterialTheme.typography.labelSmall,fontWeight=if(isSelected) FontWeight.SemiBold else FontWeight.Medium,maxLines=1)
                    }
                }
            }
        }
    }
}
@Composable
fun MobileEditorSheet(title: String,maxHeight: Dp,onClose: ()->Unit,content: @Composable ColumnScope.()->Unit) {
    Surface(
        color=MaterialTheme.colorScheme.background,
        tonalElevation=0.dp,
        shadowElevation=10.dp,
        shape=RoundedCornerShape(topStart=20.dp,topEnd=20.dp),
        modifier=Modifier.fillMaxWidth().heightIn(max=maxHeight).testTag("mobile-editor-sheet")
    ) {
        Column {
            var drag by remember {mutableFloatStateOf(0f)}
            Column(Modifier.fillMaxWidth().pointerInput(onClose) {
                detectVerticalDragGestures(onDragStart={drag=0f},onDragEnd={if(drag>45.dp.toPx())onClose()},onVerticalDrag={change,amount->drag+=amount;change.consume()})
            },horizontalAlignment=Alignment.CenterHorizontally) {
                Box(Modifier.padding(top=7.dp).width(36.dp).height(4.dp).background(MaterialTheme.colorScheme.outlineVariant,RoundedCornerShape(2.dp)))
                Row(Modifier.fillMaxWidth().height(40.dp).padding(start=16.dp,end=10.dp),verticalAlignment=Alignment.CenterVertically) {
                    Text(title,style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
                    IconButton(onClose,Modifier.size(44.dp).focusProperties {canFocus=false}) {
                        Box(Modifier.size(32.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh,CircleShape),contentAlignment=Alignment.Center) {
                            Icon(Icons.Default.KeyboardArrowDown,"설정 닫기",Modifier.size(20.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            HorizontalDivider(thickness=0.5.dp,color=MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=12.dp,vertical=8.dp),content=content)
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
