package kr.documentstudio.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kr.documentstudio.*
import kr.documentstudio.core.Format
import kr.documentstudio.core.TextFiles
import java.text.DateFormat
import java.util.Date

private val newFormats=listOf(Format.DOCX,Format.XLSX,Format.PPTX,Format.HWPX,Format.PDF,Format.MD,Format.TXT)

@Composable
private fun HomePillChip(label: String,selected: Boolean,onClick: ()->Unit,leadingIcon: (@Composable ()->Unit)?=null) {
    Surface(
        onClick=onClick,
        shape=RoundedCornerShape(18.dp),
        color=if(selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        tonalElevation=0.dp,
        shadowElevation=0.dp,
        modifier=Modifier.heightIn(min=36.dp)
    ) {
        Row(
            Modifier.padding(horizontal=12.dp,vertical=7.dp),
            verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(5.dp)
        ) {
            if(leadingIcon!=null) {
                CompositionLocalProvider(LocalContentColor provides if(selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant) {
                    leadingIcon()
                }
            }
            Text(
                label,
                style=MaterialTheme.typography.labelMedium,
                fontWeight=if(selected) FontWeight.SemiBold else FontWeight.Medium,
                color=if(selected) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines=1
            )
        }
    }
}

@Composable
fun WorkspaceHome(state: UiState,vm: EditorViewModel,new: ()->Unit,open: ()->Unit,folder: ()->Unit,create: (Format)->Unit) {
    var query by rememberSaveable {mutableStateOf("")}
    var favorites by rememberSaveable {mutableStateOf(false)}
    val context=androidx.compose.ui.platform.LocalContext.current
    val fontScale=androidx.compose.ui.platform.LocalDensity.current.fontScale
    var help by rememberSaveable {mutableStateOf(!context.getSharedPreferences("onboarding",0).getBoolean("home-help-dismissed",false))}
    var hidden by rememberSaveable {mutableStateOf(false)}
    var sort by rememberSaveable {mutableStateOf("최근 수정")}
    var filter by rememberSaveable {mutableStateOf<String?>(null)}
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val columns=if(maxWidth>=700.dp && fontScale<1.4f) 4 else if(maxWidth>=420.dp && fontScale<1.3f) 3 else 2
        val dates=remember {DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT)}
        val rows=remember(state.recents,favorites,query,filter,hidden,sort) {state.recents.filter {r -> (if(hidden)r.hidden else !r.hidden) && (!favorites || r.favorite) && r.name.contains(query,true) && (filter==null || (Format.entries.firstOrNull {it.extension.equals(r.name.substringAfterLast('.'),true)} ?: r.name.takeIf {TextFiles.accepts(it,null)}?.let {if(TextFiles.isMarkdown(it,null))Format.MD else Format.TXT})?.let {WorkspaceFamily.of(it).name==filter}==true)}.let {list->when(sort){"이름"->list.sortedBy {it.name.lowercase()};"형식"->list.sortedWith(compareBy({it.name.substringAfterLast('.').lowercase()},{it.name.lowercase()}));else->list.sortedByDescending {it.modified}}}}
        LazyColumn(Modifier.fillMaxSize().widthIn(max=1200.dp).align(Alignment.TopCenter),contentPadding=PaddingValues(start=16.dp,end=16.dp,top=4.dp,bottom=24.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            item {
                IosSearchBar(value=query,onValueChange={query=it},placeholder="최근 파일 이름 검색")
            }
            item {
                Row(horizontalArrangement=Arrangement.spacedBy(10.dp),modifier=Modifier.fillMaxWidth()) {
                    Surface(
                        onClick=open,
                        enabled=!state.busy,
                        shape=RoundedCornerShape(16.dp),
                        color=MaterialTheme.colorScheme.primary,
                        modifier=Modifier.weight(1f).heightIn(min=54.dp)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center) {
                            Icon(Icons.Default.FolderOpen,null,tint=Color.White,modifier=Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("파일 열기",style=MaterialTheme.typography.labelLarge,color=Color.White,maxLines=1)
                        }
                    }
                    Surface(
                        onClick=new,
                        enabled=!state.busy,
                        shape=RoundedCornerShape(16.dp),
                        color=MaterialTheme.colorScheme.surface,
                        modifier=Modifier.weight(1f).heightIn(min=54.dp)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center) {
                            Icon(Icons.Default.AddCircleOutline,null,tint=MaterialTheme.colorScheme.primary,modifier=Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("새 문서",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary,maxLines=1)
                        }
                    }
                }
            }
            item {
                IosGroupedCard {
                    IosGroupedRow(
                        title="파일 변환",
                        subtitle="PDF·이미지·HWPX·HTML 오프라인 변환",
                        icon=Icons.Default.Transform,
                        iconColor=Color(0xFF5856D6),
                        enabled=!state.busy
                    ) {context.startActivity(android.content.Intent(context,ConversionActivity::class.java))}
                    IosHairline(startIndent=56.dp)
                    IosGroupedRow(
                        title="폴더 탐색·파일 검색",
                        subtitle="기기 폴더에서 바로 찾아 열기",
                        icon=Icons.Default.FolderCopy,
                        iconColor=Color(0xFF007AFF),
                        enabled=!state.busy,
                        onClick=folder
                    )
                }
            }
            if(help) item {
                Surface(shape=RoundedCornerShape(16.dp),color=MaterialTheme.colorScheme.primaryContainer) {
                    Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.TipsAndUpdates,null,tint=MaterialTheme.colorScheme.primary,modifier=Modifier.size(22.dp))
                        Column(Modifier.weight(1f)) {
                            Text("파일 열기 → 읽기 → 편집 → 저장",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurface)
                            Text("모든 작업은 기기에서 안전하게 처리되며 자동 복구본은 원본과 분리 보관됩니다.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=2.dp))
                        }
                        TextButton({help=false;context.getSharedPreferences("onboarding",0).edit().putBoolean("home-help-dismissed",true).apply()},contentPadding=PaddingValues(horizontal=8.dp)) {
                            Text("안내 닫기",style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.SemiBold)
                        }
                    }
                }
            }
            item {IosSectionLabel("빠른 새 문서")}
            items(newFormats.chunked(columns)) {formats ->
                Row(horizontalArrangement=Arrangement.spacedBy(10.dp),modifier=Modifier.fillMaxWidth()) {
                    formats.forEach {format ->
                        val family=WorkspaceFamily.of(format)
                        Surface(
                            onClick={create(format)},
                            enabled=!state.busy,
                            shape=RoundedCornerShape(15.dp),
                            color=MaterialTheme.colorScheme.surface,
                            modifier=Modifier.weight(1f).heightIn(min=60.dp).testTag("new-"+format.extension)
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal=11.dp,vertical=11.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                                FormatBadge(format,Modifier.size(36.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(format.label,style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                                    Text(".${format.extension}",style=MaterialTheme.typography.labelSmall,color=readableAccent(family.accent))
                                }
                            }
                        }
                    }
                    repeat(columns-formats.size) {Spacer(Modifier.weight(1f))}
                }
            }
            item {
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.padding(horizontal=4.dp)) {
                        Text("최근 작업 · 복구",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
                        HomePillChip(
                            label="즐겨찾기",
                            selected=favorites,
                            onClick={favorites=!favorites},
                            leadingIcon={Icon(if(favorites)Icons.Default.Star else Icons.Default.StarBorder,null,Modifier.size(16.dp))}
                        )
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically) {
                        var sorting by remember {mutableStateOf(false)}
                        Box {
                            HomePillChip(
                                label="정렬 · $sort",
                                selected=false,
                                onClick={sorting=true},
                                leadingIcon={Icon(Icons.Default.SwapVert,null,Modifier.size(16.dp))}
                            )
                            DropdownMenu(sorting,{sorting=false},shape=RoundedCornerShape(14.dp)) {
                                listOf("최근 수정","이름","형식").forEach {value->
                                    DropdownMenuItem(text={Text(value)},leadingIcon={if(sort==value)Icon(Icons.Default.Check,null,Modifier.size(18.dp),tint=MaterialTheme.colorScheme.primary)},onClick={sort=value;sorting=false})
                                }
                            }
                        }
                        HomePillChip("전체",filter==null,{filter=null})
                        WorkspaceFamily.entries.forEach {f->HomePillChip(f.title,filter==f.name,{filter=if(filter==f.name) null else f.name})}
                        HomePillChip("숨긴 목록",hidden,{hidden=!hidden})
                    }
                }
            }
            if(rows.isEmpty()) item {
                IosGroupedCard {
                    Column(Modifier.fillMaxWidth().padding(vertical=32.dp,horizontal=20.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                        Box(Modifier.size(56.dp).background(MaterialTheme.colorScheme.surfaceContainer,CircleShape),contentAlignment=Alignment.Center) {
                            Icon(Icons.Default.FolderOpen,null,tint=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.size(28.dp))
                        }
                        Text(
                            if(query.isNotBlank() || filter!=null || favorites) "조건에 맞는 문서가 없습니다." else "아직 최근 문서가 없습니다.",
                            style=MaterialTheme.typography.titleSmall,
                            color=MaterialTheme.colorScheme.onSurface,
                            modifier=Modifier.padding(top=12.dp)
                        )
                        Text(
                            if(query.isNotBlank() || filter!=null || favorites) "검색어나 필터를 바꾸어 다시 확인해 보세요." else "상단의 파일 열기 또는 새 문서로 바로 시작할 수 있습니다.",
                            style=MaterialTheme.typography.bodySmall,
                            color=MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier=Modifier.padding(top=4.dp)
                        )
                    }
                }
            } else item {
                IosGroupedCard {
                    rows.forEachIndexed {idx,r ->
                        val format=Format.entries.firstOrNull {it.extension.equals(r.name.substringAfterLast('.'),true)} ?: Format.TXT
                        Row(
                            Modifier.fillMaxWidth().clickable(enabled=!state.busy) {vm.reopenRecent(r.id,visual=true)}
                                .padding(start=14.dp,end=6.dp,top=10.dp,bottom=10.dp),
                            verticalAlignment=Alignment.CenterVertically,
                            horizontalArrangement=Arrangement.spacedBy(12.dp)
                        ) {
                            FormatBadge(format,Modifier.size(40.dp))
                            Column(Modifier.weight(1f)) {
                                Text(r.name,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.SemiBold)
                                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp),modifier=Modifier.padding(top=3.dp)) {
                                    if(r.dirty) Surface(shape=RoundedCornerShape(6.dp),color=MaterialTheme.colorScheme.primaryContainer) {
                                        Text("복구 가능",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onPrimaryContainer,fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(horizontal=6.dp,vertical=2.dp))
                                    }
                                    Text(remember(r.modified){dates.format(Date(r.modified))},style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                                }
                            }
                            IconButton({vm.favorite(r.id)},enabled=!state.busy) {
                                Icon(if(r.favorite) Icons.Default.Star else Icons.Default.StarBorder,(if(r.favorite) "즐겨찾기 해제: " else "즐겨찾기 추가: ")+r.name,tint=if(r.favorite) Color(0xFFFF9F0A) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.6f))
                            }
                            var recentMenu by remember {mutableStateOf(false)}
                            Box {
                                IconButton({recentMenu=true},enabled=!state.busy) {
                                    Icon(Icons.Default.MoreHoriz,"최근 문서 메뉴: "+r.name,tint=MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                DropdownMenu(recentMenu,{recentMenu=false},shape=RoundedCornerShape(14.dp)) {
                                    DropdownMenuItem(text={Text(if(r.hidden)"목록에 다시 표시" else "최근 목록에서 숨기기")},leadingIcon={Icon(if(r.hidden)Icons.Default.Visibility else Icons.Default.VisibilityOff,null,Modifier.size(18.dp))},onClick={recentMenu=false;vm.hideRecent(r.id,!r.hidden)})
                                    DropdownMenuItem(text={Text("원본과 복구 자료는 삭제하지 않습니다")},enabled=false,onClick={})
                                }
                            }
                        }
                        if(idx<rows.lastIndex) IosHairline(startIndent=66.dp)
                    }
                }
            }
            item {WorkspaceStatus("자동 복구본은 원본 파일 저장과 별개입니다 · 오프라인 기기 내 처리")}
        }
    }
}

@Composable
fun NewDocumentDialog(busy: Boolean,create: (Format)->Unit,close: ()->Unit) {
    val allFormats=newFormats+listOf(Format.HWP,Format.XLS,Format.PPT,Format.DOC)
    IosModalDialog(title="새 문서",onDismiss=close,dismissText="닫기") {
        IosGroupedCard {
            allFormats.forEachIndexed {idx,f ->
                val enabled=f!=Format.DOC && !busy
                Row(
                    Modifier.fillMaxWidth().clickable(enabled=enabled) {create(f)}
                        .padding(horizontal=14.dp,vertical=10.dp),
                    verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(12.dp)
                ) {
                    FormatBadge(f,Modifier.size(38.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if(f==Format.DOC) "${f.label} · 기존 파일 편집" else "${f.label}  .${f.extension}",
                            style=MaterialTheme.typography.bodyMedium,
                            fontWeight=FontWeight.SemiBold,
                            color=if(enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            when(f) {Format.DOCX->"페이지와 문단";Format.XLSX->"셀과 수식";Format.PPTX->"슬라이드와 발표";Format.HWPX->"한글 문서";Format.PDF->"페이지와 주석";Format.MD->"작성과 미리보기";Format.TXT->"간결한 텍스트 편집";else->"이전 형식"},
                            style=MaterialTheme.typography.bodySmall,
                            color=MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Default.ChevronRight,null,Modifier.size(18.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.55f))
                }
                if(idx<allFormats.lastIndex) IosHairline(startIndent=64.dp)
            }
        }
    }
}
