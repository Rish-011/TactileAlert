package org.tactilealert.ui
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.sp
import android.widget.EditText
import android.text.TextWatcher
import android.text.Editable
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import org.tactilealert.AppContainer
import org.tactilealert.R
val LocalContainer=staticCompositionLocalOf<AppContainer> { error("Container required") }
@Composable fun Action(label:String,enabled:Boolean=true,onClick:()->Unit) {
 val app=LocalContainer.current
 OutlinedButton(onClick={app.player.tick();onClick()},enabled=enabled,modifier=Modifier.fillMaxWidth().heightIn(min=72.dp).semantics { contentDescription=label },border=BorderStroke(2.dp,MaterialTheme.colorScheme.outline),colors=ButtonDefaults.outlinedButtonColors(disabledContentColor=MaterialTheme.colorScheme.onSurface)) { Text(label) }
}
@Composable fun Toggle(label:String,on:Boolean,change:()->Unit) {
 val state=stringResource(if(on) R.string.on else R.string.off)
 val app=LocalContainer.current
 OutlinedButton(onClick={app.player.tick();change()},modifier=Modifier.fillMaxWidth().heightIn(min=72.dp).semantics { role=Role.Switch;contentDescription=label;stateDescription=state },border=BorderStroke(2.dp,MaterialTheme.colorScheme.outline)) { Text("$label: $state") }
}
@Composable fun Page(title:String,back:(()->Unit)?=null,content:@Composable ColumnScope.()->Unit) {
 val focus=remember { FocusRequester() };val view=LocalView.current
 LaunchedEffect(title) { focus.requestFocus();@Suppress("DEPRECATION") view.announceForAccessibility(title) }
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
  Text(title,style=MaterialTheme.typography.headlineLarge,modifier=Modifier.focusRequester(focus).focusable().semantics { heading();liveRegion=LiveRegionMode.Polite })
  if(back!=null) Action(stringResource(R.string.back),onClick=back)
  content();Spacer(Modifier.height(16.dp))
 }
}
@Composable fun Field(label:String,value:String,onChange:(String)->Unit) {
 val change by rememberUpdatedState(onChange)
 val density=LocalDensity.current
 val textPx=with(density) { 20.sp.toPx() }
 val padding=with(density) { 16.dp.roundToPx() }
 val minimum=with(density) { 72.dp.roundToPx() }
 val stroke=with(density) { 2.dp.roundToPx() }
 val foreground=MaterialTheme.colorScheme.onSurface.toArgb()
 val background=MaterialTheme.colorScheme.surface.toArgb()
 val selection=MaterialTheme.colorScheme.onSurface.copy(alpha=.2f).toArgb()
 val outline=MaterialTheme.colorScheme.outline.toArgb()
 Column(verticalArrangement=Arrangement.spacedBy(16.dp)) {
  Text(label,style=MaterialTheme.typography.bodyLarge)
  // Native hintText remains available when the visible label is clipped by scrolling.
  // Never set contentDescription on an editable control: it masks the actual value.
  AndroidView(modifier=Modifier.fillMaxWidth().heightIn(min=72.dp),factory={ context ->
   EditText(context).apply {
    inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
    gravity=android.view.Gravity.TOP or android.view.Gravity.START
    addTextChangedListener(object:TextWatcher {
     override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int) { }
     override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int) { change(s?.toString().orEmpty()) }
     override fun afterTextChanged(s:Editable?) { }
    })
   }
  },update={ editor ->
   editor.hint=label;editor.setTextColor(foreground);editor.setHintTextColor(foreground)
   editor.setTextSize(TypedValue.COMPLEX_UNIT_PX,textPx);editor.minHeight=minimum
   editor.setPadding(padding,padding,padding,padding)
   editor.background=GradientDrawable().apply { setColor(background);setStroke(stroke,outline) }
   editor.textCursorDrawable?.setTint(foreground);editor.highlightColor=selection
   editor.textSelectHandle?.setTint(foreground);editor.textSelectHandleLeft?.setTint(foreground);editor.textSelectHandleRight?.setTint(foreground)
   if(editor.text.toString()!=value) { val cursor=editor.selectionStart.coerceAtLeast(0);editor.setText(value);editor.setSelection(cursor.coerceAtMost(value.length)) }
  })
 }
}
@Composable fun Stepper(label:String,value:String,less:()->Unit,more:()->Unit) {
 Text("$label: $value")
 Action(stringResource(R.string.decrease,label),onClick=less);Action(stringResource(R.string.increase,label),onClick=more)
}
