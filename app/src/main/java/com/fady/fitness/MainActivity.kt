package com.fady.fitness

import android.os.Bundle
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Brush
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
 var profiles by remember{mutableStateOf(loadProfiles().also{initUnitPreference(it)})}
 var selectedId by remember{mutableStateOf<String?>(null)}
 val profile=profiles.firstOrNull{it.id==selectedId}
 var logs by remember{mutableStateOf(loadLogs())}
 var customs by remember{mutableStateOf(loadCustomExercises())}
 var foods by remember{mutableStateOf(loadFoods())}
 var savedFoods by remember{mutableStateOf(loadSavedFoods())}
 var savedMeals by remember{mutableStateOf(loadSavedMeals())}
 var routines by remember{mutableStateOf(loadRoutines())}
 var session by remember{mutableStateOf(loadSessionDraft())}
 var backupStatus by remember{mutableStateOf("")}
 var pendingRestore by remember{mutableStateOf<BackupBundle?>(null)}
 var canUndo by remember{mutableStateOf(latestSafetySnapshot()!=null)}
 val appVersion=remember{runCatching{context.packageManager.getPackageInfo(context.packageName,0).versionName}.getOrNull()?:"?"}
 fun currentData()=AppData(profiles,logs,customs,foods,savedFoods,savedMeals,routines)
 fun applyData(d:AppData,unit:String?){
  profiles=d.profiles;saveProfiles(profiles);logs=d.workouts;saveLogs(logs);customs=d.customExercises;saveCustomExercises(customs)
  foods=d.foods;saveFoods(foods);savedFoods=d.savedFoods;saveSavedFoods(savedFoods);savedMeals=d.savedMeals;saveSavedMeals(savedMeals)
  routines=d.routines;saveRoutines(routines)
  if(unit!=null)setWeightUnit(WeightUnit.of(unit))
  if(profiles.none{it.id==selectedId}){selectedId=null}
 }
 fun restore(b:BackupBundle,replace:Boolean){
  writeSafetySnapshot(currentData().toBackup(System.currentTimeMillis(),UnitPrefs.unit,appVersion))
  if(replace)applyData(b.toAppData(),b.weightUnit) else applyData(currentData().mergedWith(b),null)
  canUndo=true;pendingRestore=null
  backupStatus=(if(replace)"Backup restored (replaced)." else "Backup merged.")+" A safety copy of your previous data was kept."
  android.widget.Toast.makeText(context,backupStatus,android.widget.Toast.LENGTH_LONG).show()
 }
 val exportLauncher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
  if(uri!=null){
   backupStatus=runCatching{
    val b=currentData().toBackup(System.currentTimeMillis(),UnitPrefs.unit,appVersion)
    context.contentResolver.openOutputStream(uri,"wt")?.use{it.write(backupJson(b).toByteArray())}?:error("no stream")
    "Backup saved: ${b.summary().describe()}."
   }.getOrElse{"Could not save the backup (${it.message})."}
   android.widget.Toast.makeText(context,backupStatus,android.widget.Toast.LENGTH_LONG).show()
  }
 }
 val importLauncher=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
  if(uri!=null){
   val b=runCatching{context.contentResolver.openInputStream(uri)?.use{it.readBytes().decodeToString()}}.getOrNull()?.let{parseBackup(it)}
   val err=validateBackup(b)
   if(err!=null){backupStatus=err;android.widget.Toast.makeText(context,err,android.widget.Toast.LENGTH_LONG).show()} else pendingRestore=b
  }
 }
 val startExport={exportLauncher.launch("fitness-backup-${java.time.LocalDate.now()}.json")}
 val startImport={importLauncher.launch(arrayOf("application/json","application/octet-stream","text/plain","*/*"))}
 val customInfos=remember(customs){customs.map{it.toExerciseInfo()}}
 val updateProfile:(FitnessProfile)->Unit={p->
  val old=profiles.firstOrNull{it.id==p.id}
  // A changed body weight is also recorded as a dated weigh-in so calorie estimates and graphs follow it.
  val withHistory=if(old!=null&&p.weightKg>0&&kotlin.math.abs(p.weightKg-old.weightKg)>0.001&&p.weightHistory==old.weightHistory){
   val today=java.time.LocalDate.now().toEpochDay()
   p.copy(weightHistory=((p.weightHistory?:emptyList()).filterNot{epochDayOf(it.date)==today}+WeightEntry(System.currentTimeMillis(),p.weightKg)).sortedBy{it.date})
  }else p
  profiles=profiles.map{if(it.id==withHistory.id)withHistory else it};saveProfiles(profiles)
 }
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
    HomeProfiles(profiles,onSelect={selectedId=it;tab=0},onAdd={showAdd=true},onBackup=startExport,onRestore=startImport)
   }else{
    Column(Modifier.fillMaxSize()){
     Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
      IconButton(onClick={selectedId=null;tab=0}){Text("‹",fontSize=30.sp,color=AccentCyan)}
      Column(Modifier.weight(1f)){Text(listOf("ATHLETE PROFILE","TRAINING LOG","FOOD LOG","WEIGHT MANAGEMENT","PERFORMANCE ANALYTICS")[tab],color=AccentCyan,fontSize=10.sp,fontWeight=FontWeight.Bold);Text(profile.name, color=InkWhite,fontSize=21.sp,fontWeight=FontWeight.Bold)}
      Text("FITNESS",color=MutedText,fontSize=10.sp,fontWeight=FontWeight.Bold)
     }
     Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal=10.dp)){
      AnimatedContent(targetState=tab,label="screens"){t->when(t){
       0->ProfileScreen(profile,ui!!.profileForm,ui.profileScroll,ui.profileSideScroll,compactLayout,onSave=updateProfile,onChoosePhoto={photoPicker.launch("image/*")},onTakePhoto={camera.launch(null)}){
        BackupPanel(backupStatus,canUndo,onExport=startExport,onImport=startImport,onUndo={latestSafetySnapshot()?.let{b->applyData(b.toAppData(),b.weightUnit);backupStatus="Restored your data from before the last restore."}})
       }
       1->TrainingTab(profile,logs,customs,routines,session,ui!!,compactLayout,
        onSession={d->session=d;saveSessionDraft(d)},onRoutines={r->routines=r;saveRoutines(r)},onSaveLogs={n->logs=n+logs;saveLogs(logs)},
        onSave={logs=listOf(it)+logs;saveLogs(logs)},onDelete={id->logs=logs.filterNot{it.id==id};saveLogs(logs)},
        onAddCustom={item->if(customs.none{it.name.equals(item.name,true)}&&ExerciseLibrary.find(item.name)==null){customs=customs+item;saveCustomExercises(customs)}},
        onUpdate={u->logs=logs.map{if(it.id==u.id)u else it};saveLogs(logs)})
       2->FoodScreen(profile,foods,savedFoods,savedMeals,logs,customInfos,ui!!,ui.foodScroll,compactLayout,onFoods={foods=it;saveFoods(it)},onSavedFoods={savedFoods=it;saveSavedFoods(it)},onSavedMeals={savedMeals=it;saveSavedMeals(it)})
       3->GoalsScreen(profile,logs,foods,customInfos,ui!!.goalForm,ui.goalScroll,compactLayout,onSave=updateProfile)
       else->ProgressScreen(profile,logs,foods,customInfos,ui!!,ui.progressScroll,compactLayout)
      }}
     }
     Row(Modifier.fillMaxWidth().background(Color(0xEE050C20)).padding(horizontal=6.dp,vertical=5.dp),horizontalArrangement=Arrangement.spacedBy(5.dp),verticalAlignment=Alignment.CenterVertically){
      listOf("Profile","Train","Food","Goals","Progress").forEachIndexed{i,s->TabButton(s,tab==i,Modifier.weight(1f)){tab=i}}
      GameTabButton(Modifier.weight(1.25f)){launchJourney(context,profile.avatarId)}
     }
    }
   }
   pendingRestore?.let{b->RestoreDialog(b,onMerge={restore(b,false)},onReplace={restore(b,true)},onCancel={pendingRestore=null})}
   if(showAdd) AddProfileDialog(onDismiss={showAdd=false},onCreate={fresh->
    profiles=profiles+fresh;saveProfiles(profiles);selectedId=fresh.id;tab=0;showAdd=false
   })
  }
 }
}

@Composable private fun HomeProfiles(profiles:List<FitnessProfile>,onSelect:(String)->Unit,onAdd:()->Unit,onBackup:()->Unit,onRestore:()->Unit){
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
    Spacer(Modifier.height(12.dp))
    val ctx=LocalContext.current
    Text("JOURNEY\nTO FITNESS",color=Color(0xFF031026),fontSize=10.sp,fontWeight=FontWeight.Black,lineHeight=12.sp,modifier=Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Brush.horizontalGradient(listOf(Color(0xFF4CE38A),AccentCyan))).clickable{launchJourney(ctx,null)}.padding(vertical=10.dp),textAlign=androidx.compose.ui.text.style.TextAlign.Center)
    Spacer(Modifier.height(8.dp))
    listOf("BACKUP" to onBackup,"RESTORE" to onRestore).forEach{(label,action)->
     Text(label,color=AccentCyan,fontSize=10.sp,fontWeight=FontWeight.Bold,modifier=Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0x1A38D5FF)).clickable(onClick=action).padding(vertical=10.dp),textAlign=androidx.compose.ui.text.style.TextAlign.Center)
     Spacer(Modifier.height(8.dp))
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
@Composable private fun AddProfileDialog(onDismiss:()->Unit,onCreate:(FitnessProfile)->Unit){
 var name by remember{mutableStateOf("")}
 var age by remember{mutableStateOf("")}
 var sex by remember{mutableStateOf("Female")}
 var height by remember{mutableStateOf("")}
 var weight by remember{mutableStateOf("")}
 var weightUnit by remember{mutableStateOf(UnitPrefs.unit)}
 var activeCalories by remember{mutableStateOf("")}
 var avatarId by remember{mutableStateOf("female_runner")}
 var error by remember{mutableStateOf("")}
 Dialog(onDismissRequest=onDismiss,properties=DialogProperties(usePlatformDefaultWidth=false)){
  Surface(Modifier.fillMaxWidth(.92f).fillMaxHeight(.9f),shape=RoundedCornerShape(22.dp),color=NavySurface,border=androidx.compose.foundation.BorderStroke(1.dp,AccentCyan.copy(alpha=.5f))){
   Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
    Text("CREATE PROFILE",color=AccentCyan,fontWeight=FontWeight.Bold,fontSize=18.sp)
    Text("Enter the baseline information used for workout and calorie estimates.",color=MutedText,fontSize=12.sp)
    OutlinedTextField(value=name,onValueChange={name=it},label={Text("Profile name")},singleLine=true,modifier=Modifier.fillMaxWidth())
    OutlinedTextField(value=age,onValueChange={age=it.filter(Char::isDigit)},label={Text("Age (years)")},singleLine=true,modifier=Modifier.fillMaxWidth())
    Text("GENDER",color=MutedText,fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=1.sp)
    Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
     SelectChip("Female",sex=="Female",Modifier.weight(1f)){sex="Female"}
     SelectChip("Male",sex=="Male",Modifier.weight(1f)){sex="Male"}
    }
    Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
     OutlinedTextField(value=height,onValueChange={height=it.filter{c->c.isDigit()||c=='.'}},label={Text("Height (cm)")},singleLine=true,modifier=Modifier.weight(1f))
    }
    WeightField(weight,weightUnit,{weight=it},{weightUnit=it},"Body weight",Modifier.fillMaxWidth())
    OutlinedTextField(value=activeCalories,onValueChange={activeCalories=it.filter(Char::isDigit)},label={Text("Average daily active calories (optional)")},singleLine=true,modifier=Modifier.fillMaxWidth())
    Text("CHOOSE AN AVATAR",color=MutedText,fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=1.sp)
    AvatarPicker(avatarId){avatarId=it}
    if(error.isNotBlank()) Text(error,color=Color(0xFFFF8B8B),fontSize=12.sp)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End,verticalAlignment=Alignment.CenterVertically){
     TextButton(onClick=onDismiss){Text("Cancel")}
     Button(onClick={
      val a=age.toIntOrNull();val h=height.toDoubleOrNull();val w=WeightInput(weight,weightUnit).toKgOrNull();val active=activeCalories.toIntOrNull()
      if(name.isBlank()||a == null || a !in 18..110||h==null||h !in 100.0..250.0||w==null||w !in 25.0..350.0||(activeCalories.isNotBlank()&&(active==null||active !in 0..10000))){
       error="Enter a name, age 18–110, height 100–250 cm, weight ${weightRangeMessage(25.0,350.0,weightUnit)}, and a valid active-calorie value."
      }else{
       onCreate(FitnessProfile(name=name.trim(),age=a!!,sex=sex,heightCm=h,weightKg=w,avatarId=avatarId,averageDailyActiveCalories=active,weightHistory=listOf(WeightEntry(System.currentTimeMillis(),w))))
      }
     }){Text("Create profile")}
    }
   }
  }
 }
}

/** Compact bottom-navigation pill; five tabs need tighter padding than GlowButton on phones. */
@Composable private fun TabButton(label:String,selected:Boolean,modifier:Modifier=Modifier,onClick:()->Unit){
 val shape=RoundedCornerShape(12.dp)
 Box(modifier.clip(shape).background(if(selected)androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(AccentBlue,AccentCyan.copy(alpha=.85f)))else androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0x332B6BFF),Color(0x1A38D5FF)))).clickable(onClick=onClick).padding(vertical=11.dp),contentAlignment=Alignment.Center){
  Text(label,color=if(selected)Color(0xFF031026)else InkWhite,fontWeight=FontWeight.Bold,fontSize=12.sp,maxLines=1)
 }
}

/** Bottom-bar entry to the mini-game, styled apart from the data tabs. */
@Composable private fun GameTabButton(modifier:Modifier=Modifier,onClick:()->Unit){
 val shape=RoundedCornerShape(12.dp)
 Box(modifier.clip(shape).background(Brush.horizontalGradient(listOf(Color(0xFF4CE38A),AccentCyan))).clickable(onClick=onClick).padding(vertical=5.dp,horizontal=4.dp),contentAlignment=Alignment.Center){
  Text("Journey\nto Fitness",color=Color(0xFF031026),fontWeight=FontWeight.Black,fontSize=10.sp,lineHeight=11.sp,maxLines=2,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
 }
}

/** Opens the Journey to Fitness mini-game. The game never reads or writes fitness records. */
internal fun launchJourney(context:android.content.Context,avatar:String?){
 context.startActivity(android.content.Intent(context,com.fady.fitness.game.JourneyActivity::class.java).apply{if(avatar!=null)putExtra("avatar",avatar)})
}
