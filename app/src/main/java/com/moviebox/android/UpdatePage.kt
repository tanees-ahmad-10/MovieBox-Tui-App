package com.moviebox.android

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

private data class ReleaseInfo(val tag:String,val name:String,val notes:String,val apkUrl:String)
private val releaseClient = OkHttpClient.Builder().callTimeout(20,TimeUnit.SECONDS).build()

private fun fetchLatestMovieBoxRelease(): ReleaseInfo {
 val request=Request.Builder().url("https://api.github.com/repos/tanees-ahmad-10/MovieBox-Tui-App/releases/latest")
  .header("Accept","application/vnd.github+json").header("X-GitHub-Api-Version","2022-11-28").build()
 releaseClient.newCall(request).execute().use { response ->
  if(!response.isSuccessful) error("GitHub Releases returned HTTP ${response.code}")
  val root=JsonParser.parseString(response.body?.string().orEmpty()).asJsonObject
  val assets=root.getAsJsonArray("assets") ?: error("This release has no APK assets yet.")
  val apk=assets.firstOrNull { it.asJsonObject.get("name")?.asString?.endsWith(".apk",true)==true }?.asJsonObject
   ?: error("Latest release does not contain an APK. Check again after a release is published.")
  return ReleaseInfo(root.get("tag_name")?.asString.orEmpty(),root.get("name")?.asString ?: root.get("tag_name")?.asString.orEmpty(),root.get("body")?.asString.orEmpty(),apk.get("browser_download_url").asString)
 }
}

@Composable
fun UpdatePage(modifier:Modifier,context:Context) {
 var release by remember { mutableStateOf<ReleaseInfo?>(null) }
 var checking by remember { mutableStateOf(false) }
 var message by remember { mutableStateOf("Check GitHub Releases for the latest MovieBox Android build.") }
 var updateAvailable by remember { mutableStateOf(false) }
 val scope= rememberCoroutineScope()
 val currentVersion=BuildConfig.VERSION_NAME
 Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
  Icon(Icons.Default.SystemUpdate,null,tint=Color(0xFFE50914),modifier=Modifier.size(42.dp))
  Text("App Updates",style=MaterialTheme.typography.headlineMedium,color=Color.White)
  Text("Installed version: $currentVersion",color=Color.LightGray,modifier=Modifier.padding(top=8.dp))
  Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF171923)),modifier=Modifier.fillMaxWidth().padding(top=18.dp)) {
   Column(Modifier.padding(16.dp)) {
    Text("Automatic update checks",color=Color.White,style=MaterialTheme.typography.titleMedium)
    Text(message,color=Color.LightGray,modifier=Modifier.padding(top=8.dp))
    Button(onClick={
     checking=true;message="Checking GitHub Releases…"
     scope.launch {
      try {
       val latest=withContext(Dispatchers.IO){fetchLatestMovieBoxRelease()}
       release=latest
       val latestCode=latest.tag.removePrefix("v").substringBefore("-").split(".").mapNotNull{it.toIntOrNull()}
       val currentCode=currentVersion.substringBefore("-").split(".").mapNotNull{it.toIntOrNull()}
       updateAvailable=compareVersions(latestCode,currentCode)>0
       message=if(updateAvailable) "A newer version is available: ${latest.name}" else "You are using the latest published version."
      } catch(e:Exception){message=e.message ?: "Unable to check for updates."}
      finally{checking=false}
     }
    },enabled=!checking,modifier=Modifier.fillMaxWidth().padding(top=12.dp)) { Text(if(checking)"Checking…" else "Check for updates") }
   }
  }
  release?.let { latest ->
   Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF171923)),modifier=Modifier.fillMaxWidth().padding(top=14.dp)) {
    Column(Modifier.padding(16.dp)) {
     Text(latest.name,color=Color.White,style=MaterialTheme.typography.titleLarge)
     Text(latest.tag,color=Color(0xFFE50914))
     Text(if(updateAvailable)"Update available" else "Release details",color=Color.LightGray,modifier=Modifier.padding(top=8.dp))
     Text(latest.notes.ifBlank{"No release notes provided."},color=Color.LightGray,modifier=Modifier.padding(top=8.dp))
     if(updateAvailable) Button(onClick={
      val request=DownloadManager.Request(Uri.parse(latest.apkUrl))
       .setTitle("MovieBox update ${latest.tag}").setDescription("Downloading APK update")
       .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
       .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,"MovieBox-${latest.tag}.apk")
       .setAllowedOverMetered(true).setAllowedOverRoaming(false)
      (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
      message="APK download started. Open the completed download notification to install; Android will ask for installation approval."
     },modifier=Modifier.fillMaxWidth().padding(top=12.dp)){Text("Download update APK")}
    }
   }
  }
  Text("Android requires user approval to install APK updates. MovieBox will never silently install an update.",color=Color.LightGray,style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(top=18.dp))
 }
}
private fun compareVersions(a:List<Int>,b:List<Int>):Int {
 for(i in 0 until maxOf(a.size,b.size)){val x=a.getOrElse(i){0};val y=b.getOrElse(i){0};if(x!=y)return x.compareTo(y)}
 return 0
}
