package org.tactilealert
import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.compose.*
import kotlinx.coroutines.flow.first
import org.tactilealert.ui.*
class MainActivity:ComponentActivity() {
 private val route=mutableStateOf<String?>(null)
 override fun onCreate(savedInstanceState:Bundle?) { super.onCreate(savedInstanceState);route.value=intent.getStringExtra("route")
  val app=(application as TactileApp).container
  setContent { val config by app.config.collectAsState();TactileTheme(config) { CompositionLocalProvider(LocalContainer provides app) { Surface(Modifier.fillMaxSize()) { AppNavigation(route.value) { route.value=null } } } } }
 }
 override fun onStart() { super.onStart();(application as TactileApp).container.setForeground(true) }
 override fun onStop() { (application as TactileApp).container.setForeground(false);super.onStop() }
 override fun onNewIntent(intent:Intent) { super.onNewIntent(intent);setIntent(intent);route.value=intent.getStringExtra("route") }
}
@Composable fun AppNavigation(external:String?=null,consumed:()->Unit={}) {
 val app=LocalContainer.current
 var start by rememberSaveable { mutableStateOf<String?>(null) }
 LaunchedEffect(Unit) { val saved=app.preferences.flow.first();start=if(!saved.onboarded && external==null)"onboarding" else "home" }
 if(start==null) { Page(stringResource(R.string.app_name)) { Text(stringResource(R.string.loading)) };return }
 val nav=rememberNavController()
 LaunchedEffect(external) { if(external=="replay") { app.replayOrAcknowledge();consumed() };if(external in listOf("health","sos_confirm","home","reminders","sound","sos")) { nav.navigate(external!!);consumed() } }
 val lifecycle=LocalLifecycleOwner.current
 DisposableEffect(lifecycle) {
  var grants=app.health.grantSet()
  val observer=LifecycleEventObserver { _,event -> if(event==Lifecycle.Event.ON_RESUME) { app.healthRevision.value++;val new=app.health.grantSet();if((new-grants).isNotEmpty())app.player.tick(true);grants=new } }
  lifecycle.lifecycle.addObserver(observer);onDispose { lifecycle.lifecycle.removeObserver(observer) }
 }
 val entry by nav.currentBackStackEntryAsState();val route=entry?.destination?.route
 val conversions by app.conversions.collectAsState()
 LaunchedEffect(conversions.lastOrNull()?.id) { if(conversions.isNotEmpty() && route=="home")nav.navigate("live") { launchSingleTop=true } }
 val back:()->Unit={nav.popBackStack();Unit}
 fun go(target:String) { nav.navigate(target) { launchSingleTop=true } }
 Column(Modifier.fillMaxSize().safeDrawingPadding()) {
  NavHost(nav,startDestination=start!!,modifier=Modifier.weight(1f)) {
   composable("live") { ConversionScreen(back) }
   composable("home") { HomeScreen(::go) }
   composable("alerts") { AlertsScreen(::go,back) }
   composable("add") { AddAppScreen(back) }
   composable("identity/{id}") { IdentityScreen(it.arguments?.getString("id")?.toLongOrNull()?:0,back) }
   composable("learn") { TrainingScreen(back) }
   composable("history") { HistoryScreen(back) }
   composable("replies") { RepliesScreen(back) }
   composable("reminders") { RemindersScreen(back) }
   composable("volume") { VolumeReplayScreen(back) }
   composable("sound") { SoundScreen(back) }
   composable("sos") { SosSettingsScreen(back) }
   composable("sos_confirm") { SosConfirmScreen { nav.popBackStack();Unit } }
   composable("diagnostics") { DiagnosticsScreen(back) }
   composable("about") { AboutScreen(back) }
   composable("settings") { BasicSettings(::go,back) }
   composable("playground") { Playground(openCalibration={go("calibration")},back=back) }
   composable("calibration") { CalibrationScreen(back) }
   composable("health") { HealthScreen(back) }
   composable("onboarding") { Onboarding(::go) { app.put("onboarded",true);nav.navigate("home") { popUpTo(nav.graph.id) { inclusive=true };launchSingleTop=true } } }
  }
  if(conversions.isNotEmpty() && route in listOf("alerts","learn","settings"))Box(Modifier.padding(16.dp)) { Action(stringResource(R.string.live_conversion)) { go("live") } }
  if(route in listOf("home","alerts","learn","settings")) {
   // Two rows keep all four text labels readable at large font scales.
   Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
    listOf(listOf("home" to R.string.home,"alerts" to R.string.alerts),listOf("learn" to R.string.learn,"settings" to R.string.settings)).forEach { row -> Row(horizontalArrangement=Arrangement.spacedBy(16.dp)) { row.forEach { (target,label)->Box(Modifier.weight(1f)) { Action(stringResource(label)) { nav.navigate(target) { popUpTo("home");launchSingleTop=true } } } } } }
   }
  }
 }
}
