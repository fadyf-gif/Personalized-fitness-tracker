package com.fady.fitness
import android.os.Bundle
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.fady.fitness.shared.*
import com.fady.fitness.desktop.*
class MainActivity:ComponentActivity(){override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);initStorage(applicationContext);setContent{FitnessApp()}}}
@Composable fun FitnessApp(){
 val context=LocalContext.current
 var profile by remember{mutableStateOf(loadProfile())};var logs by remember{mutableStateOf(loadLogs().map{if(it.profileId=="default")it.copy(profileId=profile.id)else it})};var customs by remember{mutableStateOf(loadCustomExercises())};var tab by remember{mutableIntStateOf(0)};val ui=remember{UiState(profile)}
 val photoPicker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->
  if(uri!=null){runCatching{val f=File(context.filesDir,"fitness-tracker/profile-${System.currentTimeMillis()}.jpg");context.contentResolver.openInputStream(uri)?.use{input->f.outputStream().use{input.copyTo(it)}};profile=profile.copy(photos=listOf(f.absolutePath));saveProfile(profile)}}
 }
 val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()){bitmap->
  if(bitmap!=null){runCatching{val f=File(context.filesDir,"fitness-tracker/profile-${System.currentTimeMillis()}.jpg");f.outputStream().use{bitmap.compress(Bitmap.CompressFormat.JPEG,92,it)};profile=profile.copy(photos=listOf(f.absolutePath));saveProfile(profile)}}
 }

 MaterialTheme(colorScheme=darkColorScheme(primary=AccentBlue,secondary=AccentCyan,background=Midnight,surface=NavySurface,onPrimary=Color.White,onSecondary=Color(0xFF06111D),onBackground=InkWhite,onSurface=InkWhite)){
 BoxWithConstraints(Modifier.fillMaxSize().background(Midnight)){val portrait=maxWidth<900.dp||maxHeight>maxWidth;AmbientBackground();Column(Modifier.fillMaxSize()){
 Row(Modifier.fillMaxWidth().padding(18.dp)){Column{Text(listOf("ATHLETE PROFILE","TRAINING LOG","PERFORMANCE ANALYTICS")[tab],color=AccentCyan);Text(listOf("Your baseline","Record every session","Progress over time")[tab],color=InkWhite,style=MaterialTheme.typography.headlineSmall)}}
 Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal=12.dp)){AnimatedContent(targetState=tab,label="screens"){t->when(t){
 0->ProfileScreen(profile,ui.profileForm,ui.profileScroll,ui.profileSideScroll,portrait,onSave={profile=it;saveProfile(it)},onChoosePhoto={photoPicker.launch("image/*")},onTakePhoto={camera.launch(null)})
 1->TrainingScreen(profile.id,logs,customs,ui.trainingForm,ui.trainingFormScroll,ui.trainingPageScroll,ui.historyListState,portrait,onSave={logs=listOf(it)+logs;saveLogs(logs)},onDelete={id->logs=logs.filterNot{it.id==id};saveLogs(logs)},onAddCustom={item->if(customs.none{it.name.equals(item.name,true)}&&trainingTemplates.none{it.name.equals(item.name,true)}){customs=customs+item;saveCustomExercises(customs)}})
 else->ProgressScreen(logs.filter{it.profileId==profile.id},ui,ui.progressScroll,portrait)
}}}
 Row(Modifier.fillMaxWidth().background(Color(0xEE050C20)).padding(8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("Profile","Training","Progress").forEachIndexed{i,s->GlowButton(s,Modifier.weight(1f),primary=tab==i){tab=i}}}
 }}}
}