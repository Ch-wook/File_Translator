package kr.documentstudio.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Hairline 0.5dp divider matching Apple iOS grouped list separators. */
@Composable
fun IosHairline(modifier: Modifier=Modifier,startIndent: Dp=0.dp) {
    HorizontalDivider(
        modifier=modifier.padding(start=startIndent),
        thickness=0.5.dp,
        color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.85f)
    )
}

/** Uppercase/muted section label above an Apple iOS Inset Grouped card. */
@Composable
fun IosSectionLabel(text: String,modifier: Modifier=Modifier) {
    Text(
        text=text,
        style=MaterialTheme.typography.labelSmall,
        fontWeight=FontWeight.SemiBold,
        color=MaterialTheme.colorScheme.onSurfaceVariant,
        modifier=modifier.padding(start=14.dp,top=6.dp,bottom=6.dp)
    )
}

/** Borderless elevated iOS Inset Grouped white/charcoal card container. */
@Composable
fun IosGroupedCard(modifier: Modifier=Modifier,content: @Composable ColumnScope.()->Unit) {
    Surface(
        modifier=modifier.fillMaxWidth(),
        shape=RoundedCornerShape(16.dp),
        color=MaterialTheme.colorScheme.surface,
        tonalElevation=0.dp,
        shadowElevation=0.dp
    ) {
        Column(Modifier.fillMaxWidth(),content=content)
    }
}

/** Colored squircle icon badge used inside Apple iPhone Settings & grouped rows. */
@Composable
fun IosIconSquare(icon: ImageVector,color: Color,modifier: Modifier=Modifier,size: Dp=30.dp) {
    Box(
        modifier=modifier.size(size).clip(RoundedCornerShape(8.dp))
            .background(Brush.linearGradient(listOf(color.copy(alpha=.85f),color))),
        contentAlignment=Alignment.Center
    ) {
        Icon(icon,null,tint=Color.White,modifier=Modifier.size(size*.62f))
    }
}

/** Standard iOS grouped list row with optional icon badge, subtitle, and disclosure chevron. */
@Composable
fun IosGroupedRow(
    title: String,
    subtitle: String?=null,
    icon: ImageVector?=null,
    iconColor: Color=MaterialTheme.colorScheme.primary,
    trailingText: String?=null,
    showChevron: Boolean=true,
    enabled: Boolean=true,
    destructive: Boolean=false,
    onClick: ()->Unit
) {
    Row(
        modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)
            .clickable(enabled=enabled,onClick=onClick)
            .padding(horizontal=14.dp,vertical=10.dp),
        verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(12.dp)
    ) {
        if(icon!=null) IosIconSquare(icon,if(destructive) MaterialTheme.colorScheme.error else iconColor)
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style=MaterialTheme.typography.bodyMedium,
                fontWeight=FontWeight.Medium,
                color=when {
                    !enabled->MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.5f)
                    destructive->MaterialTheme.colorScheme.error
                    else->MaterialTheme.colorScheme.onSurface
                },
                maxLines=2,
                overflow=TextOverflow.Ellipsis
            )
            if(subtitle!=null) {
                Text(
                    subtitle,
                    style=MaterialTheme.typography.bodySmall,
                    color=MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines=2,
                    overflow=TextOverflow.Ellipsis,
                    modifier=Modifier.padding(top=1.dp)
                )
            }
        }
        if(trailingText!=null) {
            Text(trailingText,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1)
        }
        if(showChevron) {
            Icon(Icons.Default.ChevronRight,null,Modifier.size(18.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.6f))
        }
    }
}

/** Authentic Apple iPhone rounded pill search bar. */
@Composable
fun IosSearchBar(
    value: String,
    onValueChange: (String)->Unit,
    placeholder: String,
    modifier: Modifier=Modifier
) {
    Surface(
        modifier=modifier.fillMaxWidth().heightIn(min=44.dp),
        shape=RoundedCornerShape(12.dp),
        color=MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp),
            verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.Search,null,Modifier.size(19.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
            Box(Modifier.weight(1f),contentAlignment=Alignment.CenterStart) {
                if(value.isEmpty()) {
                    Text(placeholder,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                BasicTextField(
                    value=value,
                    onValueChange=onValueChange,
                    singleLine=true,
                    textStyle=MaterialTheme.typography.bodyMedium.copy(color=MaterialTheme.colorScheme.onSurface),
                    cursorBrush=SolidColor(MaterialTheme.colorScheme.primary),
                    modifier=Modifier.fillMaxWidth()
                )
            }
            if(value.isNotEmpty()) {
                IconButton(onClick={onValueChange("")},modifier=Modifier.size(28.dp)) {
                    Box(Modifier.size(18.dp).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.35f),CircleShape),contentAlignment=Alignment.Center) {
                        Icon(Icons.Default.Clear,"검색어 지우기",Modifier.size(12.dp),tint=MaterialTheme.colorScheme.surface)
                    }
                }
            }
        }
    }
}

/** Apple iOS-styled modal dialog with grouped background, crisp header bar, and scrollable body. */
@Composable
fun IosModalDialog(
    title: String,
    onDismiss: ()->Unit,
    dismissText: String="닫기",
    dismissEnabled: Boolean=true,
    confirmText: String?=null,
    confirmEnabled: Boolean=true,
    onConfirm: (()->Unit)?=null,
    scrollable: Boolean=true,
    content: @Composable ColumnScope.()->Unit
) {
    Dialog(onDismissRequest={if(dismissEnabled) onDismiss()},properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(
            modifier=Modifier.fillMaxWidth(0.93f).widthIn(max=520.dp).heightIn(max=680.dp),
            shape=RoundedCornerShape(22.dp),
            color=MaterialTheme.colorScheme.background,
            shadowElevation=14.dp
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal=10.dp,vertical=8.dp),
                    verticalAlignment=Alignment.CenterVertically
                ) {
                    if(confirmText!=null && onConfirm!=null) {
                        TextButton(onClick=onDismiss,enabled=dismissEnabled,contentPadding=PaddingValues(horizontal=10.dp)) {
                            Text(dismissText,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            title,
                            style=MaterialTheme.typography.titleMedium,
                            fontWeight=FontWeight.SemiBold,
                            maxLines=1,
                            overflow=TextOverflow.Ellipsis,
                            modifier=Modifier.weight(1f).padding(horizontal=4.dp)
                        )
                        TextButton(onClick=onConfirm,enabled=confirmEnabled,contentPadding=PaddingValues(horizontal=10.dp)) {
                            Text(confirmText,style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.SemiBold,color=if(confirmEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.4f))
                        }
                    } else {
                        Text(
                            title,
                            style=MaterialTheme.typography.titleMedium,
                            fontWeight=FontWeight.SemiBold,
                            maxLines=1,
                            overflow=TextOverflow.Ellipsis,
                            modifier=Modifier.weight(1f).padding(start=8.dp)
                        )
                        TextButton(onClick=onDismiss,enabled=dismissEnabled,contentPadding=PaddingValues(horizontal=10.dp)) {
                            Text(dismissText,style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                IosHairline()
                val bodyModifier=if(scrollable) Modifier.fillMaxWidth().weight(1f,fill=false).verticalScroll(rememberScrollState()).padding(14.dp)
                    else Modifier.fillMaxWidth().weight(1f,fill=false).padding(14.dp)
                Column(bodyModifier,verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
            }
        }
    }
}
