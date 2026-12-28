package com.moviebox.android

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import com.moviebox.android.data.MovieBoxApi
import kotlinx.coroutines.launch

private val MbBg = Color(0xFF090A0F)
private val MbPanel = Color(0xFF171923)
private val MbMuted = Color(0xFF9A9CAA)
private val MbRed = Color(0xFFE50914)

private enum class MbTab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    HOME("Home", Icons.Default.Home), SEARCH("Search", Icons.Default.Search),
    DISCOVER("Discover", Icons.Default.Explore), LIST("My List", Icons.Default.Bookmark),
    PROFILE("Profile", Icons.Default.Person)
}
private enum class MbPage(val title: String) {
    HOME("Home"), SEARCH("Search"), RESULTS("Search Results"), MOVIE("Movie Details"),
    SERIES("TV Series"), EPISODES("Season & Episodes"), PLAYER("Video Player"),
    WATCHLIST("Watchlist"), HISTORY("Watch History"), DOWNLOADS("Downloads"),
    GENRES("Categories & Genres"), TRENDING("Trending"), PROFILE("Profile"),
    SETTINGS("Settings"), UPDATES("App Updates"), ABOUT("About MovieBox"),
    ONBOARDING("Welcome to MovieBox"), SPLASH("MovieBox")
}
private data class DemoTitle(val name:String,val year:String,val kind:String,val image:String,val synopsis:String)

private val demoTitles = listOf(
 DemoTitle("Dune: Part Two","2024","MOVIE","https://image.tmdb.org/t/p/w500/1pdfLvkbY9ohJlCjQH2CZjjYVvJ.jpg","Paul Atreides unites with Chani and the Fremen."),
 DemoTitle("The Batman","2022","MOVIE","https://image.tmdb.org/t/p/w500/74xTEgt7R36Fpooo50r9T25onhq.jpg","A detective uncovers corruption in Gotham."),
 DemoTitle("Interstellar","2014","MOVIE","https://image.tmdb.org/t/p/w500/gEU2QniE6E77NI6lCU6M0sY3T9I.jpg","A journey beyond our galaxy."),
 DemoTitle("Breaking Bad","2008","SERIES","https://image.tmdb.org/t/p/w500/ggFHVNu6YYI5L9pCfOacjizRGt.jpg","A chemistry teacher enters the world of crime."),
 DemoTitle("The Last of Us","2023","SERIES","https://image.tmdb.org/t/p/w500/uKvVjHNqB5VmOrTrGqxfSWEoD4.jpg","A dangerous journey across a changed world.")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovieBoxShell(api: MovieBoxApi) {
 var page by remember { mutableStateOf(MbPage.HOME) }
 var tab by remember { mutableStateOf(MbTab.HOME) }
 var selected by remember { mutableStateOf(demoTitles.first()) }
 var search by remember { mutableStateOf("") }
 var showLegacy by remember { mutableStateOf(false) }
 val context = androidx.compose.ui.platform.LocalContext.current
 if (showLegacy) {
   Column(Modifier.fillMaxSize().background(MbBg)) {
     Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment=Alignment.CenterVertically) {
       IconButton(onClick={showLegacy=false}) { Icon(Icons.Default.ArrowBack,null,tint=Color.White) }
       Text("MovieBox Search & Playback",color=Color.White,fontWeight=FontWeight.Bold)
     }
     MovieBoxApp(api)
   }
   return
 }
 MaterialTheme(colorScheme=darkColorScheme(primary=MbRed, secondary=Color.White, background=MbBg, surface=MbPanel)) {
  Scaffold(containerColor=MbBg, topBar={
   TopAppBar(title={
    Row(verticalAlignment=Alignment.CenterVertically) {
     Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(MbRed),contentAlignment=Alignment.Center){Text("M",color=Color.White,fontWeight=FontWeight.Black)}
     Spacer(Modifier.width(9.dp)); Text("MOVIEBOX",fontWeight=FontWeight.Black,color=Color.White)
    }
   }, actions={ if(page!=MbPage.HOME) IconButton(onClick={page=MbPage.HOME;tab=MbTab.HOME}){Icon(Icons.Default.Home,null,tint=Color.White)} },
    colors=TopAppBarDefaults.topAppBarColors(containerColor=MbBg))
  }, bottomBar={
   if(page !in listOf(MbPage.PLAYER,MbPage.SPLASH,MbPage.ONBOARDING)) NavigationBar(containerColor=Color(0xFF11131B)) {
    MbTab.entries.forEach { item -> NavigationBarItem(selected=tab==item,onClick={
     tab=item; page=when(item){MbTab.HOME->MbPage.HOME;MbTab.SEARCH->MbPage.SEARCH;MbTab.DISCOVER->MbPage.TRENDING;MbTab.LIST->MbPage.WATCHLIST;MbTab.PROFILE->MbPage.PROFILE}
    },icon={Icon(item.icon,null)},label={Text(item.label)},colors=NavigationBarItemDefaults.colors(selectedIconColor=MbRed,selectedTextColor=Color.White,unselectedIconColor=MbMuted,unselectedTextColor=MbMuted,indicatorColor=Color(0xFF302027))) }
   }
  }) { padding ->
   when(page) {
    MbPage.HOME -> HomePage(Modifier.padding(padding),onOpen={selected=it;page=if(it.kind=="SERIES") MbPage.SERIES else MbPage.MOVIE},onSearch={page=MbPage.SEARCH;tab=MbTab.SEARCH},onTrending={page=MbPage.TRENDING})
    MbPage.SEARCH -> Column(Modifier.fillMaxSize().padding(padding).padding(18.dp)) {
      Text("Find your next favourite",color=Color.White,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
      OutlinedTextField(search,{search=it},Modifier.fillMaxWidth().padding(top=14.dp),placeholder={Text("Search movies and series")},singleLine=true)
      Button(onClick={showLegacy=true},Modifier.fillMaxWidth().padding(top=12.dp)){Icon(Icons.Default.Search,null);Text(" Search MovieBox catalogue")}
      Text("Popular searches",color=MbMuted,modifier=Modifier.padding(top=20.dp))
      demoTitles.forEach { Text(it.name,color=Color.White,modifier=Modifier.fillMaxWidth().clickable{selected=it;page=MbPage.MOVIE}.padding(vertical=10.dp)) }
    }
    MbPage.RESULTS -> TitleList(Modifier.padding(padding),demoTitles,onOpen={selected=it;page=MbPage.MOVIE})
    MbPage.MOVIE, MbPage.SERIES -> DetailPage(Modifier.padding(padding),selected,onPlay={showLegacy=true},onEpisodes={page=MbPage.EPISODES},onSave={page=MbPage.WATCHLIST})
    MbPage.EPISODES -> SimpleListPage(Modifier.padding(padding),"Season 1",listOf("Episode 1 · Pilot","Episode 2 · The Beginning","Episode 3 · The Journey"),onItem={page=MbPage.PLAYER})
    MbPage.PLAYER -> SimpleListPage(Modifier.padding(padding),"Player preview",listOf("Open real MovieBox playback flow"),onItem={showLegacy=true})
    MbPage.WATCHLIST -> TitleList(Modifier.padding(padding),demoTitles.take(3),onOpen={selected=it;page=MbPage.MOVIE})
    MbPage.HISTORY -> SimpleListPage(Modifier.padding(padding),"Continue watching",listOf("Interstellar · 42 min left","Breaking Bad · S1 E2"),onItem={selected=demoTitles[2];page=MbPage.MOVIE})
    MbPage.DOWNLOADS -> SimpleListPage(Modifier.padding(padding),"Downloads",listOf("No active downloads","Downloads will appear here"),onItem={})
    MbPage.GENRES -> SimpleListPage(Modifier.padding(padding),"Browse genres",listOf("Action","Adventure","Comedy","Crime","Drama","Fantasy","Horror","Sci-Fi","Thriller","Documentary"),onItem={page=MbPage.TRENDING})
    MbPage.TRENDING -> TitleList(Modifier.padding(padding),demoTitles,onOpen={selected=it;page=MbPage.MOVIE})
    MbPage.PROFILE -> SimpleListPage(Modifier.padding(padding),"Your MovieBox",listOf("Watch history","Downloads","Settings","App Updates","About MovieBox"),onItem={label->page=when(label){ "Watch history"->MbPage.HISTORY;"Downloads"->MbPage.DOWNLOADS;"Settings"->MbPage.SETTINGS;"App Updates"->MbPage.UPDATES;else->MbPage.ABOUT}})
    MbPage.SETTINGS -> SimpleListPage(Modifier.padding(padding),"Settings",listOf("Playback preferences","Subtitle preferences","Appearance · Dark","Language","Check for updates","About MovieBox"),onItem={page=if(it.contains("update"))MbPage.UPDATES else MbPage.ABOUT})
    MbPage.UPDATES -> UpdatePage(Modifier.padding(padding),context)
    MbPage.ABOUT -> SimpleListPage(Modifier.padding(padding),"About MovieBox",listOf("MovieBox Android","Native Kotlin + Jetpack Compose","Powered by MovieBox-TUI integration","Open-source project"),onItem={})
    MbPage.ONBOARDING -> SimpleListPage(Modifier.padding(padding),"Welcome to MovieBox",listOf("Discover movies","Watch series","Build your watchlist"),onItem={page=MbPage.HOME})
    MbPage.SPLASH -> Box(Modifier.fillMaxSize().padding(padding),contentAlignment=Alignment.Center){Text("MOVIEBOX",color=MbRed,style=MaterialTheme.typography.displayMedium,fontWeight=FontWeight.Black)}
   }
  }
 }
}

@Composable private fun HomePage(modifier:Modifier,onOpen:(DemoTitle)->Unit,onSearch:()->Unit,onTrending:()->Unit) {
 LazyColumn(modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=24.dp)) {
  item {
   Box(Modifier.fillMaxWidth().height(330.dp)) {
    AsyncImage(demoTitles[0].image,null,Modifier.fillMaxSize(),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent,MbBg.copy(alpha=.98f)))))
    Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
     Text("MOVIEBOX ORIGINALS",color=MbRed,fontWeight=FontWeight.Bold)
     Text("DUNE: PART TWO",color=Color.White,style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Black)
     Text("The saga continues",color=Color.LightGray)
     Row(Modifier.padding(top=12.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
      Button(onClick={onOpen(demoTitles[0])}){Icon(Icons.Default.PlayArrow,null);Text(" Watch now")}
      OutlinedButton(onClick=onSearch){Icon(Icons.Default.Search,null);Text(" Search")}
     }
    }
   }
  }
  item { Row(Modifier.fillMaxWidth().padding(horizontal=18.dp, vertical=16.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text("Trending now",color=Color.White,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text("See all",color=MbRed,modifier=Modifier.clickable{onTrending()})} }
  item { PosterRow(demoTitles,onOpen) }
  item { Text("Popular series",color=Color.White,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,modifier=Modifier.padding(18.dp)) }
  item { PosterRow(demoTitles.filter{it.kind=="SERIES"},onOpen) }
  item { Text("Recommended for you",color=Color.White,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,modifier=Modifier.padding(18.dp)) }
  item { PosterRow(demoTitles.reversed(),onOpen) }
 }
}
@Composable private fun PosterRow(data:List<DemoTitle>,onOpen:(DemoTitle)->Unit) {
 androidx.compose.foundation.lazy.LazyRow(contentPadding=PaddingValues(horizontal=16.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
  items(data){ item -> Column(Modifier.width(132.dp).clickable{onOpen(item)}) {
   AsyncImage(item.image,null,Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(12.dp)),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
   Text(item.name,color=Color.White,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.padding(top=7.dp))
   Text(item.year+" · "+item.kind,color=MbMuted,style=MaterialTheme.typography.labelSmall)
  } }
 }
}
@Composable private fun TitleList(modifier:Modifier,data:List<DemoTitle>,onOpen:(DemoTitle)->Unit) {
 LazyColumn(modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
  items(data){ item -> Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MbPanel).clickable{onOpen(item)}.padding(10.dp),verticalAlignment=Alignment.CenterVertically) {
   AsyncImage(item.image,null,Modifier.size(88.dp,120.dp).clip(RoundedCornerShape(10.dp)),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
   Column(Modifier.weight(1f).padding(12.dp)){Text(item.name,color=Color.White,fontWeight=FontWeight.Bold);Text(item.year+" · "+item.kind,color=MbMuted);Text(item.synopsis,color=MbMuted,maxLines=2,overflow=TextOverflow.Ellipsis)}
   Icon(Icons.Default.ChevronRight,null,tint=MbRed)
  } }
 }
}
@Composable private fun DetailPage(modifier:Modifier,item:DemoTitle,onPlay:()->Unit,onEpisodes:()->Unit,onSave:()->Unit) {
 LazyColumn(modifier.fillMaxSize()) {
  item { AsyncImage(item.image,null,Modifier.fillMaxWidth().height(310.dp),contentScale=androidx.compose.ui.layout.ContentScale.Crop) }
  item { Column(Modifier.padding(20.dp)) {
   Text(item.kind,color=MbRed,fontWeight=FontWeight.Bold);Text(item.name,color=Color.White,style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Black)
   Text(item.year+" · HD · MovieBox",color=MbMuted,modifier=Modifier.padding(top=5.dp))
   Text(item.synopsis,color=Color.LightGray,modifier=Modifier.padding(top=16.dp))
   Button(onClick=onPlay,Modifier.fillMaxWidth().padding(top=18.dp)){Icon(Icons.Default.PlayArrow,null);Text(" Play")}
   OutlinedButton(onClick=onSave,Modifier.fillMaxWidth()){Icon(Icons.Default.BookmarkAdd,null);Text(" Add to My List")}
   if(item.kind=="SERIES") OutlinedButton(onClick=onEpisodes,Modifier.fillMaxWidth()){Text(" Seasons & Episodes")}
  } }
 }
}
@Composable private fun SimpleListPage(modifier:Modifier,title:String,rows:List<String>,onItem:(String)->Unit) {
 Column(modifier.fillMaxSize().padding(18.dp)) { Text(title,color=Color.White,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold,modifier=Modifier.padding(bottom=14.dp))
  rows.forEach { row -> Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MbPanel).clickable{onItem(row)}.padding(17.dp),verticalAlignment=Alignment.CenterVertically){Text(row,color=Color.White,modifier=Modifier.weight(1f));Icon(Icons.Default.ChevronRight,null,tint=MbRed)};Spacer(Modifier.height(9.dp)) }
 }
}
