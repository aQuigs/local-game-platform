package com.sqftware.gamenight.games.scoundrel

import com.sqftware.gamenight.games.scoundrel.Scoundrel.discards
import com.sqftware.gamenight.games.scoundrel.Scoundrel.dungeon
import com.sqftware.gamenight.games.scoundrel.Scoundrel.room
import com.sqftware.gamenight.games.scoundrel.Scoundrel.weapon
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Recorded
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.Seat

private val ann = Seat(0)

private fun entered(left: Int, said: String) = Recorded(ann, Scoundrel.entering(ann, left), said)

private fun faced(slot: Int, to: PileId, said: String) = Recorded(ann, Move.Play(room(ann, slot), listOf(0), to), said)

/** The first four rooms of a dungeon that go well, as they hardly ever do for players who only guess. */
internal val recorded = Recording(seats = 1, seed = 1141, still = 13, "Ann has 20 health, and a dungeon of 44 cards to get through.", listOf(
    entered(44, "She turns up a room of four: a weapon, and three monsters."),
    faced(1, weapon(ann), "The 9 of diamonds becomes her weapon."),
    faced(0, weapon(ann), "The queen hits for 12. The weapon takes 9 off, so Ann loses 3."),
    faced(2, weapon(ann), "The weapon can also slay the 9 of spades, since that's weaker than the queen."),
    entered(40, "The king stays, and three new cards join it."),
    faced(0, weapon(ann), "Ann changes to a stronger weapon, the 10. A new one can slay any monster."),
    faced(1, weapon(ann), "Even an ace, the strongest at 14. The weapon takes 10 off, so Ann loses 4."),
    faced(2, discards(ann), "The 9 of hearts is a potion. It heals her up to 20, and no further."),
    entered(37, "On to the next room, where the king is still waiting."),
    faced(3, weapon(ann), "The king is weaker than the ace, so the weapon can slay it. Ann loses 3."),
    faced(1, weapon(ann), "The jack is weaker still, and costs her 1."),
    faced(2, discards(ann), "Another room, so another potion can heal her."),
    entered(34, "The weapon slew a jack last, so it can't slay the king in this room."),
    faced(3, weapon(ann), "It can slay the 3, so Ann does that first."),
    faced(0, weapon(ann), "Then she changes to the 7 of diamonds."),
    faced(2, weapon(ann), "That can slay the king. It takes 7 off his 13, so Ann loses 6."),
))
