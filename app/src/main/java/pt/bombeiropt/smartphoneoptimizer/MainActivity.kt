package pt.bombeiropt.smartphoneoptimizer

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryFull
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
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
  Text("SMART PHONE",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
  Text("Optimizer",style=MaterialTheme.typography.headlineLarge)
  Text("Estado do dispositivo",style=MaterialTheme.typography.bodyMedium,color=Color.LightGray)
  MetricCard(Icons.Default.Memory,"Memória RAM",stats.ramFree+" disponível",stats.ramPercent.toString()+"% em utilização","Total: "+stats.ramTotal)
  MetricCard(Icons.Default.Storage,"Armazenamento",stats.storageFree+" livres","Espaço interno disponível","Total: "+stats.storageTotal)
  MetricCard(Icons.Default.BatteryFull,"Bateria",stats.battery,"Nível atual da bateria","")
  Button(onClick={stats=readStats(context)},modifier=Modifier.fillMaxWidth()) {
   Icon(Icons.Default.Refresh,contentDescription=null); Spacer(Modifier.width(8.dp)); Text("Atualizar informações")
  }
  Text("Ferramentas do sistema",style=MaterialTheme.typography.titleLarge)
  Text("O Android protege as aplicações e a memória. Estas opções abrem as definições oficiais para poderes gerir o dispositivo em segurança.",style=MaterialTheme.typography.bodySmall,color=Color.LightGray)
  Button(onClick={openSettings(context,Settings.ACTION_INTERNAL_STORAGE_SETTINGS)},modifier=Modifier.fillMaxWidth()){Text("Gerir armazenamento")}
  Button(onClick={openSettings(context,Settings.ACTION_BATTERY_SAVER_SETTINGS)},modifier=Modifier.fillMaxWidth()){Text("Definições da bateria")}
  Button(onClick={openSettings(context,Settings.ACTION_SETTINGS)},modifier=Modifier.fillMaxWidth()){Text("Definições gerais")}
  Text("Versão 1.0 • Sem anúncios • Sem root",style=MaterialTheme.typography.labelSmall,color=Color.Gray)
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
