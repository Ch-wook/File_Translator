package kr.documentstudio.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kr.documentstudio.*
import kr.documentstudio.core.*
import kr.documentstudio.data.*

@Composable
fun FormatWorkspace(s: Session,settings: Settings,vm: DocumentActions,busy: Boolean,presentation: PresentationState=PresentationState.READING,reader: ReaderActions?=null,openOffice: ()->Unit) {
    if(s.format in EditorPolicy.visualFormats) {VisualDocumentWorkspace(s,settings,vm,busy,presentation,openOffice);return}
    val family=WorkspaceFamily.of(s.format)
    val editing=presentation.allowsMutation
    val currentEditing by rememberUpdatedState(editing)
    var panel by rememberSaveable(s.id) {mutableStateOf<String?>(null)}
    var preview by rememberSaveable(s.id) {mutableStateOf(s.format==Format.MD)}
    var ink by rememberSaveable(s.id) {mutableStateOf(false)}
    val readerContext=LocalContext.current
    val readerPreferences=remember {readerContext.getSharedPreferences("reading-position",0)}
    var page by rememberSaveable(s.id) {mutableIntStateOf(readerPreferences.getInt(s.id+":page",0))}
    var readingZoom by rememberSaveable(s.id) {mutableFloatStateOf(readerPreferences.getFloat(s.id+":zoom",1f))}
    var continuous by rememberSaveable(s.id) {mutableStateOf(readerPreferences.getString(s.id+":pdf-layout-v2","continuous")!="single")}
    var readingAnchorPage by rememberSaveable(s.id) {mutableIntStateOf(readerPreferences.getInt(s.id+":anchorPage",page))}
    var readingOffset by rememberSaveable(s.id) {mutableIntStateOf(readerPreferences.getInt(s.id+":offset",0).coerceAtLeast(0))}
    var navigationRequest by remember(s.id) {mutableIntStateOf(0)}
    var search by remember {mutableStateOf(false)}
    var encoding by remember {mutableStateOf(false)}
    var ocr by remember {mutableStateOf(false)}
    val textController=remember(s.id) {NativeEditorController()}
    val markdownController=remember(s.id){MarkdownReaderController()}
    val pdfController=remember(s.id) {PdfEditorController()}
    val viewerScope=rememberCoroutineScope()
    val context=LocalContext.current
    val preferences=remember {context.getSharedPreferences("editor-display",0)}
    var displayFont by rememberSaveable {mutableStateOf(preferences.getString("font","고정폭") ?: "고정폭")}
    var displaySize by rememberSaveable {mutableFloatStateOf(preferences.getFloat("size",settings.fontSize))}
    val systemDark=androidx.compose.foundation.isSystemInDarkTheme()
    var dark by rememberSaveable {mutableStateOf(preferences.getBoolean("dark",systemDark))}
    LaunchedEffect(systemDark){if(!preferences.contains("dark"))dark=systemDark}
    var lineNumbers by rememberSaveable {mutableStateOf(preferences.getBoolean("lineNumbers",true))}
    val textStats=remember(s.edits.text){s.edits.text.codePointCount(0,s.edits.text.length) to (1+s.edits.text.count {it=='\n'})}
    var fontList by rememberSaveable {mutableStateOf(false)}
    var fontQuery by rememberSaveable {mutableStateOf("")}
    var favorites by remember {mutableStateOf(preferences.getStringSet("favorites",emptySet())!!.toSet())}
    var fontCategory by rememberSaveable {mutableStateOf("전체")}
    var wrap by rememberSaveable {mutableStateOf(preferences.getBoolean("wrap",settings.wrapLines))}
    val updatePage: (Int)->Unit={page=it.coerceIn(0,((s.pdf?.pages ?: 1)-1).coerceAtLeast(0))}
    val navigate: (Int)->Unit={updatePage(it);readingAnchorPage=page;readingOffset=0;navigationRequest++}
    SideEffect {
        reader?.search={if(s.format==Format.PDF)panel="PDF 검색" else {preview=false;search=true}}
        reader?.settings={panel="보기 설정"}
    }
    DisposableEffect(s.id) {onDispose {
        val live=if(s.format==Format.PDF&&continuous&&!currentEditing)pdfController.readPosition?.invoke() else null
        readerPreferences.edit().putInt(s.id+":page",page).putInt(s.id+":anchorPage",live?.first ?: readingAnchorPage).putInt(s.id+":offset",live?.second ?: readingOffset).putBoolean(s.id+":continuous",continuous).putFloat(s.id+":zoom",pdfController.zoom).apply()
    }}
    LaunchedEffect(page,readingAnchorPage,readingOffset,readingZoom,continuous){kotlinx.coroutines.delay(350);readerPreferences.edit().putInt(s.id+":page",page).putInt(s.id+":anchorPage",readingAnchorPage).putInt(s.id+":offset",readingOffset).putBoolean(s.id+":continuous",continuous).putFloat(s.id+":zoom",readingZoom).apply()}
    LaunchedEffect(s.base) {updatePage(page)}
    LaunchedEffect(editing) {panel=null;if(!editing)ink=false;if(s.format==Format.MD)preview=!editing}
    val imageSelected=pdfController.selected is PdfImagePlacement
    LaunchedEffect(imageSelected) {if(panel!=null)panel=if(imageSelected) "그림" else "글자"}
    fun choose(value: String){
        textController.capture();fontList=false
        if(value=="미리보기"){preview=!preview;panel=null;return}
        if(s.format==Format.MD)preview=false
        val target=when(value){"목록"->"문단";"보기","텍스트"->"글자";"이미지"->"그림";else->value}
        panel=if(panel==target)null else target
    }
    androidx.activity.compose.BackHandler(panel!=null) {panel=null;fontList=false}
    BoxWithConstraints(Modifier.fillMaxSize().testTag("workspace-${family.name.lowercase()}")) {
      val sheetLimit=(maxHeight*.4f).coerceAtMost(280.dp)
      Column(Modifier.fillMaxSize()) {
        val opaqueNativeText=!(editing && ink) && s.format!=Format.PDF && !(preview && s.format==Format.MD)
        Box(if(opaqueNativeText) Modifier.weight(1f).fillMaxWidth() else Modifier.weight(1f).fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
            when {
                editing && ink->DrawingPage(s,null,page,settings,vm,busy)
                s.format==Format.PDF && !editing && continuous && (s.pdf?.pages ?: 0)>1->PdfContinuousReader(s,page,navigationRequest,busy,onVisiblePage=updatePage,onEditPage=null,initialZoom=readingZoom,onZoomChanged={readingZoom=it;pdfController.zoom=it},initialOffset=readingOffset,initialAnchorPage=readingAnchorPage,onPositionChanged={index,offset->readingAnchorPage=index;readingOffset=offset},controller=pdfController)
                s.format==Format.PDF->PdfCanvasEditor(s,page,vm,busy,readOnly=!editing,controller=pdfController,initialZoom=readingZoom,onZoomChanged={readingZoom=it},initialOffset=if(readingAnchorPage==page)readingOffset else 0,onPositionChanged={readingAnchorPage=page;readingOffset=it})
                preview && s.format==Format.MD->MarkdownPreview(s.edits.text,busy || !editing,vm::text,viewportKey=s.id,dark=dark,displaySize=displaySize,displayFont=displayFont,controller=markdownController)
                else->NativeTextEditor(s.edits.text,displaySize,busy,wrap,vm::focus,vm::text,s.format==Format.MD,readOnly=!editing,controller=textController,showToolbar=false,fontFamily=displayFont,showLineNumbers=lineNumbers,viewportKey=s.id,dark=dark)
            }
        }
        if(s.format==Format.PDF && !editing) Surface(color=MaterialTheme.colorScheme.surface,tonalElevation=0.dp) {
            Column {
                IosHairline()
                Row(Modifier.fillMaxWidth().heightIn(min=48.dp).padding(horizontal=6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    IconButton({navigate(page-1)},enabled=!busy && page>0){Icon(Icons.AutoMirrored.Filled.NavigateBefore,"이전 페이지",tint=if(!busy && page>0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.35f))}
                    TextButton({panel="보기 설정"},enabled=!busy,modifier=Modifier.weight(1f)){
                        Text("${page+1} / ${s.pdf!!.pages}",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurface)
                    }
                    Surface(shape=androidx.compose.foundation.shape.RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surfaceContainer) {
                        Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.height(34.dp).padding(horizontal=2.dp)) {
                            IconButton({pdfController.setZoom(pdfController.zoom-.25f)},enabled=!busy && readingZoom>.5f,modifier=Modifier.size(34.dp)){Icon(Icons.Default.Remove,"빠른 축소",Modifier.size(16.dp))}
                            TextButton({panel="보기 설정"},enabled=!busy,contentPadding=PaddingValues(horizontal=6.dp),modifier=Modifier.height(34.dp)){
                                Text("${(readingZoom*100).roundToInt()}%",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
                            }
                            IconButton({pdfController.setZoom(pdfController.zoom+.25f)},enabled=!busy && readingZoom<4f,modifier=Modifier.size(34.dp)){Icon(Icons.Default.Add,"빠른 확대",Modifier.size(16.dp))}
                        }
                    }
                    IconButton({navigate(page+1)},enabled=!busy && page<s.pdf!!.pages-1){Icon(Icons.AutoMirrored.Filled.NavigateNext,"다음 페이지",tint=if(!busy && page<s.pdf!!.pages-1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.35f))}
                }
            }
        }
        if(panel!=null) MobileEditorSheet(if(fontList)"보기 글꼴" else if(s.format==Format.TXT && panel=="글자")"보기 설정" else panel!!,sheetLimit,{panel=null;fontList=false;if(editing&&s.format!=Format.PDF)textController.focus()}) {
          when(panel) {
            "글자"->if(s.format==Format.PDF) {
                val run=pdfController.selected as? PdfBodyRun
                IosInspectorCard("PDF 본문 편집") {
                    Text(run?.let {"현재 글꼴: ${it.font}"} ?: "페이지의 본문을 눌러 편집합니다.",style=MaterialTheme.typography.bodySmall)
                    Text("PDF 기존 본문은 원본 글꼴로 편집합니다. 글꼴·크기·자간·장평 변경은 지원하지 않습니다.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    IosSegmentedBar(listOf("적용" to pdfController.apply,"취소" to pdfController.cancel),enabled=!busy)
                }
                IosInspectorCard("추가 도구") {DocumentTools(s,null,vm,busy,page,navigate,"편집"){ocr=true}}
            } else {
                if(s.format==Format.MD) {
                    IosInspectorCard("서식") {
                        IosSegmentedBar(listOf(
                            "굵게" to {textController.markdown("bold")},
                            "기울임" to {textController.markdown("italic")},
                            "인라인 코드" to {textController.markdown("code")},
                            "취소선" to {textController.markdown("strike")}
                        ),enabled=!busy)
                    }
                }
                if(fontList) {
                    IosInspectorCard("글꼴 선택") {
                        OutlinedTextField(fontQuery,{fontQuery=it},label={Text("글꼴 검색")},singleLine=true,modifier=Modifier.fillMaxWidth())
                        val actualFonts=EditorFonts.names
                        IosPillStrip(listOf("전체","한국어","영문·기타","즐겨찾기").map {category->category to {fontCategory=category}},selected=fontCategory,enabled=!busy)
                        val recent=(preferences.getString("recentList",null)?.split('\n') ?: listOf(preferences.getString("recent","")!!)).filter {it in actualFonts}.take(5)
                        actualFonts.sortedBy {if(it in recent)recent.indexOf(it) else 5}.filter {EditorFonts.label(it).contains(fontQuery,true) && when(fontCategory) {"즐겨찾기"->it in favorites;"한국어"->it in EditorFonts.korean;"영문·기타"->it !in EditorFonts.korean;else->true}}.forEach {name->
                            val face=remember(name) {EditorFonts.face(context,name)}
                            Row(verticalAlignment=Alignment.CenterVertically) {
                                TextButton({displayFont=name;preferences.edit().putString("font",name).putString("recent",name).putString("recentList",(listOf(name)+recent.filter {it!=name}).take(5).joinToString("\n")).apply();fontList=false;if(s.format!=Format.MD||!preview)textController.restore()},modifier=Modifier.weight(1f)) {
                                    Column(Modifier.weight(1f)) {Text((if(name==displayFont)"✓ " else "")+EditorFonts.label(name)+(if(name in recent)" · 최근" else ""));Text("가나다 Aa 123",fontFamily=androidx.compose.ui.text.font.FontFamily(face))}
                                }
                                IconToggleButton(name in favorites,{checked->favorites=if(checked)favorites+name else favorites-name;preferences.edit().putStringSet("favorites",favorites).apply()}) {Icon(if(name in favorites)Icons.Default.Star else Icons.Default.StarBorder,name+" 즐겨찾기")}
                            }
                        }
                        IosDisclosureRow("기본 보기 글꼴",enabled=!busy) {displayFont="고정폭";preferences.edit().putString("font",displayFont).apply();fontList=false;if(s.format!=Format.MD||!preview)textController.restore()}
                    }
                } else {
                    IosInspectorCard("보기 글꼴 및 크기") {
                        IosDisclosureRow("글꼴 · $displayFont",enabled=!busy) {fontList=true}
                        var sizeText by remember(displaySize) {mutableStateOf(displaySize.toInt().toString())}
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            FilledTonalIconButton({displaySize=(displaySize-1).coerceAtLeast(8f);preferences.edit().putFloat("size",displaySize).apply()},enabled=!busy) {Text("−")}
                            OutlinedTextField(sizeText,{value->sizeText=value;value.toFloatOrNull()?.takeIf {it in 8f..72f}?.let {displaySize=it;preferences.edit().putFloat("size",it).apply()}},label={Text("보기 크기(sp)")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.weight(1f))
                            FilledTonalIconButton({displaySize=(displaySize+1).coerceAtMost(72f);preferences.edit().putFloat("size",displaySize).apply()},enabled=!busy) {Text("＋")}
                        }
                        IosPillStrip(listOf(10,12,14,16,18,20,24,28,32).map {n->"$n" to {displaySize=n.toFloat();preferences.edit().putFloat("size",displaySize).apply()}},selected="${displaySize.toInt()}",enabled=!busy)
                        Text("보기 설정 · TXT·Markdown 파일에는 글꼴·크기·색상 서식이 저장되지 않습니다.",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            "문단"->if(s.format==Format.MD) {
                IosInspectorCard("제목 수준") {
                    IosPillStrip((1..6).map {level->"제목 $level" to {textController.markdown("heading$level")}},enabled=!busy)
                }
                IosInspectorCard("목록 · 인용") {
                    IosPillStrip(listOf("heading" to "제목","list" to "글머리표","number" to "번호","task" to "체크리스트","quote" to "인용").map {(id,label)->label to {textController.markdown(id)}},enabled=!busy)
                    Text("Markdown 구문으로 저장합니다. 글자색·장평·문단 정렬은 이 형식에 저장할 수 없습니다.",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else IosInspectorCard {Text(if(s.format==Format.TXT)"TXT는 원문 텍스트와 줄바꿈을 보존합니다. 문단 서식은 지원하지 않습니다." else "PDF 문단 재배치와 줄 간격 변경은 지원하지 않습니다.",style=MaterialTheme.typography.bodySmall)}
            "표"->if(s.format==Format.MD) IosInspectorCard("표") {
                IosDisclosureRow("표 삽입",enabled=!busy){textController.markdown("table")}
                Text("Markdown 표 구문을 삽입합니다. 셀 병합은 지원하지 않습니다.",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            } else IosInspectorCard {Text("이 파일 형식은 표 구조 편집을 지원하지 않습니다.",style=MaterialTheme.typography.bodySmall)}
            "그림"->if(s.format==Format.PDF) {
                IosInspectorCard("선택한 그림") {
                    Text("페이지에서 그림을 드래그해 이동하고 오른쪽 아래 핸들로 크기를 바꿉니다.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    IosSegmentedBar(listOf("적용" to pdfController.apply,"취소" to pdfController.cancel,"이미지 삭제" to pdfController.deleteImage),enabled=!busy)
                }
                IosInspectorCard("추가 도구") {DocumentTools(s,null,vm,busy,page,navigate,"삽입"){ocr=true}}
            }
            "선택","페이지","주석","PDF 검색"->IosInspectorCard {DocumentTools(s,null,vm,busy,page,navigate,if(panel=="PDF 검색")"보기" else if(panel=="선택")"주석" else panel!!){ocr=true}}
            "삽입"->if(s.format==Format.PDF) IosInspectorCard {DocumentTools(s,null,vm,busy,page,navigate,"삽입"){ocr=true}}
                else {
                    if(s.format==Format.MD) IosInspectorCard("Markdown 삽입") {
                        IosPillStrip(listOf(
                            "링크" to {textController.markdown("link")},
                            "코드 블록" to {textController.markdown("block")},
                            "이미지 링크" to {textController.markdown("image")},
                            "표 삽입" to {textController.markdown("table")},
                            "구분선" to {textController.markdown("rule")}
                        ),enabled=!busy)
                    }
                    IosInspectorCard("클립보드") {
                        IosSegmentedBar(listOf(
                            "붙여넣기" to {textController.clipboard(android.R.id.paste)},
                            "서식 없이 붙여넣기" to {textController.clipboard(android.R.id.pasteAsPlainText)}
                        ),enabled=!busy)
                    }
                }
            "편집","찾기"->{
                IosInspectorCard("클립보드") {
                    IosSegmentedBar(listOf(
                        "복사" to {textController.clipboard(android.R.id.copy)},
                        "잘라내기" to {textController.clipboard(android.R.id.cut)},
                        "붙여넣기" to {textController.clipboard(android.R.id.paste)},
                        "전체 선택" to {textController.clipboard(android.R.id.selectAll)}
                    ),enabled=!busy)
                }
                IosInspectorCard("검색 · 문서 정보") {
                    IosDisclosureRow("검색·바꾸기",enabled=!busy){search=true}
                    Text("${textStats.first}자 · ${textStats.second}줄",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(start=4.dp))
                }
            }
            else->{
                if(editing) IosInspectorCard("작업 모드") {
                    IosSegmentedBar(listOf("보기" to {vm.readDocument();panel=null},"별도 필기" to {ink=!ink;panel=null},"문자 인식" to {ocr=true}),enabled=!busy)
                }
                if(s.format!=Format.PDF) {
                    if(s.format!=Format.MD||!preview) IosInspectorCard("편집 · 이동") {
                        IosSegmentedBar(buildList {
                            add("복사" to {textController.clipboard(android.R.id.copy)})
                            if(editing) add("잘라내기" to {textController.clipboard(android.R.id.cut)})
                            add("전체 선택" to {textController.clipboard(android.R.id.selectAll)})
                        },enabled=!busy)
                        IosSegmentedBar(listOf(
                            "문서 맨 위" to {if(s.format==Format.MD&&preview)markdownController.navigate(false) else textController.navigate(false)},
                            "문서 맨 아래" to {if(s.format==Format.MD&&preview)markdownController.navigate(true) else textController.navigate(true)}
                        ),enabled=!busy)
                        if(editing) IosDisclosureRow("검색·바꾸기",enabled=!busy){search=true}
                    } else IosInspectorCard("문서 이동") {
                        IosSegmentedBar(listOf(
                            "문서 맨 위" to {markdownController.navigate(false)},
                            "문서 맨 아래" to {markdownController.navigate(true)}
                        ),enabled=!busy)
                    }
                    IosInspectorCard("화면 · 글꼴") {
                        if(s.format==Format.MD) IosDisclosureRow(if(preview)if(editing)"원문 편집" else "원본 Markdown 보기" else "미리보기",enabled=!busy){preview=!preview;panel=null}
                        IosDisclosureRow("보기 글꼴·크기",enabled=!busy){panel="글자"}
                        if(editing) IosDisclosureRow("저장 인코딩",enabled=!busy){encoding=true}
                        if(s.format!=Format.MD||!preview) IosToggleRow("자동 줄바꿈",wrap,{wrap=it;preferences.edit().putBoolean("wrap",it).apply()})
                        IosToggleRow("어두운 보기",dark,{dark=it;preferences.edit().putBoolean("dark",it).apply()})
                        if(s.format!=Format.MD||!preview) IosToggleRow("줄 번호",lineNumbers,{lineNumbers=it;preferences.edit().putBoolean("lineNumbers",it).apply()})
                        IosDisclosureRow("기기 색상 설정 따르기",enabled=!busy){preferences.edit().remove("dark").apply();dark=systemDark}
                    }
                    Text("${textStats.first}자 · ${textStats.second}줄 · "+(if(s.dirty)"수정됨 · 작업 복사본 자동 저장" else "변경 사항 없음"),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(horizontal=8.dp,vertical=4.dp))
                } else {
                    IosInspectorCard("페이지 이동") {
                        if(!editing) IosToggleRow("연속 페이지 보기",continuous,{readingAnchorPage=page;readingOffset=0;continuous=it;readerPreferences.edit().putString(s.id+":pdf-layout-v2",if(it)"continuous" else "single").apply()},switchModifier=Modifier.testTag("pdf-continuous-toggle"))
                        IosSegmentedBar(listOf("첫 페이지" to {navigate(0);panel=null},"이전 페이지" to {navigate(page-1)},"다음 페이지" to {navigate(page+1)},"마지막 페이지" to {navigate(s.pdf!!.pages-1);panel=null}),enabled=!busy)
                        var pageInput by remember(page) {mutableStateOf((page+1).toString())}
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(pageInput,{pageInput=it},label={Text("페이지 번호")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.weight(1f))
                            FilledTonalButton({pageInput.toIntOrNull()?.takeIf {it in 1..s.pdf!!.pages}?.let {navigate(it-1);panel=null}},enabled=!busy) {Text("이동")}
                        }
                    }
                    IosInspectorCard("확대 · 배율 (${(pdfController.zoom*100).toInt()}%)") {
                        IosSegmentedBar(listOf(
                            "축소" to {pdfController.setZoom(pdfController.zoom-.25f)},
                            "너비 맞춤" to {pdfController.setZoom(1f)},
                            "전체 페이지 맞춤" to {panel=null;viewerScope.launch {withFrameNanos{};withFrameNanos{};pdfController.fitPage()}},
                            "확대" to {pdfController.setZoom(pdfController.zoom+.25f)}
                        ),enabled=!busy)
                        IosPillStrip(listOf(0.75f to "75%",1f to "100%",1.5f to "150%",2f to "200%",3f to "300%").map {(value,label)->label to {pdfController.setZoom(value)}},selected="${(pdfController.zoom*100).toInt()}%",enabled=!busy)
                    }
                    IosInspectorCard("검색 · 편집") {
                        IosDisclosureRow("PDF 검색",enabled=!busy){panel="PDF 검색"}
                        if(editing) {
                            IosSegmentedBar(listOf("페이지 도구" to {panel="페이지"},"주석" to {panel="주석"}),enabled=!busy)
                            DocumentTools(s,null,vm,busy,page,navigate,"편집"){ocr=true}
                        }
                    }
                    Text(if(s.dirty)"수정됨 · 원본과 분리된 작업 복사본에 자동 저장" else "변경 사항 없음",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(horizontal=8.dp,vertical=4.dp))
                }
            }
          }
        }
        if(editing && !ink && s.format!=Format.PDF && !(s.format==Format.MD && preview)) {
            val quickActions=if(s.format==Format.MD) listOf(
                QuickEditAction("B","빠른 굵게"){textController.markdown("bold")},
                QuickEditAction("I","빠른 기울임"){textController.markdown("italic")},
                QuickEditAction("H","빠른 제목"){textController.markdown("heading")},
                QuickEditAction("•","빠른 목록"){textController.markdown("list")},
                QuickEditAction("☑","빠른 체크리스트"){textController.markdown("task")},
                QuickEditAction("`","빠른 코드"){textController.markdown("code")},
                QuickEditAction("URL","빠른 링크"){textController.markdown("link")},
                QuickEditAction("⊞","빠른 표"){textController.markdown("table")},
                QuickEditAction("Tab","들여쓰기"){textController.indentLines(false)},
                QuickEditAction("⇤","내어쓰기"){textController.indentLines(true)},
                QuickEditAction("⇄","빠른 찾기"){search=true}
            ) else listOf(
                QuickEditAction("Tab","들여쓰기"){textController.indentLines(false)},
                QuickEditAction("⇤","내어쓰기"){textController.indentLines(true)},
                QuickEditAction("()","괄호 삽입"){textController.insertSnippet("(",")")},
                QuickEditAction("{}","중괄호 삽입"){textController.insertSnippet("{","}")},
                QuickEditAction("[]","대괄호 삽입"){textController.insertSnippet("[","]")},
                QuickEditAction("\"\"","따옴표 삽입"){textController.insertSnippet("\"","\"")},
                QuickEditAction("⇄","빠른 찾기"){search=true},
                QuickEditAction("줄바꿈","빠른 자동 줄바꿈",active=wrap){wrap=!wrap;preferences.edit().putBoolean("wrap",wrap).apply()},
                QuickEditAction("줄번호","빠른 줄 번호",active=lineNumbers){lineNumbers=!lineNumbers;preferences.edit().putBoolean("lineNumbers",lineNumbers).apply()},
                QuickEditAction("↑","빠른 문서 맨 위"){textController.navigate(false)},
                QuickEditAction("↓","빠른 문서 맨 아래"){textController.navigate(true)}
            )
            QuickEditBar(quickActions,!busy)
        }
        if(editing) {
            val items=when(s.format) {
                Format.TXT->listOf(MobileDockItem("편집",Icons.Default.Edit),MobileDockItem("찾기",Icons.Default.Search),MobileDockItem("보기",Icons.Default.Tune),MobileDockItem("더보기",Icons.Default.MoreHoriz))
                Format.MD->listOf(MobileDockItem("글자",Icons.Default.TextFields),MobileDockItem("목록",Icons.Default.FormatListBulleted),MobileDockItem("삽입",Icons.Default.Add),MobileDockItem("미리보기",Icons.Default.Visibility),MobileDockItem("더보기",Icons.Default.MoreHoriz))
                else->listOf(MobileDockItem("선택",Icons.Default.SelectAll),MobileDockItem("주석",Icons.Default.Draw),MobileDockItem(if(imageSelected)"이미지" else "텍스트",if(imageSelected)Icons.Default.Image else Icons.Default.TextFields),MobileDockItem("페이지",Icons.Default.Description),MobileDockItem("더보기",Icons.Default.MoreHoriz))
            }
            val selected=if(s.format==Format.MD && preview)"미리보기" else when(panel) {"글자"->if(s.format==Format.TXT)"보기" else if(s.format==Format.PDF)"텍스트" else "글자";"문단"->"목록";"그림"->"이미지";else->panel}
            MobileEditorDock(items,selected,!busy,::choose)
        }
      }
    }
    if(search) SearchDialog(s,vm,textController,readOnly=!editing){search=false}
    if(ocr) OcrDialog(s,null,page,vm){ocr=false}
    if(encoding && s.textContent!=null)EncodingDialog(s,vm){encoding=false}
}
@Composable
private fun EncodingDialog(s: Session,vm: DocumentActions,close: ()->Unit) {
    var charset by remember {mutableStateOf(s.textContent!!.charset)}
    var bom by remember {mutableStateOf(s.textContent!!.bom)}
    IosModalDialog(
        title="저장 인코딩",
        onDismiss=close,
        dismissText="취소",
        confirmText="적용",
        onConfirm={vm.reencode(charset,bom && charset!="MS949");close()}
    ) {
        IosGroupedCard {
            Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                IosSegmentedBar(
                    items=listOf("UTF-8","UTF-16LE","UTF-16BE","MS949").map {cs->cs to {charset=cs}},
                    selected=charset
                )
                IosToggleRow("BOM 포함",bom && charset!="MS949",{if(charset!="MS949") bom=it})
                Text("변환할 수 없는 문자는 저장 전에 알려드립니다.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
