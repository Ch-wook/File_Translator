package kr.documentstudio.ui

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.widget.EditText
import android.text.TextWatcher
import android.text.Editable
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kr.documentstudio.*
import kr.documentstudio.core.*
import kr.documentstudio.data.*

private val IosBlue=Color(0xFF007AFF)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioApp(vm: EditorViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context=LocalContext.current
    val focus=LocalFocusManager.current
    val view=LocalView.current
    val reader=remember(state.active) {ReaderActions()}
    var fullScreen by rememberSaveable(state.active) {mutableStateOf(false)}
    var info by remember {mutableStateOf(false)}
    val editing=state.active?.let {state.presentation(it).allowsMutation}==true
    LaunchedEffect(editing,state.active) {
        if(editing)fullScreen=false
        else if(androidx.core.view.ViewCompat.getRootWindowInsets(view)?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime())!=false)
            (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(view.windowToken,0)
    }
    var newDialog by remember { mutableStateOf(false) }
    var settingsDialog by rememberSaveable { mutableStateOf(false) }
    var recoveryDialog by rememberSaveable {mutableStateOf(false)}
    var problemDialog by rememberSaveable {mutableStateOf(false)}
    var splitLeft by rememberSaveable {mutableStateOf<String?>(null)}
    var splitRight by rememberSaveable {mutableStateOf<String?>(null)}
    var pendingSaveId by rememberSaveable {mutableStateOf<String?>(null)}
    var pendingPdfId by rememberSaveable {mutableStateOf<String?>(null)}
    var encryptedDialogId by rememberSaveable {mutableStateOf<String?>(null)}
    var pendingBackupId by rememberSaveable {mutableStateOf<String?>(null)}
    var browserUri by rememberSaveable {mutableStateOf(context.getSharedPreferences("file-browser",0).getString("tree",null))}
    var showBrowser by rememberSaveable {mutableStateOf(false)}
    val snackbar=remember { SnackbarHostState() }
    val open=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if(uri!=null) {
        runCatching { context.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            .recoverCatching { context.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        vm.open(uri,visual=true)
    } }
    val treePicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) {uri -> if(uri!=null) {
        runCatching {context.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)}
            .recoverCatching {context.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)}
        browserUri=uri.toString();showBrowser=true
        context.getSharedPreferences("file-browser",0).edit().putString("tree",uri.toString()).apply()
    }}
    // Separate contracts retain the requested file format through Activity recreation.
    val saveLaunchers=Format.entries.associateWith { format -> rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(format.mime)) { uri ->
        val target=pendingSaveId;pendingSaveId=null
        if(uri!=null && target!=null) {
        runCatching { context.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
        vm.save(uri,target)
    } } }
    // Android's file provider may append .txt for text/plain. The generic MIME
    // preserves an explicit developer/Markdown filename, including dotfiles.
    val textSave=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) {uri ->
        val target=pendingSaveId;pendingSaveId=null
        if(uri!=null && target!=null){
            runCatching {context.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)}
            vm.save(uri,target)
        }
    }
    val pdf=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) {uri -> if(uri!=null) pendingPdfId?.let {vm.exportPdf(uri,it)};pendingPdfId=null}
    val backup=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) {uri -> if(uri!=null) pendingBackupId?.let {vm.backup(uri,it)};pendingBackupId=null}
    val encryptedBackup=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) {uri->vm.finishEncryptedBackup(uri)}
    val office=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {result -> vm.finishOffice(result.data?.getStringExtra("sessionId"),result.data?.getBooleanExtra("saveOriginal",false)==true,result.data?.getStringExtra("error"))}
    val launchOffice: (String,OpenIntent)->Unit = {id,intentMode -> vm.openOffice(id,intentMode) {s,file ->
        office.launch(Intent(context,if(s.format in setOf(Format.HWP,Format.HWPX)) HangulEditorActivity::class.java else org.libreoffice.androidlib.StudioOfficeActivity::class.java)
            .putExtra("sessionId",s.id).putExtra("workingPath",file.absolutePath).putExtra("displayName",s.name).putExtra("originalUri",s.uri).putExtra("openIntent",intentMode.name))
    }}
    val openOffice: (String)->Unit = {id -> launchOffice(id,OpenIntent.VIEW)}
    val documentLaunchLifecycle=LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(state.officeLaunch,state.busy,documentLaunchLifecycle) {
        val request=state.officeLaunch
        if(request!=null && !state.busy) {
            // External cold-start imports can finish before MainActivity is resumed.
            // Keep the request until the host is foregrounded instead of launching
            // a native window underneath the Activity that is still starting.
            documentLaunchLifecycle.currentStateFlow.first {it.isAtLeast(Lifecycle.State.RESUMED)}
            if(vm.state.value.officeLaunch==request && !vm.state.value.busy) {
                vm.consumeOfficeLaunch(request);launchOffice(request.sessionId,request.openIntent)
            }
        }
    }
    val saveAs: ()->Unit = { state.session?.let { s ->
        pendingSaveId=s.id
        if(s.textContent!=null)textSave.launch(TextFiles.saveName(s.name,s.format))
        else saveLaunchers.getValue(s.format).launch(TextFiles.saveName(s.name,s.format))
    } }
    val save: ()->Unit = { state.session?.let { s -> if(s.uri==null || s.pdf?.archival==true) saveAs() else vm.save(Uri.parse(s.uri),s.id) } }
    LaunchedEffect(state.saveRequest,state.busy) {
        val id=state.saveRequest
        if(id!=null && !state.busy) {
            val target=state.tabs.firstOrNull {it.id==id}
            vm.consumeSaveRequest(id)
            if(target!=null) {pendingSaveId=id;if(target.textContent!=null)textSave.launch(target.name) else saveLaunchers.getValue(target.format).launch(target.name)}
        }
    }
    val selectTab: (String)->Unit = {id ->
        if(splitLeft!=null && id!=splitLeft && id!=splitRight) {
            if(state.active==splitLeft) splitLeft=id else splitRight=id
        }
        vm.restore(id,visual=true)
    }
    LaunchedEffect(state.tabs.map {it.id}) {
        if(state.tabs.none {it.id==splitLeft} || state.tabs.none {it.id==splitRight}) {splitLeft=null;splitRight=null}
    }
    LaunchedEffect(state.active) {
        if(state.active==null) {
            // The TXT/MD editor is a native EditText with its own IME connection.
            (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                .hideSoftInputFromWindow(view.windowToken,0)
            view.rootView.findFocus()?.clearFocus()
            focus.clearFocus(force=true)
        }
    }
    LaunchedEffect(state.message) { state.message?.let {message->
        val answer=snackbar.showSnackbar(message,actionLabel=if(state.problem!=null)"자세히" else null,withDismissAction=true)
        if(answer==SnackbarResult.ActionPerformed)problemDialog=true
        vm.message(null)
    } }
    BackHandler(state.session!=null && !state.busy) { if(state.active?.let {state.presentation(it).allowsMutation}==true) vm.readDocument() else vm.home() }
    val accent=state.session?.let {WorkspaceFamily.of(it.format).accent} ?: IosBlue
    StudioTheme(accent) {
        Scaffold(containerColor=MaterialTheme.colorScheme.background,topBar={
            if(state.session==null) TopAppBar(
                colors=TopAppBarDefaults.topAppBarColors(containerColor=MaterialTheme.colorScheme.background),
                title={ Text("문서 스튜디오",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold) },
                actions={
                    IconButton(onClick={recoveryDialog=true},modifier=Modifier.size(48.dp)) {
                        Box(Modifier.size(34.dp).background(MaterialTheme.colorScheme.surface,androidx.compose.foundation.shape.CircleShape),contentAlignment=Alignment.Center) {
                            Icon(Icons.Default.Restore,"저장 복구",Modifier.size(20.dp),tint=MaterialTheme.colorScheme.primary)
                        }
                    }
                    IconButton(onClick={settingsDialog=true},modifier=Modifier.size(48.dp).testTag("home-settings-button")) {
                        Box(Modifier.size(34.dp).background(MaterialTheme.colorScheme.surface,androidx.compose.foundation.shape.CircleShape),contentAlignment=Alignment.Center) {
                            Icon(Icons.Default.Settings,"설정",Modifier.size(20.dp),tint=MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            ) else if(!fullScreen || editing) {
                val s=state.session!!
                Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
                    TopAppBar(
                        modifier=Modifier.statusBarsPadding().height(48.dp).testTag("mobile-editor-header"),
                        colors=TopAppBarDefaults.topAppBarColors(containerColor=MaterialTheme.colorScheme.surface),
                        windowInsets=WindowInsets(0,0,0,0),
                        expandedHeight=48.dp,
                        title={Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                            if(s.dirty) Box(Modifier.size(7.dp).background(MaterialTheme.colorScheme.primary,RoundedCornerShape(4.dp)))
                            Text(s.name,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleSmall)
                        }},
                        navigationIcon={ IconButton(onClick={if(state.presentation(s.id).allowsMutation) vm.readDocument() else vm.home()},enabled=!state.busy) { Icon(Icons.AutoMirrored.Filled.ArrowBack,if(state.presentation(s.id).allowsMutation) "보기로" else "홈",tint=MaterialTheme.colorScheme.primary) } },
                        actions={
                            if(editing) {
                                IconButton(onClick={vm.undo()},enabled=!state.busy && vm.canUndo(s.id)) { Icon(Icons.AutoMirrored.Filled.Undo,"실행 취소") }
                                IconButton(onClick={vm.redo()},enabled=!state.busy && vm.canRedo(s.id)) { Icon(Icons.AutoMirrored.Filled.Redo,"다시 실행") }
                                IconButton(onClick=save,enabled=!state.busy && s.dirty) { Icon(Icons.Default.Save,"저장",tint=if(!state.busy && s.dirty) MaterialTheme.colorScheme.primary else LocalContentColor.current) }
                            } else {
                                if(s.format !in DocumentRepository.visualFormats)IconButton(onClick={reader.search()},enabled=!state.busy) {Icon(Icons.Default.Search,"문서 검색")}
                                FilledTonalIconButton(onClick={vm.beginEditing()},enabled=!state.busy && state.presentation(s.id)!=PresentationState.READ_ONLY,modifier=Modifier.testTag("edit-document"),colors=IconButtonDefaults.filledTonalIconButtonColors(containerColor=MaterialTheme.colorScheme.primaryContainer,contentColor=MaterialTheme.colorScheme.onPrimaryContainer)) {Icon(Icons.Default.Edit,"편집하기")}
                            }
                            var menu by remember { mutableStateOf(false) }
                            IconButton(onClick={menu=true},enabled=!state.busy) { Icon(Icons.Default.MoreHoriz,"문서 메뉴") }
                            DropdownMenu(expanded=menu,onDismissRequest={menu=false},shape=RoundedCornerShape(16.dp),containerColor=MaterialTheme.colorScheme.surface) {
                                DropdownMenuItem(
                                    text={Text(if(s.dirty) "원본에 미저장 · 기기에 복구본 자동 보관" else "원본 파일에 저장됨",style=MaterialTheme.typography.labelMedium)},
                                    leadingIcon={Icon(if(s.dirty)Icons.Default.EditNote else Icons.Default.CheckCircle,null,Modifier.size(18.dp),tint=if(s.dirty) MaterialTheme.colorScheme.primary else Color(0xFF34C759))},
                                    enabled=false,onClick={}
                                )
                                IosHairline()
                                Text("보기 · 모드",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(horizontal=16.dp,vertical=6.dp))
                                if(!editing && s.format !in DocumentRepository.visualFormats) {
                                    DropdownMenuItem(text={Text("전체 화면 보기")},leadingIcon={Icon(Icons.Default.Fullscreen,null,Modifier.size(20.dp))},onClick={menu=false;fullScreen=true})
                                    DropdownMenuItem(text={Text("보기 설정")},leadingIcon={Icon(Icons.Default.Tune,null,Modifier.size(20.dp))},onClick={menu=false;reader.settings()})
                                }
                                DropdownMenuItem(text={Text(if(state.presentation(s.id).allowsMutation) "읽기 모드로 전환" else "편집하기")},leadingIcon={Icon(if(state.presentation(s.id).allowsMutation)Icons.Default.Visibility else Icons.Default.Edit,null,Modifier.size(20.dp),tint=MaterialTheme.colorScheme.primary)},enabled=state.presentation(s.id)!=PresentationState.READ_ONLY,onClick={menu=false;if(state.presentation(s.id).allowsMutation) vm.readDocument() else vm.beginEditing()})
                                if(s.format in DocumentRepository.visualFormats) DropdownMenuItem(text={Text("원본 문서 보기")},leadingIcon={Icon(Icons.Default.OpenInNew,null,Modifier.size(20.dp))},onClick={menu=false;openOffice(s.id)})
                                DropdownMenuItem(text={Text("파일 정보")},leadingIcon={Icon(Icons.Default.Info,null,Modifier.size(20.dp))},onClick={menu=false;info=true})
                                IosHairline()
                                Text("문서 · 전환",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(horizontal=16.dp,vertical=6.dp))
                                state.tabs.filter {it.id!=s.id}.forEach {other->DropdownMenuItem(text={Text(other.name,maxLines=1,overflow=TextOverflow.Ellipsis)},leadingIcon={Icon(Icons.Default.Description,null,Modifier.size(18.dp))},onClick={menu=false;selectTab(other.id)})}
                                DropdownMenuItem(text={Text("새 문서")},leadingIcon={Icon(Icons.Default.NoteAdd,null,Modifier.size(20.dp))},onClick={menu=false;newDialog=true})
                                DropdownMenuItem(text={Text("파일 열기")},leadingIcon={Icon(Icons.Default.FolderOpen,null,Modifier.size(20.dp))},onClick={menu=false;open.launch(arrayOf("*/*"))})
                                DropdownMenuItem(text={Text(if(splitLeft==null) "두 문서 나란히 편집" else "분할 편집 끝내기")},leadingIcon={Icon(Icons.Default.ViewWeek,null,Modifier.size(20.dp))},enabled=splitLeft!=null || (state.tabs.count {it.format !in DocumentRepository.visualFormats}>=2 && s.format !in DocumentRepository.visualFormats),onClick={
                                    menu=false
                                    if(splitLeft!=null) {splitLeft=null;splitRight=null}
                                    else {splitLeft=s.id;splitRight=state.tabs.last {it.id!=s.id && it.format !in DocumentRepository.visualFormats}.id}
                                })
                                DropdownMenuItem(text={Text("파일 변환")},leadingIcon={Icon(Icons.Default.Transform,null,Modifier.size(20.dp))},onClick={menu=false;vm.prepareConversion {id->context.startActivity(Intent(context,ConversionActivity::class.java).putExtra("sessionId",id))}})
                                IosHairline()
                                Text("저장 · 백업 · 복구",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(horizontal=16.dp,vertical=6.dp))
                                DropdownMenuItem(text={Text("다른 이름으로 저장")},leadingIcon={Icon(Icons.Default.SaveAs,null,Modifier.size(20.dp))},onClick={menu=false;saveAs()})
                                if(s.format !in EditorPolicy.visualFormats) DropdownMenuItem(text={Text("필기 포함 PDF 내보내기")},leadingIcon={Icon(Icons.Default.PictureAsPdf,null,Modifier.size(20.dp))},onClick={menu=false;pendingPdfId=s.id;pdf.launch(s.name.substringBeforeLast('.')+"-필기.pdf")})
                                DropdownMenuItem(text={Text("문서·필기 암호화 백업")},leadingIcon={Icon(Icons.Default.Lock,null,Modifier.size(20.dp))},onClick={menu=false;encryptedDialogId=s.id})
                                DropdownMenuItem(text={Text("문서·필기 복구 ZIP 백업")},leadingIcon={Icon(Icons.Default.FolderZip,null,Modifier.size(20.dp))},onClick={menu=false;pendingBackupId=s.id;backup.launch(s.name.substringBeforeLast('.')+"-백업.zip")})
                                DropdownMenuItem(text={Text("저장 복구")},leadingIcon={Icon(Icons.Default.Restore,null,Modifier.size(20.dp))},onClick={menu=false;recoveryDialog=true})
                                if(s.recoveryWarning!=null) DropdownMenuItem(text={Text("정밀 편집 복구본 보관 후 다시 시작")},leadingIcon={Icon(Icons.Default.History,null,Modifier.size(20.dp))},onClick={menu=false;vm.archiveOfficeRecovery()})
                                IosHairline()
                                if(s.format !in EditorPolicy.visualFormats) DropdownMenuItem(text={Text("본문·필기 인쇄")},leadingIcon={Icon(Icons.Default.Print,null,Modifier.size(20.dp))},onClick={menu=false;vm.print(context)})
                                DropdownMenuItem(text={Text("설정")},leadingIcon={Icon(Icons.Default.Settings,null,Modifier.size(20.dp))},onClick={menu=false;settingsDialog=true})
                                DropdownMenuItem(text={Text("탭 닫기 (복구본 보존)",color=MaterialTheme.colorScheme.error)},leadingIcon={Icon(Icons.Default.Close,null,Modifier.size(20.dp),tint=MaterialTheme.colorScheme.error)},onClick={menu=false;vm.close(s.id)})
                            }
                        }
                    )
                    IosHairline()
                }
            }
        }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.fillMaxSize().imePadding()) {
                if(state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if(state.session==null && state.tabs.isNotEmpty()) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=4.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    state.tabs.forEach { s ->
                        Surface(
                            onClick={if(!state.busy) selectTab(s.id)},
                            enabled=!state.busy,
                            shape=RoundedCornerShape(18.dp),
                            color=if(state.active==s.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                        ) {
                            Text((if(s.dirty) "• " else "")+s.name,maxLines=1,style=MaterialTheme.typography.labelMedium,color=if(state.active==s.id) Color.White else MaterialTheme.colorScheme.onSurface,modifier=Modifier.padding(horizontal=12.dp,vertical=7.dp))
                        }
                    }
                    Surface(onClick={newDialog=true},enabled=!state.busy,shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.primaryContainer) {
                        Text("+ 새 문서",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onPrimaryContainer,fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(horizontal=12.dp,vertical=7.dp))
                    }
                }
                if(state.session==null) WorkspaceHome(state,vm,{newDialog=true},{open.launch(arrayOf("*/*"))},{
                    if(browserUri==null) treePicker.launch(null) else showBrowser=true
                },{vm.create(it,visual=true)})
                else {
                    val left=state.tabs.firstOrNull {it.id==splitLeft};val right=state.tabs.firstOrNull {it.id==splitRight}
                    if(left!=null && right!=null) BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                        if(maxWidth>=840.dp) Row(Modifier.fillMaxSize()) {
                            EditorPane(left,state,vm,openOffice,true,Modifier.weight(1f).fillMaxHeight(),"왼쪽",reader=if(state.active==left.id)reader else null)
                            EditorPane(right,state,vm,openOffice,true,Modifier.weight(1f).fillMaxHeight(),"오른쪽",reader=if(state.active==right.id)reader else null)
                        } else if(maxHeight>=680.dp) Column(Modifier.fillMaxSize()) {
                            EditorPane(left,state,vm,openOffice,true,Modifier.weight(1f).fillMaxWidth(),"왼쪽",reader=if(state.active==left.id)reader else null)
                            EditorPane(right,state,vm,openOffice,true,Modifier.weight(1f).fillMaxWidth(),"오른쪽",reader=if(state.active==right.id)reader else null)
                        } else Column(Modifier.fillMaxSize()) {
                            Row {TextButton({vm.select(left.id)},enabled=!state.busy) {Text("왼쪽 문서")};TextButton({vm.select(right.id)},enabled=!state.busy) {Text("오른쪽 문서")};Text("좁은 창 · 선택한 문서 표시",style=MaterialTheme.typography.labelSmall)}
                            EditorPane(if(state.active==left.id) left else right,state,vm,openOffice,true,Modifier.weight(1f).fillMaxWidth(),if(state.active==left.id) "왼쪽" else "오른쪽",reader=reader)
                        }
                    } else EditorPane(state.session!!,state,vm,openOffice,false,Modifier.weight(1f).fillMaxWidth(),reader=reader)
                }
            }
            if(fullScreen && !editing && state.session!=null) Popup(alignment=Alignment.BottomEnd,
                properties=PopupProperties(focusable=false,dismissOnBackPress=false,dismissOnClickOutside=false)) {
                Surface(
                    onClick={fullScreen=false},
                    modifier=Modifier.navigationBarsPadding().padding(end=14.dp,bottom=18.dp).heightIn(min=48.dp).semantics {contentDescription="메뉴 표시"},
                    shape=RoundedCornerShape(24.dp),
                    color=MaterialTheme.colorScheme.surface.copy(alpha=.94f),
                    shadowElevation=6.dp,
                    border=BorderStroke(0.5.dp,MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(Modifier.padding(horizontal=14.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.FullscreenExit,null,Modifier.size(20.dp),tint=MaterialTheme.colorScheme.primary)
                        Text("메뉴",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            SnackbarHost(snackbar,Modifier.align(Alignment.TopCenter).padding(horizontal=8.dp,vertical=6.dp))
            }
        }
        if(info && state.session!=null) {
            val s=state.session!!
            IosModalDialog(title="파일 정보",onDismiss={info=false},dismissText="닫기") {
                IosGroupedCard {
                    Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        FormatBadge(s.format,Modifier.size(44.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.name,style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                            Text(if(s.dirty) "원본에 저장되지 않은 변경이 있습니다." else "원본 파일에 저장됨",style=MaterialTheme.typography.bodySmall,color=if(s.dirty) MaterialTheme.colorScheme.primary else Color(0xFF34C759))
                        }
                    }
                    IosHairline(startIndent=14.dp)
                    IosGroupedRow(
                        title="형식",
                        trailingText=if(s.textContent!=null) s.name.substringAfterLast('.',"텍스트 원문").uppercase()+" · 텍스트 보기" else s.format.extension.uppercase(),
                        showChevron=false,
                        onClick={}
                    )
                    IosHairline(startIndent=14.dp)
                    IosGroupedRow(title="파일 크기",trailingText="${s.base.length()/1024} KiB",showChevron=false,onClick={})
                }
            }
        }
        if(newDialog) NewDocumentDialog(state.busy,{newDialog=false;vm.create(it,visual=true)}) {newDialog=false}
        if(state.lockedBackupUri!=null) key(state.lockedBackupUri) {BackupPasswordDialog(false,state.busy,state.message,vm::unlockBackup,vm::cancelBackupUnlock)}
        encryptedDialogId?.let {id->BackupPasswordDialog(true,state.busy,onConfirm={password->
            val name=state.tabs.firstOrNull {it.id==id}?.name
            if(vm.prepareEncryptedBackup(id,password)) encryptedBackup.launch((name ?: "문서").substringBeforeLast('.')+"-백업.dsbackup")
            encryptedDialogId=null
        },onDismiss={encryptedDialogId=null})}
        if(settingsDialog) SettingsDialog(state.settings,vm::settings,vm::cleanupTemporary,{settingsDialog=false;recoveryDialog=true}) {settingsDialog=false}
        if(recoveryDialog) SaveRecoveryDialog(vm.repository,vm::message) {recoveryDialog=false}
        if(problemDialog && state.problem!=null) {
            IosModalDialog(
                title=state.problem!!.title,
                onDismiss={problemDialog=false;vm.dismissProblem()},
                dismissText="닫기",
                confirmText="저장 복구",
                onConfirm={problemDialog=false;recoveryDialog=true}
            ) {
                IosGroupedCard {
                    Text(state.problem!!.advice,style=MaterialTheme.typography.bodyMedium,modifier=Modifier.padding(14.dp))
                }
            }
        }
        if(showBrowser && browserUri!=null) FolderBrowser(Uri.parse(browserUri),state.busy,{vm.openExternal(it)},{treePicker.launch(Uri.parse(browserUri))}) {showBrowser=false}
    }
}

@Composable
private fun EditorPane(s: Session,state: UiState,model: EditorViewModel,openOffice: (String)->Unit,split: Boolean,modifier: Modifier,label: String="",reader: ReaderActions?=null) {
    val actions=remember(model,s.id) {model.documentActions(s.id)}
    Column(modifier.then(if(split) Modifier.border(if(state.active==s.id) 2.dp else 1.dp,if(state.active==s.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant) else Modifier)
        .onFocusChanged {if(it.hasFocus && state.active!=s.id) actions.focus()}.focusGroup()
        .pointerInput(s.id) {awaitEachGesture {awaitFirstDown(requireUnconsumed=false,pass=PointerEventPass.Initial);actions.focus()}}
        .testTag("document-pane-${s.id}").semantics {contentDescription="$label ${s.name} 편집창"}) {
        if(split) Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically) {
            TextButton(actions::focus,enabled=!state.busy,modifier=Modifier.weight(1f)) {Text("$label · ${s.name}",maxLines=1,overflow=TextOverflow.Ellipsis)}
            IconButton({model.undo(s.id)},enabled=!state.busy && model.canUndo(s.id)) {Icon(Icons.AutoMirrored.Filled.Undo,"$label 실행 취소")}
            IconButton({model.redo(s.id)},enabled=!state.busy && model.canRedo(s.id)) {Icon(Icons.AutoMirrored.Filled.Redo,"$label 다시 실행")}
        }
        key(s.id) {FormatWorkspace(s,state.settings,actions,state.busy,presentation=state.presentation(s.id),reader=reader) {openOffice(s.id)}}
    }
}

@Composable
private fun SettingsDialog(settings: Settings,change: (Settings)->Unit,cleanup: ()->Unit,recovery: ()->Unit,close: ()->Unit) {
    var licenses by remember {mutableStateOf(false)}
    var officeLicenses by remember {mutableStateOf(false)}
    var privacy by remember {mutableStateOf(false)}
    var diagnostics by remember {mutableStateOf(false)}
    IosModalDialog(title="편집 설정",onDismiss=close,dismissText="완료") {
        IosSectionLabel("필기 · 텍스트")
        IosGroupedCard {
            Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                IosIconSquare(Icons.Default.Draw,Color(0xFF007AFF))
                Column(Modifier.weight(1f)) {
                    Text("펜 전용 필기",style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.Medium)
                    Text("손가락 입력 무시 · 정전식 펜은 손가락으로 인식될 수 있음",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(settings.stylusOnly,{change(settings.copy(stylusOnly=it))})
            }
            IosHairline(startIndent=56.dp)
            Column(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=10.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text("편집 글자 크기",style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.Medium,modifier=Modifier.weight(1f))
                    Text("${settings.fontSize.toInt()} sp",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
                }
                Slider(settings.fontSize,{change(settings.copy(fontSize=it))},valueRange=12f..28f,steps=15)
            }
            IosHairline(startIndent=14.dp)
            Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                IosIconSquare(Icons.Default.WrapText,Color(0xFF5856D6))
                Text("텍스트 자동 줄바꿈",style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.Medium,modifier=Modifier.weight(1f))
                Switch(settings.wrapLines,{change(settings.copy(wrapLines=it))})
            }
            IosHairline(startIndent=56.dp)
            Column(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("BOM 없는 텍스트 열기 인코딩",style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.Medium)
                IosSegmentedBar(
                    items=listOf("UTF-8","MS949").map {e -> e to {change(settings.copy(encoding=e))}},
                    selected=settings.encoding
                )
                Text("BOM 인코딩을 우선하고 저장 시 인코딩과 원래 줄바꿈을 유지합니다.",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        IosSectionLabel("복구 · 유지 관리")
        IosGroupedCard {
            IosGroupedRow("저장·서명 복구",icon=Icons.Default.Restore,iconColor=Color(0xFF34C759),onClick=recovery)
            IosHairline(startIndent=56.dp)
            IosGroupedRow("임시 변환 파일 정리",icon=Icons.Default.CleaningServices,iconColor=Color(0xFFFF9500),onClick=cleanup)
            IosHairline(startIndent=56.dp)
            IosGroupedRow("이 기기의 오류 진단",icon=Icons.Default.MonitorHeart,iconColor=Color(0xFFFF3B30),onClick={diagnostics=true})
        }
        IosSectionLabel("정보 · 라이선스")
        IosGroupedCard {
            IosGroupedRow("문서·개인정보 보관 안내",icon=Icons.Default.VerifiedUser,iconColor=Color(0xFF007AFF),onClick={privacy=true})
            IosHairline(startIndent=56.dp)
            IosGroupedRow("오픈소스·SDK 라이선스",icon=Icons.Default.Description,iconColor=Color(0xFF8E8E93),onClick={licenses=true})
            IosHairline(startIndent=56.dp)
            IosGroupedRow("정밀 오피스 엔진 고지",icon=Icons.Default.Info,iconColor=Color(0xFF636366),onClick={officeLicenses=true})
        }
        Text(
            "화면 색상은 기기의 밝게·어둡게 설정을 따릅니다. 한글은 전용 한글 엔진, Office 문서는 Android 11+ 정밀 엔진으로 오프라인 처리합니다.",
            style=MaterialTheme.typography.labelSmall,
            color=MaterialTheme.colorScheme.onSurfaceVariant,
            modifier=Modifier.padding(horizontal=10.dp,vertical=4.dp)
        )
    }
    if(privacy) {
        val context=LocalContext.current
        IosModalDialog(
            title="문서·개인정보 보관",
            onDismiss={privacy=false},
            dismissText="닫기",
            confirmText="기기 앱 설정",
            onConfirm={context.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+context.packageName)))}
        ) {
            IosGroupedCard {
                Text(
                    "문서 변환과 자필 서명은 기기에서 처리합니다. 앱이 문서나 서명을 서버로 보내는 기능은 없으며 INTERNET 권한도 요청하지 않습니다. OCR에는 번들 Google ML Kit를 사용합니다. SDK·운영체제 전체의 데이터 처리는 별도 검토 대상입니다.\n\n문서 복구본·서명·진단은 앱 내부에 보관합니다. 내부 저장소 전체를 별도 암호화하지는 않습니다. 암호화 백업을 선택한 경우에만 .dsbackup에 암호화합니다.\n\n앱 삭제나 기기 설정의 데이터 삭제는 복구본과 내 서명도 지웁니다. 중요한 자료는 먼저 파일로 저장·백업하세요. 외부에 저장·공유한 파일은 앱 데이터 삭제로 지워지지 않습니다.",
                    style=MaterialTheme.typography.bodySmall,
                    modifier=Modifier.padding(14.dp)
                )
            }
        }
    }
    if(diagnostics) {
        val context=LocalContext.current
        val text by produceState("진단 기록 확인 중") {value=withContext(Dispatchers.IO){SafeDiagnostics.text(context)}}
        IosModalDialog(title="이 기기의 오류 진단",onDismiss={diagnostics=false},dismissText="닫기") {
            IosGroupedCard {
                Text(text,style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(14.dp))
            }
        }
    }
    if(licenses) {
        val context=LocalContext.current
        val notice by produceState("읽는 중…") {
            value=withContext(Dispatchers.IO) {context.assets.list("licenses")!!.sorted().joinToString("\n\n") {name ->
                name+"\n\n"+context.assets.open("licenses/$name").bufferedReader().use {it.readText()}
            }}
        }
        IosModalDialog(title="오픈소스·SDK 라이선스",onDismiss={licenses=false},dismissText="닫기") {
            IosGroupedCard {
                Text(notice,style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(14.dp))
            }
        }
    }
    if(officeLicenses) {
        IosModalDialog(title="Collabora·LibreOffice 고지",onDismiss={officeLicenses=false},dismissText="닫기") {
            IosGroupedCard {
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text("Collabora Office 26.04.6.0 · MPL 2.0 및 구성요소별 라이선스. 수정 Java 소스와 출처는 전달 소스의 officeruntime에 포함됩니다.",style=MaterialTheme.typography.bodySmall)
                    AndroidView(factory={ctx -> android.webkit.WebView(ctx).apply {
                        this.settings.javaScriptEnabled=false;this.settings.blockNetworkLoads=true
                        webViewClient=object: android.webkit.WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: android.webkit.WebView,request: android.webkit.WebResourceRequest)=true
                        }
                        loadUrl("file:///android_asset/license.html")
                    }},modifier=Modifier.fillMaxWidth().height(340.dp),onRelease={it.destroy()})
                }
            }
        }
    }
}

private class NativeTextBinding {
    var editor: LineNumberEditText?=null
    var keyListener: android.text.method.KeyListener?=null
    var modelText: String?=null
}

@Composable
internal fun NativeTextEditor(text: String,fontSize: Float,busy: Boolean,wrap: Boolean,focused: ()->Unit,change: (String)->Unit,markdown: Boolean=false,readOnly: Boolean=true,controller: NativeEditorController?=null,showToolbar: Boolean=true,fontFamily: String="고정폭",showLineNumbers: Boolean=true,viewportKey: String?=null,dark: Boolean=false) {
    val fontContext=LocalContext.current
    val scrollPreferences=remember {fontContext.getSharedPreferences("reading-position",0)}
    val desiredFace=remember(fontFamily,fontContext) {EditorFonts.face(fontContext,fontFamily)}
    val onChange by rememberUpdatedState(change)
    val onFocused by rememberUpdatedState(focused)
    // Factory/update handles do not drive composition. Keep the immutable model reference
    // so toolbar/mode changes never copy or compare the entire document again.
    val binding=remember {NativeTextBinding()}
    val acceptsInput by rememberUpdatedState(!busy && !readOnly)
    Column(Modifier.fillMaxSize()) {
    if(markdown && !readOnly && showToolbar) MarkdownToolbar({binding.editor},!busy)
    AndroidView(factory={context -> LineNumberEditText(context).apply {
        gravity=android.view.Gravity.TOP or android.view.Gravity.START
        darkPage=dark
        setBackgroundColor(if(dark)AndroidColor.rgb(27,30,36) else AndroidColor.WHITE)
        setTextColor(if(dark)AndroidColor.rgb(231,234,240) else AndroidColor.rgb(32,38,48));setPadding(92,24,28,24)
        inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        typeface=android.graphics.Typeface.MONOSPACE;setTextIsSelectable(true);setHorizontallyScrolling(false)
        addTextChangedListener(object: TextWatcher {
            override fun beforeTextChanged(s: CharSequence?,start: Int,count: Int,after: Int) {}
            override fun onTextChanged(s: CharSequence?,start: Int,before: Int,count: Int) { if(tag!=true && acceptsInput) onChange(s.toString()) }
            override fun afterTextChanged(s: Editable?) {}
        })
        contentDescription="문서 본문"
        setOnFocusChangeListener {_,hasFocus -> if(hasFocus) onFocused()}
    }.also {binding.editor=it;it.onSelectionUpdate={a,b->if(controller?.editor===it)controller?.selectionChanged(a,b)};binding.keyListener=it.keyListener} },update={view ->
        if(view.darkPage!=dark){view.darkPage=dark;view.setBackgroundColor(if(dark)AndroidColor.rgb(27,30,36) else AndroidColor.WHITE);view.setTextColor(if(dark)AndroidColor.rgb(231,234,240) else AndroidColor.rgb(32,38,48))}
        if(view.showLineNumbers!=showLineNumbers){val x=view.scrollX;val y=view.scrollY;view.showLineNumbers=showLineNumbers;view.setPadding(if(showLineNumbers)92 else 24,24,28,24);view.scrollTo(x,y);view.invalidate()}
        if(view.typeface!=desiredFace) {val a=view.selectionStart.coerceIn(0,view.length());val b=view.selectionEnd.coerceIn(0,view.length());val x=view.scrollX;val y=view.scrollY;view.typeface=desiredFace;view.setSelection(a,b);view.scrollTo(x,y)}
        if(kotlin.math.abs(view.textSize/fontContext.resources.displayMetrics.scaledDensity-fontSize)>.01f)view.textSize=fontSize
        if(view.isEnabled==busy)view.isEnabled=!busy
        if(view.wrapLines!=wrap){view.wrapLines=wrap;view.setHorizontallyScrolling(!wrap)}

        view.documentReadOnly=readOnly
        val desiredKeyListener=if(readOnly) null else binding.keyListener
        if(view.keyListener !== desiredKeyListener) {
            val start=view.selectionStart.coerceIn(0,view.length());val end=view.selectionEnd.coerceIn(0,view.length())
            val x=view.scrollX;val y=view.scrollY
            view.keyListener=desiredKeyListener
            view.setSelection(start,end);view.scrollTo(x,y)
        }
        if(view.showSoftInputOnFocus==readOnly)view.showSoftInputOnFocus=!readOnly
        if(view.isCursorVisible==readOnly)view.isCursorVisible=!readOnly
        if(!view.isFocusable)view.isFocusable=true
        if(!view.isFocusableInTouchMode)view.isFocusableInTouchMode=true
        if(binding.modelText!==text && !android.text.TextUtils.equals(view.text,text)) {
            val start=view.selectionStart.coerceIn(0,text.length);val end=view.selectionEnd.coerceIn(0,text.length)
            val x=view.scrollX;val y=view.scrollY
            view.tag=true;view.setText(text);view.setSelection(start,end);view.tag=false;view.scrollTo(x,y)
        }
        binding.modelText=text
        if(controller?.editor!==view && viewportKey!=null) {
            val y=scrollPreferences.getInt(viewportKey+":textY",0);val x=scrollPreferences.getInt(viewportKey+":textX",0)
            view.post {view.scrollTo(x,y)}
        }
        controller?.attach(view)
    },onRelease={view->if(viewportKey!=null)scrollPreferences.edit().putInt(viewportKey+":textY",view.scrollY).putInt(viewportKey+":textX",view.scrollX).apply();controller?.detach(view)},modifier=Modifier.fillMaxWidth().weight(1f))
}
}

@Composable
internal fun SearchDialog(s: Session,vm: DocumentActions,controller: NativeEditorController?=null,readOnly: Boolean=false,close: ()->Unit) {
    var find by remember {mutableStateOf("")};var replacement by remember {mutableStateOf("")}
    var current by remember {mutableIntStateOf(-1)}
    val matches=remember(s.edits.text,find) {buildList {var from=0;if(find.isNotEmpty())while(true) {val next=s.edits.text.indexOf(find,from);if(next<0)break;add(next);from=next+find.length}}}
    fun move(backwards: Boolean) {if(matches.isNotEmpty()) {current=if(backwards)(if(current<=0)matches.lastIndex else current-1) else (current+1)%matches.size;controller?.select(matches[current],matches[current]+find.length)}}
    IosModalDialog(title=if(readOnly) "문서 검색" else "검색·바꾸기",onDismiss=close,dismissText="닫기") {
        IosGroupedCard {
            Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(find,{find=it;current=-1},label={Text("찾을 문자열")},singleLine=true,shape=RoundedCornerShape(12.dp),modifier=Modifier.fillMaxWidth())
                Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth()) {
                    Text(
                        "일치 ${matches.size}개"+if(current in matches.indices)" · ${current+1} / ${matches.size}" else "",
                        style=MaterialTheme.typography.labelMedium,
                        color=if(matches.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier=Modifier.weight(1f)
                    )
                }
                IosSegmentedBar(
                    items=listOf("이전 결과" to {move(true)},"다음 결과" to {move(false)}),
                    enabled=matches.isNotEmpty()
                )
            }
        }
        if(!readOnly) {
            IosGroupedCard {
                Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(replacement,{replacement=it},label={Text("바꿀 문자열")},singleLine=true,shape=RoundedCornerShape(12.dp),modifier=Modifier.fillMaxWidth())
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick={
                                if(current !in matches.indices)move(false)
                                if(current in matches.indices){val a=matches[current];val value=s.edits.text.replaceRange(a,a+find.length,replacement);if(controller!=null)controller.replace(value,a,a+replacement.length) else vm.text(value);current=-1}
                            },
                            enabled=find.isNotEmpty() && matches.isNotEmpty(),
                            shape=RoundedCornerShape(12.dp),
                            modifier=Modifier.weight(1f)
                        ) {Text("바꾸기")}
                        Button(
                            onClick={val value=s.edits.text.replace(find,replacement);if(controller!=null)controller.replace(value,0,0) else vm.text(value);current=-1},
                            enabled=find.isNotEmpty() && matches.isNotEmpty(),
                            shape=RoundedCornerShape(12.dp),
                            modifier=Modifier.weight(1f)
                        ) {Text("모두 바꾸기")}
                    }
                }
            }
        }
    }
}
