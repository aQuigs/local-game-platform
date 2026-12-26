package com.sqftware.gamenight.device

import android.app.Notification
import android.app.NotificationManager
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import android.view.View
import android.view.ViewTreeObserver
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Cues
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.LensTone
import com.sqftware.gamenight.platform.MoneyCue
import com.sqftware.gamenight.platform.OceanCue
import com.sqftware.gamenight.platform.Softly
import com.sqftware.gamenight.platform.Tune
import com.sqftware.gamenight.table.TowerTune
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

private const val TAG = "DeviceCues"

private val ONCE = VibrationEffect.createOneShot(300, VibrationEffect.DEFAULT_AMPLITUDE)
private val TWICE = VibrationEffect.createWaveform(longArrayOf(0, 300, 150, 300), -1)

// For a player who has left their phone for good: after this, reminders come only when something else wakes it
private val AWAKE = 10.minutes

// So many sounds at a time, since a SoundPool with 128 still to decode holds up whoever has it load another, and that is the app as it opens. Few, for
// those that are to be ready first to wait for no more
private const val LOADING = 8

/**
 * Recorded sounds, at the volume of music and games, which the volume keys set and a phone on vibrate still plays, the
 * vibration of a notification, and [turnNotice] while the app's [window] is out of sight.
 */
class DeviceCues(private val window: View, private val turnNotice: () -> Notification) : Cues, AutoCloseable {
    private val vibrator = window.context.getSystemService(Vibrator::class.java)
    private val notices = window.context.getSystemService(NotificationManager::class.java)
    private val awake = window.context.getSystemService(PowerManager::class.java)
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "gamenight:reminder")
        // Or letting go of it after its time is up would be an error
        .apply { setReferenceCounted(false) }
    private val isInSight get() = window.windowVisibility == View.VISIBLE

    private val pool = SoundPool.Builder()
        // As many as Android gives, since a sound that cuts another short has to wait for that: the blocks of a tower that falls and marbles that pour into a
        // tube strike so often that fewer would run out
        .setMaxStreams(32)
        .setAudioAttributes(gameAudio(AudioAttributes.CONTENT_TYPE_SONIFICATION))
        .build()
        .apply {
            setOnLoadCompleteListener { _, sound, status ->
                if (status != 0) Log.w(TAG, "Sound $sound is not heard: $status")
                loadNext()
            }
        }

    // First those a player misses most, as one back at a game at once
    private val unloaded = ArrayDeque((listOf(Cue.YOUR_TURN, Cue.TICK, Cue.GAME_OVER) + Cue.entries + TowerTune.entries.map(::Tune) + LensTone.entries + OceanCue.entries + MoneyCue.entries).distinct().flatMap { heard -> recordings(heard).map { heard to it } })
    private val sounds = mutableMapOf<Heard, MutableList<Int>>()

    /** The stream of each sound that is kept going. */
    private val kept = mutableMapOf<Heard, Int>()

    private val keepsMusic = MutableStateFlow(false)

    /** Whether a game's own music is kept going, which the app's gives way to. */
    val playsMusic: StateFlow<Boolean> = keepsMusic

    // Out of sight, whatever keeps a sound of play going may wait on a frame that is never drawn, so it is stopped here
    private val hidden = ViewTreeObserver.OnWindowVisibilityChangeListener { visibility ->
        if (visibility != View.VISIBLE) kept.keys.filter { it.isSoundOfPlay }.forEach { keep(it, 0f, 1f) }
    }

    init {
        window.viewTreeObserver.addOnWindowVisibilityChangeListener(hidden)
        repeat(LOADING) { loadNext() }
    }

    private fun loadNext() {
        val (heard, recording) = unloaded.removeFirstOrNull() ?: return

        sounds.getOrPut(heard) { mutableListOf() } += pool.load(window.context, recording, 1)
    }

    override fun ready(all: List<Heard>) = unloaded.sortBy { (heard) -> if (heard in all) all.indexOf(heard) else all.size }

    /** 0, which plays nothing, for one whose turn to load has not come. */
    private fun soundOf(heard: Heard) = sounds[heard]?.random() ?: 0

    // Out of sight, the app speaks up only for what its player may want to come back to
    private fun isHeardNow(heard: Heard) = !heard.isSoundOfPlay || isInSight

    override fun sound(heard: Heard, volume: Float) {
        if (heard is Softly) {
            return sound(heard.what, volume * heard.percent / 100)
        }
        if (!isHeardNow(heard)) {
            return
        }

        // No two blocks sound quite alike, and a fall has a hundred of them
        val pace = if (heard == Cue.BLOCK_KNOCKED) Random.nextDouble(0.92, 1.08).toFloat() else 1f

        pool.play(soundOf(heard), volume, volume, 1, 0, pace)
    }

    override fun keep(heard: Heard, volume: Float, pace: Float) {
        val stream = kept[heard]
        if (volume == 0f || !isHeardNow(heard)) {
            stream?.let(pool::stop)
            kept -= heard
        } else if (stream == null) {
            // One not loaded yet plays nothing, and is tried again as it is kept going
            pool.play(soundOf(heard), volume, volume, 1, -1, pace).takeIf { it != 0 }?.let { kept[heard] = it }
        } else {
            pool.setVolume(stream, volume, volume)
            pool.setRate(stream, pace)
        }
        keepsMusic.value = kept.keys.any { it.isMusic }
    }

    override fun vibrate(cue: Cue, evenInSight: Boolean) {
        if (isInSight && !evenInSight) {
            return
        }

        // Never as a touch, which a player may have turned off. Only a notification is felt out of sight, and not on a silenced phone
        val usage = if (isInSight) VibrationAttributes.USAGE_MEDIA else VibrationAttributes.USAGE_NOTIFICATION

        vibrator.vibrate(if (cue == Cue.YOUR_TURN) TWICE else ONCE, VibrationAttributes.createForUsage(usage))
    }

    override fun call() {
        if (!isInSight) {
            notices.notify(TURN_NOTICE_ID, turnNotice())
        }
    }

    override fun callOff() = notices.cancel(TURN_NOTICE_ID)

    /** A phone's speaker sleeps after a few seconds with nothing to play, so this plays it a sound at no volume, over and over. */
    override suspend fun standBy(): Nothing {
        var unheard = 0

        try {
            // Nothing plays until it has been loaded
            while (unheard == 0) {
                // Of a higher priority than any sound, so that none takes its place
                unheard = pool.play(soundOf(Cue.YOUR_TURN), 0f, 0f, 2, -1, 1f)
                delay(100.milliseconds)
            }
            awaitCancellation()
        } finally {
            pool.stop(unheard)
        }
    }

    override suspend fun stayAwake(wait: suspend () -> Unit) {
        awake.acquire(AWAKE.inWholeMilliseconds)
        try {
            wait()
        } finally {
            awake.release()
        }
    }

    override fun close() {
        window.viewTreeObserver.removeOnWindowVisibilityChangeListener(hidden)
        callOff()
        pool.release()
    }

    private fun recordings(heard: Heard): List<Int> = when (heard) {
        is Tune -> listOf(recording(heard.tune))
        is Softly -> recordings(heard.what)
        // As recorded, green and red quieter, as on the toy
        LensTone.GREEN -> listOf(R.raw.lens_green_1)
        LensTone.RED -> listOf(R.raw.lens_red_1)
        LensTone.YELLOW -> listOf(R.raw.lens_yellow_1)
        LensTone.BLUE -> listOf(R.raw.lens_blue_1)
        is OceanCue -> listOf(ocean(heard))
        is MoneyCue -> money(heard)
        // Several, since no two cards sound quite alike
        Cue.CARD_MOVED -> listOf(R.raw.card_1, R.raw.card_2, R.raw.card_3, R.raw.card_4, R.raw.card_5)
        Cue.TILE_MOVED -> listOf(R.raw.tile_1, R.raw.tile_2, R.raw.tile_3, R.raw.tile_4)
        Cue.CHECKER_MOVED -> listOf(R.raw.checker_1, R.raw.checker_2, R.raw.checker_3)
        Cue.FLAP_MOVED -> listOf(R.raw.flap_1, R.raw.flap_2, R.raw.flap_3)
        Cue.CHIPS_MOVED -> listOf(R.raw.chips_1, R.raw.chips_2, R.raw.chips_3, R.raw.chips_4, R.raw.chips_5, R.raw.chips_6)
        Cue.COIN_MOVED -> listOf(R.raw.coin_1)
        Cue.GEM_MOVED -> listOf(R.raw.gem_1)
        Cue.PIN_MOVED -> listOf(R.raw.pin_1)
        Cue.STONE_MOVED -> listOf(R.raw.stone_1)
        Cue.MARBLE_MOVED -> listOf(R.raw.marble_1)
        Cue.HANDFUL_TAKEN -> listOf(R.raw.handful_1)
        Cue.BAG_USED -> listOf(R.raw.bag_1, R.raw.bag_2)
        Cue.PEN_USED -> listOf(R.raw.pen_1, R.raw.pen_2, R.raw.pen_3)
        Cue.TRAY_SHAKEN -> listOf(R.raw.tray_1)
        Cue.WHEEL_SPUN -> listOf(R.raw.wheel_1)
        Cue.PROP_HIT -> listOf(R.raw.claves_1)
        Cue.MOTOR_TURNED -> listOf(R.raw.tower_motor_1, R.raw.tower_motor_2, R.raw.tower_motor_3)
        Cue.MOTOR_STOPPED -> listOf(R.raw.tower_motor_stopped_1)
        Cue.MOTOR_STOPPED_SOON -> listOf(R.raw.tower_motor_stopped_soon_1)
        Cue.PIN_PASSED -> listOf(R.raw.flapper_1, R.raw.flapper_2, R.raw.flapper_3)
        Cue.BALL_ROLLED -> listOf(R.raw.rolling_1)
        Cue.BALL_STRUCK -> listOf(R.raw.ball_1, R.raw.ball_2, R.raw.ball_3)
        Cue.BALL_RATTLED -> listOf(R.raw.rattle_1, R.raw.rattle_2, R.raw.rattle_3)
        Cue.BUGLE_BLOWN -> listOf(R.raw.bugle_1)
        Cue.GATE_OPENED -> listOf(R.raw.bell_1)
        Cue.HORSES_GALLOPED -> listOf(R.raw.hooves_1, R.raw.hooves_2, R.raw.hooves_3)
        Cue.HORSES_SLOWED -> listOf(R.raw.hooves_slowed_1)
        Cue.CROWD_ROARED -> listOf(R.raw.crowd_1)
        Cue.MARBLE_STRUCK -> listOf(R.raw.clack_1, R.raw.clack_2, R.raw.clack_3, R.raw.clack_4, R.raw.clack_5, R.raw.clack_6)
        Cue.HEAD_SENT -> listOf(R.raw.chomp_1, R.raw.chomp_2, R.raw.chomp_3, R.raw.chomp_4)
        Cue.MARBLES_MET -> listOf(R.raw.balls_1, R.raw.balls_2, R.raw.balls_3, R.raw.balls_4, R.raw.balls_5, R.raw.balls_6)
        Cue.MARBLE_ROLLING -> listOf(R.raw.roll_1)
        Cue.GLASS_CLICKED -> listOf(R.raw.glass_1)
        Cue.BORDER_KNOCKED -> listOf(R.raw.border_1)
        Cue.MARBLES_PICKED_UP -> listOf(R.raw.pickup_1)
        Cue.ROLLING -> listOf(R.raw.steel_roll_1)
        Cue.WALL_HIT -> listOf(R.raw.wall_tick_1)
        Cue.HOLE_DROP -> listOf(R.raw.hole_drop_1)
        Cue.PUCK_ROLLING -> listOf(R.raw.puck_roll_1)
        Cue.WEIGHT_SLIDING -> listOf(R.raw.weight_slide_1)
        Cue.WEIGHTS_MET -> listOf(R.raw.weights_1)
        Cue.WEIGHT_FELL -> listOf(R.raw.gutter_1)
        Cue.DISC_SLIDING -> listOf(R.raw.disc_slide_1)
        Cue.DISCS_MET -> listOf(R.raw.disc_hit_1)
        Cue.DISC_FELL -> listOf(R.raw.alley_drop_1)
        Cue.CUE_STRUCK -> listOf(R.raw.cue_strike_1)
        Cue.RACK_SCATTERED -> listOf(R.raw.pool_break_1)
        Cue.BALLS_CLICKED -> listOf(R.raw.pool_click_1, R.raw.pool_click_2, R.raw.pool_click_3, R.raw.pool_click_4)
        Cue.CUSHION_HIT -> listOf(R.raw.cushion_1, R.raw.cushion_2, R.raw.cushion_3)
        Cue.BALL_POCKETED -> listOf(R.raw.pocket_1, R.raw.pocket_2)
        Cue.RING_STRUCK -> listOf(R.raw.ring_strike_1)
        Cue.RING_SLIDING -> listOf(R.raw.ring_slide_1)
        Cue.RINGS_MET -> listOf(R.raw.ring_click_1, R.raw.ring_click_2, R.raw.ring_click_3, R.raw.ring_click_4)
        Cue.RIM_KNOCKED -> listOf(R.raw.ring_rim_1, R.raw.ring_rim_2, R.raw.ring_rim_3)
        Cue.RING_POCKETED -> listOf(R.raw.ring_pocket_1, R.raw.ring_pocket_2)
        Cue.HOOK_CAUGHT -> listOf(R.raw.hook_1)
        Cue.MONKEY_LANDED -> listOf(R.raw.clatter_1)
        Cue.MONKEYS_POURED -> listOf(R.raw.spill_1)
        Cue.BLOCK_SLIDING -> listOf(R.raw.block_slide_1)
        Cue.PAPER_SLIDING -> listOf(R.raw.paper_slide_1)
        Cue.FILINGS_DRAGGED -> listOf(R.raw.filings_drag_1)
        Cue.FILINGS_SHAKEN -> listOf(R.raw.filings_shake_1)
        Cue.BLOCK_STUCK -> listOf(R.raw.stuck_1)
        Cue.BLOCK_KNOCKED -> listOf(R.raw.block_1)
        Cue.LEVER_SNAPPED -> listOf(R.raw.snap_1)
        Cue.RIM_HIT -> listOf(R.raw.rim_1, R.raw.rim_2)
        Cue.CAGE_HIT -> listOf(R.raw.cage_1)
        // Of the same bounce, 5 dB under a ball's knock into a tray, as on the toy
        Cue.BALL_BOUNCED -> listOf(R.raw.bounce_soft_1)
        Cue.TRAY_KNOCKED -> listOf(R.raw.bounce_1)
        Cue.CHUTE_ROLLING -> listOf(R.raw.chute_roll_1)
        Cue.CRANK_TURNING -> listOf(R.raw.trap_crank_1)
        Cue.SIGN_SNAPPED -> listOf(R.raw.trap_snap_1)
        Cue.BUCKET_KICKED -> listOf(R.raw.trap_kick_1)
        Cue.BUCKET_TIPPED -> listOf(R.raw.trap_tip_1)
        Cue.STAIR_KNOCKED -> listOf(R.raw.trap_step_1, R.raw.trap_step_2, R.raw.trap_step_3, R.raw.trap_step_4)
        Cue.GUTTER_ROLLING -> listOf(R.raw.trap_gutter_1)
        Cue.BATHTUB_HIT -> listOf(R.raw.trap_tub_1)
        Cue.BOARD_SLAPPED -> listOf(R.raw.trap_board_1)
        Cue.DIVER_LANDED -> listOf(R.raw.trap_diver_1)
        Cue.TOOTH_CAUGHT -> listOf(R.raw.trap_tooth_1, R.raw.trap_tooth_2, R.raw.trap_tooth_3)
        Cue.CAGE_LANDED -> listOf(R.raw.trap_cage_1)
        Cue.PART_SET -> listOf(R.raw.trap_part_1)
        Cue.PART_FELL -> listOf(R.raw.trap_fall_1)
        Cue.LOOSE_ONE_TAKEN -> listOf(R.raw.loose_1)
        Cue.HELD_ONE_TAKEN -> listOf(R.raw.held_1)
        Cue.BAR_JUMPED -> listOf(R.raw.sprung_1)
        Cue.PRESS -> listOf(R.raw.press_1)
        Cue.FLIP -> listOf(R.raw.flip_1)
        Cue.RAZZ -> listOf(R.raw.razz_1)
        Cue.ICE_STRUCK -> listOf(R.raw.tap_1)
        Cue.ICE_LANDED -> listOf(R.raw.cube_1)
        Cue.FIGURE_FELL -> listOf(R.raw.crash_1)
        Cue.TWEEZERS_GRIPPED -> listOf(R.raw.grip_1)
        // One crackle each, cut from one recording of a tear
        Cue.TISSUE_TORE -> listOf(R.raw.tear_1, R.raw.tear_2, R.raw.tear_3, R.raw.tear_4, R.raw.tear_5)
        // A fall has dozens of them
        Cue.MARBLE_LANDED -> listOf(R.raw.base_1, R.raw.base_2, R.raw.base_3, R.raw.base_4, R.raw.base_5)
        Cue.TIME_UP -> listOf(R.raw.time_up_1)
        Cue.BUZZER -> listOf(R.raw.buzzer_1)
        Cue.CLICK -> listOf(R.raw.click_1)
        Cue.TWANG -> listOf(R.raw.twang_1)
        Cue.PULL -> listOf(R.raw.pull_1)
        Cue.DROP -> listOf(R.raw.drop_1)
        Cue.POUR -> listOf(R.raw.pour_1)
        Cue.FLICK -> listOf(R.raw.flick_1)
        Cue.SLIDE -> listOf(R.raw.slide_1)
        Cue.LAND -> listOf(R.raw.land_1)
        Cue.SHOT -> listOf(R.raw.shot_1)
        Cue.TICK -> listOf(R.raw.tick_1)
        Cue.CLOCKWORK -> listOf(R.raw.clockwork_1)
        Cue.KNOCK -> listOf(R.raw.knock_1)
        Cue.BUST -> listOf(R.raw.bust_1)
        Cue.JEER -> listOf(R.raw.jeer_1, R.raw.jeer_2, R.raw.jeer_3, R.raw.jeer_4)
        Cue.BLAST -> listOf(R.raw.blast_1)
        // It starts with a moment of silence, for the piece that took it to land
        Cue.PIECE_TAKEN -> listOf(R.raw.taken_1, R.raw.taken_2, R.raw.taken_3)
        Cue.PIECE_TURNED -> listOf(R.raw.turned_1, R.raw.turned_2, R.raw.turned_3)
        Cue.PIECE_DROPPED -> listOf(R.raw.dropped_1, R.raw.dropped_2, R.raw.dropped_3)
        Cue.CHEER -> listOf(R.raw.cheer_1)
        Cue.NIGHTFALL -> listOf(R.raw.nightfall_1)
        Cue.DAWN -> listOf(R.raw.dawn_1)
        Cue.DIE_ROLLED -> listOf(R.raw.die_1, R.raw.die_2, R.raw.die_3)
        Cue.DICE_ROLLED -> listOf(R.raw.dice_1, R.raw.dice_2, R.raw.dice_3)
        Cue.PIGS_ROLLED -> listOf(R.raw.pigs_1, R.raw.pigs_2, R.raw.pigs_3)
        Cue.DIE_POPPED -> listOf(R.raw.pop_1)
        // Each starts with a moment of silence, for the card that brought it about to be heard first
        Cue.YOUR_TURN -> listOf(R.raw.your_turn)
        Cue.GAME_OVER -> listOf(R.raw.game_over)
    }

    private fun ocean(heard: OceanCue) = when (heard) {
        OceanCue.PRESSED -> R.raw.slot_pressed_1
        OceanCue.BOOSTED -> R.raw.slot_boosted_1
        OceanCue.HORN_FEW -> R.raw.slot_horn_few_1
        OceanCue.HORN_SOME -> R.raw.slot_horn_some_1
        OceanCue.HORN_MANY -> R.raw.slot_horn_many_1
        OceanCue.HORN_BIG -> R.raw.slot_horn_big_1
        OceanCue.STOPPED -> R.raw.slot_stopped_1
        OceanCue.CHEST -> R.raw.slot_chest_1
        OceanCue.HELD -> R.raw.slot_held_1
        OceanCue.BURST -> R.raw.slot_burst_1
        OceanCue.WILD -> R.raw.slot_wild_1
        OceanCue.CHORD -> R.raw.slot_chord_1
        OceanCue.COUNTING -> R.raw.slot_counting_1
        OceanCue.COUNTED -> R.raw.slot_counted_1
        OceanCue.SPLASH -> R.raw.slot_splash_1
        OceanCue.OPENED -> R.raw.slot_opened_1
        OceanCue.POPPED -> R.raw.slot_popped_1
        OceanCue.TUNE -> R.raw.slot_tune_1
        OceanCue.FREE_TUNE -> R.raw.slot_free_tune_1
    }

    private fun money(heard: MoneyCue) = when (heard) {
        MoneyCue.CASH_TURNING -> listOf(R.raw.cash_turning_1)
        MoneyCue.CASH_STOPPED -> listOf(R.raw.cash_stopped_1, R.raw.cash_stopped_2, R.raw.cash_stopped_3, R.raw.cash_stopped_4)
        MoneyCue.CASH_ONE -> listOf(R.raw.cash_one_1)
        MoneyCue.CASH_TWO -> listOf(R.raw.cash_two_1)
        MoneyCue.CASH_FIVE -> listOf(R.raw.cash_five_1)
        MoneyCue.CASH_TEN -> listOf(R.raw.cash_ten_1)
        MoneyCue.CASH_ZERO -> listOf(R.raw.cash_zero_1)
        MoneyCue.CASH_WAITING -> listOf(R.raw.cash_waiting_1)
        MoneyCue.CASH_ZEROS -> listOf(R.raw.cash_zeros_1)
        MoneyCue.CASH_RED -> listOf(R.raw.cash_red_1)
        MoneyCue.CASH_WIN_2 -> listOf(R.raw.cash_win_2_1)
        MoneyCue.CASH_WIN_5 -> listOf(R.raw.cash_win_5_1)
        MoneyCue.CASH_WIN_15 -> listOf(R.raw.cash_win_15_1)
        MoneyCue.CASH_WIN_20 -> listOf(R.raw.cash_win_20_1)
        MoneyCue.CASH_WIN_25 -> listOf(R.raw.cash_win_25_1)
        MoneyCue.CASH_WIN_99 -> listOf(R.raw.cash_win_99_1)
        MoneyCue.CASH_WIN_199 -> listOf(R.raw.cash_win_199_1)
        MoneyCue.CASH_WIN_499 -> listOf(R.raw.cash_win_499_1)
        MoneyCue.CASH_WIN_ON -> listOf(R.raw.cash_win_on_1)
        MoneyCue.CASH_COUNTED -> listOf(R.raw.cash_counted_1)
        MoneyCue.GREEN_PRESSED -> listOf(R.raw.green_pressed_1)
        MoneyCue.GREEN_TUNE_1 -> listOf(R.raw.green_tune_1_1)
        MoneyCue.GREEN_TUNE_2 -> listOf(R.raw.green_tune_2_1)
        MoneyCue.GREEN_TUNE_3 -> listOf(R.raw.green_tune_3_1)
        MoneyCue.GREEN_TUNE_4 -> listOf(R.raw.green_tune_4_1)
        MoneyCue.GREEN_STOPPED -> listOf(R.raw.green_stopped_1)
        MoneyCue.GREEN_SMALL -> listOf(R.raw.green_small_1)
        MoneyCue.GREEN_MIDDLE -> listOf(R.raw.green_middle_1)
        MoneyCue.GREEN_LARGE -> listOf(R.raw.green_large_1)
        MoneyCue.GREEN_COUNTING -> listOf(R.raw.green_counting_1)
        MoneyCue.GREEN_COUNTED -> listOf(R.raw.green_counted_1)
        MoneyCue.REDHOT_PRESSED -> listOf(R.raw.redhot_pressed_1)
        MoneyCue.REDHOT_SET -> listOf(R.raw.redhot_set_1)
        MoneyCue.REDHOT_TURNING -> listOf(R.raw.redhot_turning_1)
        MoneyCue.REDHOT_TUNE -> listOf(R.raw.redhot_tune_1)
        MoneyCue.REDHOT_STOPPED_1 -> listOf(R.raw.redhot_stopped_1_1)
        MoneyCue.REDHOT_STOPPED_2 -> listOf(R.raw.redhot_stopped_2_1)
        MoneyCue.REDHOT_STOPPED_3 -> listOf(R.raw.redhot_stopped_3_1)
        MoneyCue.REDHOT_WILD_1 -> listOf(R.raw.redhot_wild_1_1)
        MoneyCue.REDHOT_WILD_2 -> listOf(R.raw.redhot_wild_2_1)
        MoneyCue.REDHOT_WILD_3 -> listOf(R.raw.redhot_wild_3_1)
        MoneyCue.REDHOT_BONUS_1 -> listOf(R.raw.redhot_bonus_1_1)
        MoneyCue.REDHOT_BONUS_2 -> listOf(R.raw.redhot_bonus_2_1)
        MoneyCue.REDHOT_BONUS_3 -> listOf(R.raw.redhot_bonus_3_1)
        MoneyCue.REDHOT_BELL -> listOf(R.raw.redhot_bell_1)
        MoneyCue.REDHOT_HELD -> listOf(R.raw.redhot_held_1)
        MoneyCue.REDHOT_COUNTING -> listOf(R.raw.redhot_counting_1)
        MoneyCue.REDHOT_COUNTED -> listOf(R.raw.redhot_counted_1)
        MoneyCue.REDHOT_WON -> listOf(R.raw.redhot_won_1)
        MoneyCue.REDHOT_FIRE -> listOf(R.raw.redhot_fire_1)
        MoneyCue.REDHOT_START -> listOf(R.raw.redhot_start_1)
        MoneyCue.REDHOT_FREE_TUNE -> listOf(R.raw.redhot_free_tune_1)
        MoneyCue.REDHOT_TIMES -> listOf(R.raw.redhot_times_1)
        MoneyCue.REDHOT_TOLD -> listOf(R.raw.redhot_told_1)
    }

    private fun recording(tune: TowerTune) = when (tune) {
        TowerTune.BEEP -> R.raw.tower_beep_1
        TowerTune.TURN_OVER -> R.raw.tower_turn_over_1
        TowerTune.DOOR_OPENS -> R.raw.tower_door_opens_1
        TowerTune.DOOR_SHUTS -> R.raw.tower_door_shuts_1
        TowerTune.DOOR_OPENS_AND_SHUTS -> R.raw.tower_door_opens_and_shuts_1
        TowerTune.HORN -> R.raw.tower_horn_1
        TowerTune.ROUND_WON -> R.raw.tower_round_won_1
        TowerTune.ROUND_LOST -> R.raw.tower_round_lost_1
        TowerTune.DEATH_MARCH -> R.raw.tower_death_march_1
        TowerTune.DRAGON -> R.raw.tower_dragon_1
        TowerTune.DRAGON_SLAIN -> R.raw.tower_dragon_slain_1
        TowerTune.FAILURE -> R.raw.tower_failure_1
        TowerTune.PEGASUS -> R.raw.tower_pegasus_1
        TowerTune.BAZAAR -> R.raw.tower_bazaar_1
        TowerTune.SANCTUARY -> R.raw.tower_sanctuary_1
        TowerTune.FRONTIER -> R.raw.tower_frontier_1
        TowerTune.LOW_FOOD -> R.raw.tower_low_food_1
        TowerTune.SIEGE -> R.raw.tower_siege_1
        TowerTune.THEME -> R.raw.tower_theme_1
    }
}
