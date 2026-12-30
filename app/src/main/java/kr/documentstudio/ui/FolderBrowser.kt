package kr.documentstudio.ui

import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.*
import kr.documentstudio.core.Format
import kr.documentstudio.data.*

@Composable
fun FolderBrowser(tree: Uri,busy: Boolean,open: (Uri)->Unit,choose: ()->Unit,close: ()->Unit) {
    val context=LocalContext.current
    val root=remember(tree) {DocumentsContract.getTreeDocumentId(tree)}
    var parents by rememberSaveable(tree.toString()) {mutableStateOf(listOf(root))}
    var labels by rememberSaveable(tree.toString()) {mutableStateOf(listOf("선택한 폴더"))}
    var query by rememberSaveable {mutableStateOf("")}
    var recursive by rememberSaveable {mutableStateOf(true)}
    var refresh by remember {mutableIntStateOf(0)}
    val source=remember(tree,context,refresh) {DocumentTree(CachedTreeSource(SafTreeSource(context.contentResolver,tree)))}
    var failure by remember {mutableStateOf<String?>(null)}
    val listing by produceState<TreeListing?>(null,tree,parents.last(),query,recursive,refresh) {
        value=null;failure=null
        try {
            if(query.isNotEmpty()) delay(250)
            value=withContext(Dispatchers.Default) {source.list(parents.last(),query,recursive && query.isNotBlank())}
        } catch(e: CancellationException) {throw e}
        catch(e: Exception) {failure=kr.documentstudio.data.UserProblems.explain(e).advice}
    }
    Dialog(close,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.88f),shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.background,shadowElevation=14.dp) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal=14.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
                    Text("폴더 탐색·파일 검색",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f))
                    IconButton({refresh++},enabled=!busy) {Icon(Icons.Default.Refresh,"폴더 새로고침",tint=MaterialTheme.colorScheme.primary)}
                    IconButton(close) {Icon(Icons.Default.Close,"폴더 탐색 닫기")}
                }
                IosHairline()
                Column(Modifier.fillMaxSize().padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    IosSearchBar(value=query,onValueChange={query=it},placeholder="선택한 폴더에서 파일 이름 검색")
                    IosGroupedCard {
                        Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                            TextButton({parents=parents.dropLast(1);labels=labels.dropLast(1);query=""},enabled=parents.size>1,contentPadding=PaddingValues(horizontal=6.dp)) {Text("상위 폴더")}
                            Text(labels.joinToString(" / "),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
                            TextButton(choose,contentPadding=PaddingValues(horizontal=6.dp)) {Text("폴더 변경")}
                        }
                        IosHairline(startIndent=14.dp)
                        Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically) {
                            Text("검색할 때 하위 폴더 포함",style=MaterialTheme.typography.bodySmall,modifier=Modifier.weight(1f))
                            Switch(recursive,{recursive=it})
                        }
                    }
                    failure?.let {
                        IosGroupedCard {
                            Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
                                Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall,modifier=Modifier.weight(1f))
                                TextButton({refresh++}) {Text("다시 읽기")}
                            }
                        }
                    }
                    if(listing==null && failure==null) LinearProgressIndicator(Modifier.fillMaxWidth())
                    listing?.let {result ->
                        if(result.truncated) Text("표시 한도에 도달했습니다. 이름을 더 입력하거나 작은 폴더를 선택하세요.",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.error,modifier=Modifier.padding(horizontal=4.dp))
                        if(result.entries.isEmpty()) {
                            IosGroupedCard {Text("일치하는 파일이 없습니다.",style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(20.dp))}
                        } else {
                            Surface(modifier=Modifier.weight(1f).fillMaxWidth(),shape=RoundedCornerShape(16.dp),color=MaterialTheme.colorScheme.surface) {
                                LazyColumn(Modifier.fillMaxSize()) {
                                    itemsIndexed(result.entries,key={_,it->it.id}) {idx,entry ->
                                        val fmt=if(entry.directory) null else Format.entries.firstOrNull {it.extension.equals(entry.name.substringAfterLast('.'),true)}
                                        Row(
                                            Modifier.fillMaxWidth().clickable(enabled=!busy) {
                                                if(entry.directory) {
                                                    val existing=parents.indexOf(entry.id)
                                                    if(existing>=0) {parents=parents.take(existing+1);labels=labels.take(existing+1)}
                                                    else {parents=parents+entry.id;labels=labels+entry.name}
                                                    query=""
                                                } else {close();open(entry.uri)}
                                            }.padding(horizontal=14.dp,vertical=10.dp),
                                            verticalAlignment=Alignment.CenterVertically,
                                            horizontalArrangement=Arrangement.spacedBy(12.dp)
                                        ) {
                                            if(entry.directory) IosIconSquare(Icons.Default.Folder,Color(0xFF007AFF),size=36.dp)
                                            else if(fmt!=null) FormatBadge(fmt,Modifier.size(36.dp))
                                            else IosIconSquare(Icons.Default.Description,Color(0xFF8E8E93),size=36.dp)
                                            Column(Modifier.weight(1f)) {
                                                Text(entry.name,style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.Medium,maxLines=2,overflow=TextOverflow.Ellipsis)
                                                Text(if(entry.directory) "폴더" else "${entry.size.coerceAtLeast(0)/1024} KB",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            if(entry.directory) Icon(Icons.Default.ChevronRight,null,Modifier.size(18.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.55f))
                                        }
                                        if(idx<result.entries.lastIndex) IosHairline(startIndent=62.dp)
                                    }
                                }
                            }
                        }
                    }
                    Text("선택한 폴더의 권한만 사용합니다. 최대 20,000항목 검사·500결과 표시.",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(horizontal=4.dp))
                }
            }
        }
    }
}
