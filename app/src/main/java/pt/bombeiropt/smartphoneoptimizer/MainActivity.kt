package pt.bombeiropt.smartphoneoptimizer

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  setContent {
   MaterialTheme(colorScheme=darkColorScheme(primary=Color(0xFF69D5FF),secondary=Color(0xFF80CBC4),background=Color(0xFF0B1118),surface=Color(0xFF17232F))) {
    Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) { Dashboard(this) }
   }
  }
 }
}
private data class DeviceStats(val ramFree:String,val ramTotal:String,val ramPercent:Int,val storageFree:String,val storageTotal:String,val battery:String)
private fun formatBytes(bytes:Long):String = String.format(Locale.getDefault(),"%.1f GB",bytes/(1024.0*1024.0*1024.0))
private fun readStats(context:Context):DeviceStats {
 val manager=context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
 val memory=ActivityManager.MemoryInfo()
 manager.getMemoryInfo(memory)
 val totalRam=memory.totalMem.coerceAtLeast(1L)
 val usedPercent=(((totalRam-memory.availMem).toDouble()/totalRam)*100).toInt().coerceIn(0,100)
 val stat=StatFs(Environment.getDataDirectory().path)
 val batteryIntent=context.registerReceiver(null,IntentFilter(Intent.ACTION_BATTERY_CHANGED))
 val level=batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL,-1) ?: -1
 val scale=batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE,100) ?: 100
 val batteryPercent=if(level>=0 && scale>0) level*100/scale else -1
 return DeviceStats(formatBytes(memory.availMem),formatBytes(totalRam),usedPercent,formatBytes(stat.availableBytes),formatBytes(stat.totalBytes),if(batteryPercent>=0) batteryPercent.toString()+"%" else "Indisponível")
}
@Composable
private fun Dashboard(context:Context) {
 var stats by remember { mutableStateOf(readStats(context)) }
 val prefs=context.getSharedPreferences("optimizer",Context.MODE_PRIVATE)
 var cardUri by remember { mutableStateOf(prefs.getString("sd_tree_uri",null)) }
 var message by remember { mutableStateOf("Seleciona o cartão SD para começar a guardar cópias.") }
 var busy by remember { mutableStateOf(false) }
 val scope= rememberCoroutineScope()
 val folderPicker= rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
  if(uri!=null) {
   val flags=Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
   try { context.contentResolver.takePersistableUriPermission(uri,flags) } catch (_:Exception) {}
   cardUri=uri.toString()
   prefs.edit().putString("sd_tree_uri",cardUri).apply()
   message="Cartão/pasta selecionado. Já podes copiar ficheiros."
  }
 }
 val filesPicker= rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
  val target=cardUri?.let { Uri.parse(it) }
  if(uris.isNotEmpty() && target!=null) {
   busy=true
   message="A copiar ficheiros…"
   scope.launch {
    val result=withContext(Dispatchers.IO) { copyFilesToCard(context,target,uris) }
    message=result
    busy=false
   }
  } else if(uris.isNotEmpty()) message="Seleciona primeiro o cartão SD."
 }
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
  Text("SMART PHONE",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
  Text("Optimizer",style=MaterialTheme.typography.headlineLarge)
  Text("Estado do dispositivo",style=MaterialTheme.typography.bodyMedium,color=Color.LightGray)
  MetricCard(Icons.Default.Memory,"Memória RAM",stats.ramFree+" disponível",stats.ramPercent.toString()+"% em utilização","Total: "+stats.ramTotal)
  MetricCard(Icons.Default.Storage,"Armazenamento interno",stats.storageFree+" livres","Espaço interno disponível","Total: "+stats.storageTotal)
  MetricCard(Icons.Default.BatteryFull,"Bateria",stats.battery,"Nível atual da bateria","")
  Button(onClick={stats=readStats(context)},modifier=Modifier.fillMaxWidth()) {
   Icon(Icons.Default.Refresh,contentDescription=null); Spacer(Modifier.width(8.dp)); Text("Atualizar informações")
  }
  HorizontalDivider(color=Color(0xFF334455))
  Text("Cartão SD e salvaguarda",style=MaterialTheme.typography.titleLarge)
  Text("Usa o cartão de 256 GB para guardar cópias de fotografias, vídeos e documentos. Os ficheiros originais não são apagados.",style=MaterialTheme.typography.bodySmall,color=Color.LightGray)
  Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=Color(0xFF17232F))) {
   Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
    Row(verticalAlignment=Alignment.CenterVertically) {
     Icon(Icons.Default.Folder,contentDescription=null,tint=MaterialTheme.colorScheme.primary)
     Spacer(Modifier.width(10.dp))
     Text(if(cardUri==null) "Cartão SD não selecionado" else "Local de salvaguarda configurado",style=MaterialTheme.typography.titleMedium)
    }
    Button(onClick={folderPicker.launch(null)},modifier=Modifier.fillMaxWidth(),enabled=!busy) { Text("Selecionar cartão SD") }
    Button(onClick={if(cardUri==null) message="Seleciona primeiro o cartão SD." else filesPicker.launch(arrayOf("*/*"))},modifier=Modifier.fillMaxWidth(),enabled=!busy) { Text("Escolher fotos, vídeos e documentos") }
    if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    Text(message,style=MaterialTheme.typography.bodySmall,color=Color.LightGray)
   }
  }
  Text("Nota: a escolha do cartão é autorizada pelo Android. Para novas fotografias, ativa também 'Guardar no cartão SD' nas definições da aplicação Câmara, se essa opção existir.",style=MaterialTheme.typography.bodySmall,color=Color.LightGray)
  Text("Ferramentas do sistema",style=MaterialTheme.typography.titleLarge)
  Text("O Android protege as aplicações e a memória. Estas opções abrem as definições oficiais para gerir o dispositivo em segurança.",style=MaterialTheme.typography.bodySmall,color=Color.LightGray)
  Button(onClick={openSettings(context,Settings.ACTION_INTERNAL_STORAGE_SETTINGS)},modifier=Modifier.fillMaxWidth()){Text("Gerir armazenamento")}
  Button(onClick={openSettings(context,Settings.ACTION_BATTERY_SAVER_SETTINGS)},modifier=Modifier.fillMaxWidth()){Text("Definições da bateria")}
  Button(onClick={openSettings(context,Settings.ACTION_SETTINGS)},modifier=Modifier.fillMaxWidth()){Text("Definições gerais")}
  Text("Versão 1.1 • Sem anúncios • Sem root",style=MaterialTheme.typography.labelSmall,color=Color.Gray)
 }
}
private fun copyFilesToCard(context:Context,treeUri:Uri,uris:List<Uri>):String {
 return try {
  val rootId=DocumentsContract.getTreeDocumentId(treeUri)
  val root=DocumentsContract.buildDocumentUriUsingTree(treeUri,rootId)
  var copied=0
  var failed=0
  for(source in uris) {
   try {
    val name= context.contentResolver.query(source,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use { cursor ->
     if(cursor.moveToFirst()) cursor.getString(0) else null
    } ?: "ficheiro_${System.currentTimeMillis()}"
    val mime=context.contentResolver.getType(source) ?: "application/octet-stream"
    val safeName="${System.currentTimeMillis()}_${name.replace('/','_')}"
    val destination=DocumentsContract.createDocument(context.contentResolver,root,mime,safeName)
    if(destination!=null) {
     context.contentResolver.openInputStream(source).use { input ->
      context.contentResolver.openOutputStream(destination,"w").use { output ->
       if(input!=null && output!=null) input.copyTo(output) else throw IllegalStateException("Não foi possível abrir o ficheiro")
      }
     }
     copied++
    } else failed++
   } catch (_:Exception) { failed++ }
  }
  "Cópia terminada: $copied ficheiro(s) copiado(s); $failed com erro. Confirma os ficheiros no cartão antes de apagar originais."
 } catch (_:Exception) {
  "Não foi possível escrever no cartão. Volta a selecionar o cartão SD e confirma as permissões."
 }
}
private fun openSettings(context:Context,action:String) {
 try { context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
 catch(_:Exception) { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
@Composable
private fun MetricCard(icon:ImageVector,title:String,main:String,detail:String,footer:String) {
 Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=Color(0xFF17232F))) {
  Row(Modifier.fillMaxWidth().padding(18.dp),verticalAlignment=Alignment.CenterVertically) {
   Icon(icon,contentDescription=null,tint=MaterialTheme.colorScheme.primary)
   Column(Modifier.padding(start=14.dp),verticalArrangement=Arrangement.spacedBy(3.dp)) {
    Text(title,style=MaterialTheme.typography.titleMedium)
    Text(main,style=MaterialTheme.typography.headlineSmall,color=MaterialTheme.colorScheme.primary)
    Text(detail,style=MaterialTheme.typography.bodySmall,color=Color.LightGray)
    if(footer.isNotBlank()) Text(footer,style=MaterialTheme.typography.labelSmall,color=Color.Gray)
   }
  }
 }
}
