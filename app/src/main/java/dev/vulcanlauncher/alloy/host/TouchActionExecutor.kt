package dev.vulcanlauncher.alloy.host

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.widget.Toast
import dev.vulcanlauncher.alloy.AlloyApp
import dev.vulcanlauncher.alloy.data.TorchController
import dev.vulcanlauncher.alloy.data.VulcanNotificationListener
import dev.vulcanlauncher.alloy.model.isSafeHttpsUrl
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import dev.vulcanlauncher.alloy.model.GenericIntentValidator
import dev.vulcanlauncher.alloy.model.IntentValidationResult
import dev.vulcanlauncher.alloy.model.TouchAction
import dev.vulcanlauncher.alloy.model.TouchActionType

/**
 * Shared touch-action execution path reused by [WidgetActionReceiver], [VulcanWallpaperService],
 * and [VulcanDreamService] so all three surfaces share identical behavior, haptic feedback,
 * flashlight control, and untrusted-intent security checks.
 */
object TouchActionExecutor {
    /** Actions that mutate shared SceneBus state or emit named events (handled here, in common). */
    val SCENE_STATE_ACTIONS =
        setOf(
            TouchActionType.SET_SCENE_VAR,
            TouchActionType.TOGGLE_SCENE_VAR,
            TouchActionType.CYCLE_SCENE_VAR,
            TouchActionType.MATH_SCENE_VAR,
            TouchActionType.EMIT_EVENT,
        )

    data class StepOutcome(
        val handled: Boolean,
        val stateChanged: Boolean = false,
        val launchedActivity: Boolean = false,
    )

    /**
     * Plays the system's standard click haptic effect for a tap action.
     * Uses [Vibrator]/[VibratorManager] because widget broadcasts and live wallpaper surfaces
     * do not have a [android.view.View] for `performHapticFeedback`.
     */
    fun performTapHaptic(context: Context) {
        runCatching {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                @Suppress("DEPRECATION")
                val enabled = Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1)
                if (enabled == 0) return
            }
            val vibrator: Vibrator =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Vibrator::class.java) ?: return
                }
            if (!vibrator.hasVibrator()) return
            val effect =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
                } else {
                    VibrationEffect.createOneShot(12L, VibrationEffect.DEFAULT_AMPLITUDE)
                }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
            } else {
                @Suppress("DEPRECATION")
                val attrs =
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect, attrs)
            }
        }
    }

    /**
     * Validates and starts an Activity-only generic intent from an untrusted widget document.
     * Refuses denied actions, non-exported Alloy components, and strips URI grant flags.
     */
    fun launchGenericIntent(
        context: Context,
        action: String,
        dataUri: String = "",
        packageName: String = "",
        className: String = "",
        extras: Map<String, String> = emptyMap(),
    ): Boolean {
        val validated =
            when (
                val res =
                    GenericIntentValidator.validate(
                        action = action,
                        dataUri = dataUri,
                        packageName = packageName,
                        className = className,
                        extras = extras,
                        ownPackageName = context.packageName,
                    )
            ) {
                is IntentValidationResult.Allowed -> res.spec
                is IntentValidationResult.Refused -> return false
            }

        val intent = Intent(validated.action)
        if (validated.dataUri != null) {
            intent.data = Uri.parse(validated.dataUri)
        }
        if (validated.packageName != null) {
            if (validated.className != null) {
                intent.component = ComponentName(validated.packageName, validated.className)
            } else {
                intent.setPackage(validated.packageName)
            }
        }
        for ((k, v) in validated.extras) {
            intent.putExtra(k, v)
        }
        intent.clipData = null
        intent.flags = GenericIntentValidator.stripUriGrantFlags(validated.flags or Intent.FLAG_ACTIVITY_NEW_TASK)

        // Package visibility (Android 11+) hides most handlers from resolveActivity, so null means "not one of ours",
        // not "nothing handles it": startActivity still resolves it. Alloy always sees its own components, so the guard holds.
        val info =
            runCatching {
                context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }.getOrNull()?.activityInfo
        if (info != null && info.packageName == context.packageName && !info.exported) return false

        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    /**
     * Executes surface-independent touch actions (flashlight, generic intent, app launch, URL,
     * clock, calendar, copy, volume, broadcast, counters, timers, media, API call).
     * Surface-specific actions (`TOGGLE_GLOBAL`, `CYCLE_GLOBAL`, `SET_GLOBAL`, `REFRESH`,
     * `OPEN_EDITOR`) return `handled = false` for the caller to handle.
     */
    fun executeCommonStep(
        context: Context,
        step: TouchAction,
        formulaContextProvider: () -> FormulaContext,
        synchronousMediaDelay: Boolean = false,
        onMediaDispatched: (() -> Unit)? = null,
    ): StepOutcome {
        // Optional formula guard: a non-blank condition that evaluates false skips this step cleanly.
        if (step.condition.isNotBlank()) {
            val c = step.condition.trim()
            val expr = if ('$' in c || "{{" in c) c else "\$$c\$"
            if (!FormulaEngine.evalBool(expr, formulaContextProvider(), false)) {
                return StepOutcome(handled = true)
            }
        }
        val app = AlloyApp.of(context)
        val repo = app.repository
        val main = Handler(Looper.getMainLooper())

        return when (step.type) {
            TouchActionType.NONE -> StepOutcome(handled = true)
            TouchActionType.LAUNCH_APP -> {
                if (step.target.isEmpty()) return StepOutcome(handled = true)
                val launch = context.packageManager.getLaunchIntentForPackage(step.target)
                val ok =
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(launch); true }.getOrDefault(false)
                    } else false
                StepOutcome(handled = true, launchedActivity = ok)
            }
            TouchActionType.COUNTER_STEP -> {
                val delta = step.arg.toIntOrNull() ?: 1
                repo.stepCounter(step.target, delta)
                StepOutcome(handled = true, stateChanged = true)
            }
            TouchActionType.COUNTER_RESET -> {
                repo.resetCounter(step.target)
                StepOutcome(handled = true, stateChanged = true)
            }
            TouchActionType.TIMER_TOGGLE -> {
                val mins = step.arg.toIntOrNull() ?: 25
                repo.toggleTimer(step.target, mins)
                WidgetUpdateCoordinator.syncWorkSchedule(context)
                StepOutcome(handled = true, stateChanged = true)
            }
            TouchActionType.TIMER_RESET -> {
                repo.resetTimer(step.target)
                WidgetUpdateCoordinator.syncWorkSchedule(context)
                StepOutcome(handled = true, stateChanged = true)
            }
            TouchActionType.MEDIA -> {
                VulcanNotificationListener.sendMediaCommand(context, step.target.ifEmpty { "toggle" })
                if (synchronousMediaDelay) {
                    runCatching { Thread.sleep(260L) }
                    VulcanNotificationListener.refreshMediaSnapshot(context)
                } else {
                    onMediaDispatched?.invoke()
                }
                StepOutcome(handled = true, stateChanged = true)
            }
            TouchActionType.VOLUME_STEP -> {
                val am = context.getSystemService(AudioManager::class.java)
                val dir =
                    when (step.target.lowercase()) {
                        "up", "+", "+1" -> AudioManager.ADJUST_RAISE
                        "down", "-", "-1" -> AudioManager.ADJUST_LOWER
                        "mute" -> AudioManager.ADJUST_TOGGLE_MUTE
                        else -> AudioManager.ADJUST_SAME
                    }
                runCatching { am?.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI) }
                StepOutcome(handled = true, stateChanged = true)
            }
            TouchActionType.COPY_TEXT -> {
                val ctx = formulaContextProvider()
                val resolved = FormulaEngine.evalTemplate(step.target, ctx)
                if (resolved.isNotEmpty()) {
                    main.post {
                        val cm = context.getSystemService(ClipboardManager::class.java)
                        cm?.setPrimaryClip(ClipData.newPlainText("Alloy", resolved))
                        Toast.makeText(context, "Copied: ${resolved.take(36)}", Toast.LENGTH_SHORT).show()
                    }
                }
                StepOutcome(handled = true)
            }
            TouchActionType.OPEN_URL -> {
                val ctx = formulaContextProvider()
                val resolved = FormulaEngine.evalTemplate(step.target, ctx).trim()
                val ok =
                    if (isSafeHttpsUrl(resolved)) {
                        val i = Intent(Intent.ACTION_VIEW, Uri.parse(resolved)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(i); true }.getOrDefault(false)
                    } else false
                StepOutcome(handled = true, launchedActivity = ok)
            }
            TouchActionType.OPEN_CLOCK -> {
                val i = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val ok = runCatching { context.startActivity(i); true }.getOrDefault(false)
                StepOutcome(handled = true, launchedActivity = ok)
            }
            TouchActionType.OPEN_CALENDAR -> {
                val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath(System.currentTimeMillis().toString()).build()
                val i = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val ok = runCatching { context.startActivity(i); true }.getOrDefault(false)
                StepOutcome(handled = true, launchedActivity = ok)
            }
            TouchActionType.SEND_BROADCAST -> {
                if (BroadcastActionGuard.isAllowed(step.target)) {
                    val i = Intent(step.target.trim()).putExtra("arg", step.arg.take(4096))
                    runCatching { context.sendBroadcast(i) }
                }
                StepOutcome(handled = true)
            }
            TouchActionType.TOGGLE_FLASHLIGHT -> {
                val toggled = TorchController.toggle(context, step.target.ifEmpty { "toggle" })
                StepOutcome(handled = true, stateChanged = toggled)
            }
            TouchActionType.LAUNCH_INTENT -> {
                val needsFormulaEval =
                    step.target.contains('$') || step.target.contains('{') ||
                        step.intentData.contains('$') || step.intentData.contains('{') ||
                        step.intentExtras.values.any { it.contains('$') || it.contains('{') }
                val ctx = if (needsFormulaEval) formulaContextProvider() else null
                val resolvedAction = if (ctx != null) FormulaEngine.evalTemplate(step.target, ctx) else step.target
                val resolvedData = if (ctx != null && step.intentData.isNotEmpty()) FormulaEngine.evalTemplate(step.intentData, ctx) else step.intentData
                val resolvedExtras =
                    if (ctx != null && step.intentExtras.isNotEmpty()) {
                        step.intentExtras.mapValues { (_, v) -> FormulaEngine.evalTemplate(v, ctx) }
                    } else {
                        step.intentExtras
                    }
                val ok =
                    launchGenericIntent(
                        context = context,
                        action = resolvedAction,
                        dataUri = resolvedData,
                        packageName = step.intentPackage,
                        className = step.intentClass,
                        extras = resolvedExtras,
                    )
                StepOutcome(handled = true, launchedActivity = ok)
            }
            TouchActionType.API_CALL -> {
                val conn = repo.listApiConnections().firstOrNull { it.id.equals(step.target.trim(), true) }
                    ?: return StepOutcome(handled = true)
                val prefs = repo.loadPrefs()
                val payload =
                    if (step.arg.isNotBlank()) {
                        FormulaEngine.evalTemplate(step.arg, formulaContextProvider())
                    } else null
                val res = app.networkStore.fetchApiConnection(conn, prefs.offlineOnly, payload)
                main.post {
                    Toast.makeText(
                        context,
                        if (res.ok) "${conn.name} synced" else "${conn.name}: ${res.error ?: "Failed"}",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                StepOutcome(handled = true, stateChanged = true)
            }
            TouchActionType.SET_SCENE_VAR -> {
                SceneBus.initPersistence(context)
                val changed = SceneBus.setVar(step.target, resolveArgTemplate(step, formulaContextProvider()), context)
                StepOutcome(handled = true, stateChanged = changed)
            }
            TouchActionType.TOGGLE_SCENE_VAR -> {
                SceneBus.initPersistence(context)
                val before = SceneBus.getVar(step.target)
                val after = SceneBus.toggleVar(step.target, context)
                StepOutcome(handled = true, stateChanged = before != after)
            }
            TouchActionType.CYCLE_SCENE_VAR -> {
                SceneBus.initPersistence(context)
                val rawArg = resolveArgTemplate(step, formulaContextProvider())
                val options =
                    (if ('|' in rawArg) rawArg.split('|') else rawArg.split(','))
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .take(24)
                val before = SceneBus.getVar(step.target)
                val after = SceneBus.cycleVar(step.target, options, context)
                StepOutcome(handled = true, stateChanged = before != after)
            }
            TouchActionType.MATH_SCENE_VAR -> {
                SceneBus.initPersistence(context)
                val before = SceneBus.getVar(step.target)
                val after = SceneBus.mathVar(step.target, resolveArgTemplate(step, formulaContextProvider()), context)
                StepOutcome(handled = true, stateChanged = before != after)
            }
            TouchActionType.EMIT_EVENT -> {
                SceneBus.initPersistence(context)
                val payload = if (step.arg.isBlank()) "" else resolveArgTemplate(step, formulaContextProvider())
                SceneBus.publishEvent(step.target, payload, source = "widget")
                StepOutcome(handled = true, stateChanged = true)
            }
            TouchActionType.TOGGLE_GLOBAL,
            TouchActionType.CYCLE_GLOBAL,
            TouchActionType.SET_GLOBAL,
            TouchActionType.MATH_GLOBAL,
            TouchActionType.REFRESH,
            TouchActionType.PAGER,
            TouchActionType.OPEN_EDITOR,
            -> StepOutcome(handled = false)
        }
    }

    /** Evaluates formula templates in [step.arg] when present; returns the literal arg otherwise. */
    private fun resolveArgTemplate(step: TouchAction, ctx: FormulaContext): String =
        if (step.arg.contains('$') || step.arg.contains('{')) FormulaEngine.evalTemplate(step.arg, ctx) else step.arg
}
