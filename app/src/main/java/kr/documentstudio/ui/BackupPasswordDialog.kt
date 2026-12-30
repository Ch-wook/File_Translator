package kr.documentstudio.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun BackupPasswordDialog(create: Boolean,busy: Boolean,error: String?=null,onConfirm: (CharArray)->Unit,onDismiss: ()->Unit) {
    var password by remember {mutableStateOf("")};var repeat by remember {mutableStateOf("")}
    fun clear() {password="";repeat=""}
    val valid=if(create) password.length in 8..256 && password==repeat else password.isNotEmpty()
    IosModalDialog(
        title=if(create) "암호화 백업" else "백업 암호 입력",
        onDismiss={clear();onDismiss()},
        dismissText="취소",
        dismissEnabled=!busy,
        confirmText=if(create) "백업 파일 선택" else "복구",
        confirmEnabled=valid && !busy,
        onConfirm={val value=password.toCharArray();clear();onConfirm(value)}
    ) {
        Text(
            if(create) "문서·필기·복구 자료를 암호화합니다. 암호는 저장하지 않으며 잊으면 복구할 수 없습니다. 암호화 백업은 최대 32 MiB입니다."
            else "암호를 입력하면 무결성을 확인한 뒤 새 복구 문서로 가져옵니다.",
            style=MaterialTheme.typography.bodySmall,
            color=MaterialTheme.colorScheme.onSurfaceVariant,
            modifier=Modifier.padding(horizontal=4.dp)
        )
        IosGroupedCard {
            Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(password,{password=it.take(256)},label={Text("백업 암호")},singleLine=true,enabled=!busy,shape=RoundedCornerShape(12.dp),visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),modifier=Modifier.fillMaxWidth())
                if(create) OutlinedTextField(repeat,{repeat=it.take(256)},label={Text("암호 다시 입력")},singleLine=true,enabled=!busy,shape=RoundedCornerShape(12.dp),visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),isError=repeat.isNotEmpty() && password!=repeat,modifier=Modifier.fillMaxWidth())
                error?.let {Text(it,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error)}
                if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
    }
}
