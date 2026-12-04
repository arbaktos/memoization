package com.example.android.memoization.domain.session

import com.example.android.memoization.data.model.MemoStack
import com.example.android.memoization.data.model.PracticeSides
import com.example.android.memoization.data.model.Side
import com.example.android.memoization.data.model.WordPair
import com.example.android.memoization.domain.scheduler.Fsrs
import java.util.TimeZone
import kotlin.random.Random

/** One thing to answer in a session: a side, with the texts to show and to recall. */
data class SessionSide(
    val side: Side,
    val front: String,
    val back: String,
) {
    val id: Long get() = side.sideId
}

/**
 * What this stack asks for now, in the order the session will ask it: every practised side
 * that is due, the most forgotten first, then every side never practised. A session has no
 * size - it takes all of it and ends when the queue is empty, when the learner has had enough
 * (see [Stamina]) or when they leave - so the order is what decides which sides a learner who
 * stops early has answered and which are still waiting.
 *
 * "Most forgotten" is FSRS retrievability, the chance of recalling the side today: a side a day
 * late on a one-day interval is far more forgotten than one three days late on a month, and it
 * goes first. Sides due on the day FSRS asked for all sit at the desired retention, so among
 * them the weaker memory goes first. Sides never practised have no retrievability and come
 * last. Where nothing tells two sides apart - equal retrievability, or none - the order is
 * random: the list is shuffled first and the sort is stable.
 *
 * Sides answered earlier today have been scheduled forward and are simply not due, so a second
 * sitting picks up whatever the first left.
 */
fun MemoStack.dueSessionSides(
    practice: PracticeSides,
    now: Long = System.currentTimeMillis(),
    zone: TimeZone = TimeZone.getDefault(),
    random: Random = Random.Default,
    scheduler: Fsrs = Fsrs(zone = zone),
): List<SessionSide> = sessionSides(now, random, scheduler) { it.dueSides(practice, now, zone) }

/**
 * "Study anyway", when nothing is due: every practised side, due or not, the most forgotten
 * first - the same order as [dueSessionSides]. FSRS takes an early answer for what it is: a
 * recall at high retrievability grows stability only a little, and a Forgot is a lapse like any
 * other, so studying ahead never pushes a word further out than it has earned.
 */
fun MemoStack.aheadSessionSides(
    practice: PracticeSides,
    now: Long = System.currentTimeMillis(),
    zone: TimeZone = TimeZone.getDefault(),
    random: Random = Random.Default,
    scheduler: Fsrs = Fsrs(zone = zone),
): List<SessionSide> = sessionSides(now, random, scheduler) { it.activeSides(practice, now, zone) }

/**
 * A whole folder in one session: the sides of all its stacks in one queue, in the same order as
 * a stack's own - the most forgotten first, whichever stack they come from. Each stack's sides
 * are the ones its own Practice sides choose, the library's [libraryPractice] for a stack that
 * has not chosen. [ahead] takes every practised side, as "Study anyway" does for one stack.
 */
fun List<MemoStack>.folderSessionSides(
    libraryPractice: PracticeSides,
    ahead: Boolean,
    now: Long = System.currentTimeMillis(),
    zone: TimeZone = TimeZone.getDefault(),
    random: Random = Random.Default,
    scheduler: Fsrs = Fsrs(zone = zone),
): List<SessionSide> = flatMap { stack ->
    val practice = stack.practice(libraryPractice)
    stack.words.flatMap { pair ->
        val sides = if (ahead) pair.activeSides(practice, now, zone) else pair.dueSides(practice, now, zone)
        sides.map { pair.sessionSide(it) }
    }
}.inQueueOrder(now, random, scheduler)

private fun MemoStack.sessionSides(
    now: Long,
    random: Random,
    scheduler: Fsrs,
    sidesOf: (WordPair) -> List<Side>,
): List<SessionSide> =
    words.flatMap { pair -> sidesOf(pair).map { pair.sessionSide(it) } }.inQueueOrder(now, random, scheduler)

private fun WordPair.sessionSide(side: Side) = SessionSide(side = side, front = front(side.shown), back = back(side.shown))

private fun List<SessionSide>.inQueueOrder(now: Long, random: Random, scheduler: Fsrs): List<SessionSide> =
    shuffled(random)
        .sortedWith(
            compareBy<SessionSide, Double?>(nullsLast()) { scheduler.retrievability(it.side, now) }
                .thenBy(nullsLast()) { it.side.stability }
        )
