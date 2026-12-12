package com.fady.fitness

import android.os.Bundle
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.BitmapFactory
import java.io.File
import com.fady.fitness.shared.*
import com.fady.fitness.desktop.*

class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);window.statusBarColor=android.graphics.Color.rgb(4,9,24);window.navigationBarColor=android.graphics.Color.rgb(4,9,24);initStorage(applicationContext);setContent{FitnessApp()}}
}

@Composable fun FitnessApp(){
 val context=LocalContext.current
 var profiles by remember{mutableStateOf(loadProfiles())}
 var selectedId by remember{mutableStateOf<String?>(null)}
 val profile=profiles.firstOrNull{it.id==selectedId}
 var logs by remember{mutableStateOf(loadLogs())}
 var customs by remember{mutableStateOf(loadCustomExercises())}
 var tab by remember{mutableIntStateOf(0)}
 val ui=remember(profile?.id){profile?.let{UiState(it)}}
 var showAdd by remember{mutableStateOf(false)}
 val photoPicker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->
  if(uri!=null&&profile!=null){runCatching{val f=File(context.filesDir,"fitness-tracker/profile-${System.currentTimeMillis()}.jpg");context.contentResolver.openInputStream(uri)?.use{input->f.outputStream().use{input.copyTo(it)}};val updated=profile.copy(photos=listOf(f.absolutePath));profiles=profiles.map{if(it.id==updated.id)updated else it};saveProfiles(profiles)}}
 }
 val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()){bitmap->
  if(bitmap!=null&&profile!=null){runCatching{val f=File(context.filesDir,"fitness-tracker/profile-${System.currentTimeMillis()}.jpg");f.outputStream().use{bitmap.compress(Bitmap.CompressFormat.JPEG,92,it)};val updated=profile.copy(photos=listOf(f.absolutePath));profiles=profiles.map{if(it.id==updated.id)updated else it};saveProfiles(profiles)}}
 }
 MaterialTheme(colorScheme=darkColorScheme(primary=AccentBlue,secondary=AccentCyan,background=Midnight,surface=NavySurface,onPrimary=Color.White,onSecondary=Color(0xFF06111D),onBackground=InkWhite,onSurface=InkWhite)){
  BoxWithConstraints(Modifier.fillMaxSize().background(Midnight).windowInsetsPadding(WindowInsets.safeDrawing)){
   val compactLayout = maxWidth < 700.dp || maxHeight > maxWidth
   AmbientBackground()
   if(profile==null){
    HomeProfiles(profiles,onSelect={selectedId=it;tab=0},onAdd={showAdd=true})
   }else{
    Column(Modifier.fillMaxSize()){
     Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
      IconButton(onClick={selectedId=null;tab=0}){Text("‹",fontSize=30.sp,color=AccentCyan)}
      Column(Modifier.weight(1f)){Text(listOf("ATHLETE PROFILE","TRAINING LOG","PERFORMANCE ANALYTICS")[tab],color=AccentCyan,fontSize=10.sp,fontWeight=FontWeight.Bold);Text(profile.name, color=InkWhite,fontSize=21.sp,fontWeight=FontWeight.Bold)}
      Text("FITNESS",color=MutedText,fontSize=10.sp,fontWeight=FontWeight.Bold)
     }
     Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal=10.dp)){
      AnimatedContent(targetState=tab,label="screens"){t->when(t){
       0->ProfileScreen(profile,ui!!.profileForm,ui.profileScroll,ui.profileSideScroll,compactLayout,onSave={p->profiles=profiles.map{if(it.id==p.id)p else it};saveProfiles(profiles)},onChoosePhoto={photoPicker.launch("image/*")},onTakePhoto={camera.launch(null)})
       1->TrainingScreen(profile.id,logs,customs,ui!!.trainingForm,ui.trainingFormScroll,ui.trainingPageScroll,ui.historyListState,maxWidth<700.dp||maxHeight>maxWidth,onSave={logs=listOf(it)+logs;saveLogs(logs)},onDelete={id->logs=logs.filterNot{it.id==id};saveLogs(logs)},onAddCustom={item->if(customs.none{it.name.equals(item.name,true)}&&trainingTemplates.none{it.name.equals(item.name,true)}){customs=customs+item;saveCustomExercises(customs)}})
       else->ProgressScreen(logs.filter{it.profileId==profile.id},ui!!,ui.progressScroll,maxWidth<700.dp||maxHeight>maxWidth)
      }}
     }
     Row(Modifier.fillMaxWidth().background(Color(0xEE050C20)).padding(horizontal=8.dp,vertical=5.dp),horizontalArrangement=Arrangement.spacedBy(7.dp)){listOf("Profile","Training","Progress").forEachIndexed{i,s->GlowButton(s,Modifier.weight(1f),primary=tab==i){tab=i}}}
    }
   }
   if(showAdd) AddProfileDialog(onDismiss={showAdd=false},onCreate={name->
    val fresh=FitnessProfile(name=name.trim().ifBlank{"New profile"},age=0,heightCm=0.0,weightKg=0.0)
    profiles=profiles+fresh;saveProfiles(profiles);selectedId=fresh.id;tab=0;showAdd=false
   })
  }
 }
}

@Composable private fun HomeProfiles(profiles:List<FitnessProfile>,onSelect:(String)->Unit,onAdd:()->Unit){
 Column(Modifier.fillMaxSize().padding(horizontal=18.dp,vertical=12.dp)){
  Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
   androidx.compose.foundation.Image(painterResource(R.drawable.ic_fitness_logo),null,Modifier.size(54.dp))
   Column{Text("PERSONALIZED",color=InkWhite,fontSize=15.sp,fontWeight=FontWeight.Black,letterSpacing=1.4.sp);Text("FITNESS TRACKER",color=AccentCyan,fontSize=12.sp,fontWeight=FontWeight.Bold,letterSpacing=1.5.sp)}
  }
  Spacer(Modifier.height(28.dp))
  Text("ACTIVE PROFILES",color=AccentCyan,fontSize=11.sp,fontWeight=FontWeight.Bold,letterSpacing=2.sp)
  Text("Who is training today?",color=InkWhite,fontSize=25.sp,fontWeight=FontWeight.Bold)
  Spacer(Modifier.height(18.dp))
  Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.Top){
   Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp)){
    if(profiles.isEmpty()) Text("No active profiles yet. Add a profile to get started.",color=MutedText,fontSize=14.sp)
    profiles.forEach{p->ProfileTile(p,Modifier.fillMaxWidth()){onSelect(p.id)}}
   }
   Column(Modifier.widthIn(min=76.dp,max=104.dp).fillMaxHeight(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Top){
    Surface(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable(onClick=onAdd),color=Color(0xFF10254A),shape=RoundedCornerShape(20.dp),border=androidx.compose.foundation.BorderStroke(1.dp,AccentCyan.copy(alpha=.65f))){
     Column(Modifier.padding(vertical=18.dp,horizontal=6.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
      Text("+",fontSize=36.sp,color=AccentCyan,fontWeight=FontWeight.Light)
      Text("ADD",color=InkWhite,fontSize=11.sp,fontWeight=FontWeight.Bold)
      Text("PROFILE",color=AccentCyan,fontSize=9.sp,fontWeight=FontWeight.Bold)
     }
    }
   }
  }
 }
}
@Composable private fun ProfileTile(p:FitnessProfile,modifier:Modifier=Modifier,onClick:()->Unit){
 Surface(modifier.clip(RoundedCornerShape(18.dp)).clickable(onClick=onClick),color=Color(0xFF0B1833),shape=RoundedCornerShape(18.dp),border=androidx.compose.foundation.BorderStroke(1.dp,AccentBlue.copy(alpha=.5f))){
  Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
   val photo=p.photos.firstOrNull()
   val bmp=remember(photo){if(photo.isNullOrBlank())null else runCatching{BitmapFactory.decodeFile(photo)?.asImageBitmap()}.getOrNull()}
   Box(Modifier.size(68.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF152A50)),contentAlignment=Alignment.Center){
    if(bmp!=null) androidx.compose.foundation.Image(bmp,null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop) else AvatarImage(p.avatarId,Modifier.fillMaxSize(),ContentScale.Crop)
   }
   Column(Modifier.weight(1f)){Text(p.name,color=InkWhite,fontSize=17.sp,fontWeight=FontWeight.Bold);Text(if(p.age>0)"${p.age} years • ${p.sex}" else "Profile setup required",color=MutedText,fontSize=11.sp)}
   Text("›",color=AccentCyan,fontSize=28.sp)
  }
 }
}
@Composable private fun AddProfileDialog(onDismiss:()->Unit,onCreate:(String)->Unit){
 var name by remember{mutableStateOf("")}
 Dialog(onDismissRequest=onDismiss,properties=DialogProperties(usePlatformDefaultWidth=false)){
  Surface(Modifier.fillMaxWidth(.88f),shape=RoundedCornerShape(22.dp),color=NavySurface,border=androidx.compose.foundation.BorderStroke(1.dp,AccentCyan.copy(alpha=.5f))){
   Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
    Text("NEW ACTIVE PROFILE",color=AccentCyan,fontWeight=FontWeight.Bold)
    OutlinedTextField(value=name,onValueChange={name=it},label={Text("Profile name")},singleLine=true)
    Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){TextButton(onClick=onDismiss){Text("Cancel")};Button(onClick={onCreate(name)}){Text("Create profile")}}
   }
  }
 }
}
