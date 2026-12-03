package org.tactilealert.ui
import android.content.Intent
import android.provider.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import org.tactilealert.R
@Composable fun VolumeReplayScreen(back:()->Unit) {
 val app=LocalContainer.current;val c by app.config.collectAsState()
 Page(stringResource(R.string.volume_replay),back) {
  Text(stringResource(R.string.volume_disclosure));Text(stringResource(R.string.volume_conflicts));Text(stringResource(R.string.restricted_help))
  Action(stringResource(R.string.cancel),onClick=back)
  Toggle(stringResource(R.string.volume_feature),c.volumeReplay) { app.put("volumeReplay",!c.volumeReplay) }
  if(c.volumeReplay)Action(stringResource(R.string.open_accessibility)) { app.health.open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
  Action(stringResource(R.string.app_info)) { app.health.open(app.health.appInfo()) }
 }
}
