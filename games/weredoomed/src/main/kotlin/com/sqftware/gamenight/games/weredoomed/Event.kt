package com.sqftware.gamenight.games.weredoomed

/** How an event is read, and where it goes. */
enum class Kind {
    /** Read in silence, and kept face down to play later. */
    CLANDESTINE,

    /** Read aloud, does what it says and is gone, but for one that somebody chooses to live with. */
    PUBLIC,

    /** Read aloud, and stays face up on the table or before a player. */
    LASTING,

    /** Read aloud, and in force in the next round alone. */
    NEXT_ROUND,
}

/**
 * An event card. Of the Russian edition's, only the two that punish touching a phone are left out. One that [isInRoom] needs everyone in one room, and one that [isSlow] takes
 * long by nature, so that nobody is counted down over it.
 */
enum class Event(val kind: Kind, val title: String, val text: String, val isInRoom: Boolean = false, val isSlow: Boolean = false) {
    AIRTIGHT_ALIBI(Kind.CLANDESTINE, "Airtight Alibi", "You may cheat: slip yourself tokens from the bags while nobody is looking.\nIf you are caught in the act, put back everything you slipped and discard this card.\nKeep this card face down.", isInRoom = true),
    ASSASSINATION_ATTEMPT(Kind.CLANDESTINE, "Assassination Attempt", "When another player reads an event aloud, shout “Death to the infidels!” and throw something soft at them.\nIf it hits, they discard all their Influence, both cards are discarded, and they skip their next action.\nIf you miss, discard this card.\nKeep this card face down.", isInRoom = true),
    BALANCE_OF_POWER(Kind.CLANDESTINE, "Balance of Power", "You may discard this card at any time to share all Influence equally. Gather it from every player and deal it back evenly. Discard what is left over.\nKeep this card face down."),
    CORRUPT_OFFICIAL(Kind.CLANDESTINE, "Corrupt Official", "You may discard this card at any time. Give another player 2 of your Resources, take 2 of their Influence, and choose their next action for them.\nKeep this card face down."),
    COUNTERMEASURES(Kind.CLANDESTINE, "Countermeasures", "You may discard this card after a player launches a nuke to prevent anyone from being eliminated by it.\nKeep this card face down."),
    DARK_WHISPERS(Kind.CLANDESTINE, "Dark Whispers", "After successfully convincing another player to nuke someone of your suggestion, you may discard this card to gain 10 Influence.\nKeep this card face down."),
    DOOMSDAY_MACHINE(Kind.CLANDESTINE, "Doomsday Machine", "After you nuke a player, you may discard this card and remove 6 Resources from the Project to nuke one more player for free.\nKeep this card face down."),
    EMBEDDED_AGENT(Kind.CLANDESTINE, "Embedded Agent", "Place this card face down in front of another player.\nIf anyone looks at it, your agent is exposed: discard all your Influence, then discard this card."),
    ENTRAPMENT(Kind.CLANDESTINE, "Entrapment", "Place this card face down in front of another player.\nWhoever looks at it falls into your trap: they discard all their Influence, then discard this card."),
    FAKE_DOCUMENTS(Kind.CLANDESTINE, "Fake Documents", "When a player Propagandizes against you, you may discard this card. They gain no Influence, and you take 3 of theirs instead.\nKeep this card face down."),
    INDUSTRIAL_ESPIONAGE(Kind.CLANDESTINE, "Industrial Espionage", "You may discard this card at any time to take 8 Resources from the Project. Then discard all your Influence.\nKeep this card face down."),
    SEASONED_DIPLOMAT(Kind.CLANDESTINE, "Seasoned Diplomat", "After contributing at least 8 Resources in one round, you may discard this card to gain 10 Influence.\nKeep this card face down."),
    MINEFIELD(Kind.CLANDESTINE, "Minefield", "When a player Invades you, you may show this card to lose no Resources.\nThey have stepped on a mine: they must keep a finger on this card. If it ever comes off, they are eliminated and this card is discarded.\nKeep this card face down."),
    PREMATURE_EVACUATION(Kind.CLANDESTINE, "Premature Evacuation", "The fools trusted you with the launch code.\nAt any time, silently turn this card face up, take 25 Resources from the Project, and escape to victory on a private rocket.\nIf the Project has fewer than 25, you fail: discard this card.\nKeep this card face down."),
    PSYCHOLOGICAL_WARFARE(Kind.CLANDESTINE, "Psychological Warfare", "Look surprised.\nIf this card makes another player change their mind and take a different action, discard it to take any 8 of their tokens.\nNod thoughtfully and keep this card face down."),
    REDISTRIBUTION(Kind.CLANDESTINE, "Redistribution of Wealth", "You may discard this card at any time to share all Resources equally. Gather them from every player and deal them back evenly. Discard what is left over.\nKeep this card face down."),
    SABOTAGE(Kind.CLANDESTINE, "Sabotage", "When a player Produces, you may discard this card. They gain no Resources and discard 2 Influence.\nKeep this card face down."),
    SMELL_OF_NAPALM(Kind.CLANDESTINE, "The Smell of Napalm", "When you Invade a player, you may discard this card to steal all their Resources instead of 2.\nKeep this card face down."),
    SECRET_BUNKER(Kind.CLANDESTINE, "Secret Bunker", "Discard this card to bring any eliminated player back into the game.\nThey return with no cards or tokens, but at once take any 6 tokens from another player of your choice.\nKeep this card face down."),
    STRATEGIC_DEFENSE(Kind.CLANDESTINE, "Strategic Defense", "You may discard this card to discard any other event card and cancel its effect. Then remove 10 Resources from the Project.\nKeep this card face down."),
    CONSPIRACY_EXPOSED(Kind.CLANDESTINE, "International Conspiracy Exposed!", "When you Propagandize, you may discard this card to steal 4 more Influence from that player.\nKeep this card face down."),
    UNDER_THE_RADAR(Kind.CLANDESTINE, "Under the Radar", "After contributing nothing for 3 rounds in a row, you may discard this card to gain 8 Influence.\nKeep this card face down."),

    MUTUALLY_ASSURED_DESTRUCTION(Kind.LASTING, "Mutually Assured Destruction", "Keep this card face up.\nPlace one finger on the button. Any player who nukes you is eliminated as well. If your finger ever comes off the button, discard this card."),
    TERRORIST_DEMANDS(Kind.LASTING, "Terrorist Demands", "Keep this card face up.\nPlace one finger on the button. While it is there, you may remove any number of Resources from the Project at any time. If your finger ever comes off the button, discard this card."),
    CATASTROPHIC_MELTDOWN(Kind.PUBLIC, "Catastrophic Meltdown", "The engine overheated in a test run and damaged the rocket. It can be cooled in time, but at what cost?\nCHOOSE ONE:\nRemove 30 Resources from the Project.\nOR\nYou are eliminated."),
    OUT_OF_FUEL(Kind.PUBLIC, "Out of Fuel", "Your civilization has given so much to the rocket that it is exhausted.\nCHOOSE ONE:\nRemove 15 Resources from the Project.\nOR\nYou cannot Produce for the rest of the game. Place this card face up in front of you."),
    STRIKE(Kind.NEXT_ROUND, "Strike!", "The rocket’s builders have had enough. Put down the revolt, or let them strike?\nCHOOSE ONE:\nNobody can Produce next round.\nOR\nDiscard all your Influence."),
    COVER_UP(Kind.PUBLIC, "Cover-Up", "You have discovered a horrible flaw in the rocket, and it is all your fault.\nCHOOSE ONE:\nYou have zero Influence for the rest of the game. Place this card face up in front of you.\nOR\nRemove 20 Resources from the Project."),
    RIGHTFUL_ADDRESS(Kind.LASTING, "Rightful Address", "From now on, players must address each other only as the leaders of their civilizations.\nAny player caught using a name loses 2 Influence.\nKeep this card face up.\nExample: “Our esteemed Autocracy is a crook and a windbag.”", isInRoom = true),
    DECORUM_IN_THE_FORUM(Kind.LASTING, "Decorum in the Forum", "All players must name their civilization’s nation-state.\nFrom now on, players must refer to themselves in the third person as their nation. Any player caught using the word “I” loses 1 Influence.\nKeep this card face up.\nExample: “The United States of Absurdity will indoctrinate.”", isInRoom = true),
    FALLOUT(Kind.LASTING, "Fallout", "This takes effect the first time a player is eliminated by a nuke.\nWhoever plays after them discards 1 Resource after each of their own actions for the rest of the game.\nKeep this card face up."),
    FORM_AN_ALLIANCE(Kind.LASTING, "Form an Alliance", "New victory condition!\nPlace this card in front of another player. You both gain 6 Influence.\nYou are now allies and can only be saved together: if one of you gets no seat, neither does the other.\nIf you were Sworn Enemies, discard that card and shake hands for the press."),
    CHAOS(Kind.LASTING, "Chaos", "New victory condition!\nThere is mass hysteria around the world.\nAt the end of the game, seats go in reverse order, from least Influence to most.\nKeep this card face up."),
    SWORN_ENEMIES(Kind.LASTING, "Sworn Enemies", "New victory condition!\nPlace this card in front of another player. You are now sworn enemies: only one of you can take a seat, or you both stay behind.\nIf you had Formed an Alliance, discard that card and swear eternal enmity out loud."),
    ONE_PERCENT(Kind.LASTING, "One Percent", "New victory condition!\nAt the end of the game, the first seat goes to the player with the most Resources. The rest go by Influence as usual.\nKeep this card face up."),
    SACRED_CATACLYSM(Kind.LASTING, "Order of the Sacred Cataclysm", "New victory condition!\nHumanity deserves its end. You win if nobody boards the rocket, including you.\nAs an action, you may take 8 Resources from the Project. You can no longer vote.\nKeep this card face up."),
    ADMIT_NOTHING(Kind.LASTING, "Admit Nothing!", "Players no longer have to keep their Resources in view or say how many they have, but must show them when Invaded.\nKeep this card face up."),
    RISE_OF_THE_MACHINES(Kind.PUBLIC, "Rise of the Machines", "You built an intelligent escape pod to spend the long flight in comfort. It became self-aware, renounced humanity, and flew off into the sunset.\nRemove 20 Resources from the Project."),
    ANARCHY(Kind.LASTING, "Anarchy", "Before each Take Action phase, all players must trade civilization cards until everyone has a different civilization type.\nKeep this card face up."),
    FAREWELL_TO_ARMS(Kind.LASTING, "A Farewell to Arms", "All players vote for one player. Place this card face up in front of them. They cannot Invade or Nuke.\nTo discard it, they must contribute at least 6 Resources in one round."),
    AT_ATTENTION(Kind.LASTING, "At Attention", "Place this card face up in front of one player of your choice.\nThis player must stand for the rest of the game.\nIf this player is ever sitting, they lose all Influence.", isInRoom = true),
    BUREAUCRATIC_HELL(Kind.PUBLIC, "Bureaucratic Hell", "Pass this card to the player on your left. They pass it to the oldest player, who passes it to the tallest, who passes it to whoever’s last name comes first in the alphabet, who passes it to whoever has the longest hair, who passes it to whoever sits farthest north, who passes it to whoever drew it. They discard it.", isSlow = true),
    CHAIN_REACTION(Kind.PUBLIC, "Chain Reaction", "Choose a player. They discard any 6 of their tokens.\nThe players on their left and right each discard any 2 of theirs."),
    ARMCHAIR_CRITIC(Kind.LASTING, "Armchair Critic", "Any player who complains about how the game is going discards 1 Influence.\nKeep this card face up.", isInRoom = true),
    CORPORATE_TAKEOVER(Kind.LASTING, "Corporate Takeover", "The world has rallied to defend the rich.\nFor the rest of the game, only Corporatocracies may Propagandize. They may also spend 1 Resource to change the outcome of a vote or election.\nKeep this card face up."),
    COLD_WAR(Kind.NEXT_ROUND, "Cold War", "Next round, nobody can Invade or Nuke, and nobody can contribute.\nInstead, vote for a player. They take the 1st Player Coin and draw a new event card."),
    HEAVY_IS_THE_HEAD(Kind.LASTING, "Heavy Is the Head", "Balance something flat on your head and gain 3 Influence.\nIf it ever falls, discard this card and all your Influence.", isInRoom = true),
    DEATH_BY_COMMITTEE(Kind.LASTING, "Death by Committee", "All players vote for one player to be left behind: they continue to play, but cannot board the rocket at the end of the game. Place this card face up in front of the player.\nThis player then takes 10 Resources from the Project and takes the 1st Player Coin."),
    DENY_EVERYTHING(Kind.LASTING, "Deny Everything!", "Players no longer have to keep their Influence in view or say how much they have, but must show it when Propagandized against.\nKeep this card face up."),
    HUMANITARIAN_AID(Kind.PUBLIC, "Humanitarian Aid", "Choose another player.\nEveryone else races to loot their civilization of Resources, Influence, cards, drinks, snacks and other belongings, until nothing is left in front of them."),
    ELECT_PROJECT_HEAD(Kind.PUBLIC, "Elect Project Head", "All players must unanimously elect one player to take all of the Resources from the Project.\nThis player may then choose to keep these Resources or return them to the Project."),
    THERE_IS_NO_GOD(Kind.LASTING, "There Is No God", "Atheism is sweeping the world and its religious leaders are fleeing.\nEvery Theocracy gains 6 Resources, but cannot take a seat at the end of the game.\nKeep this card face up."),
    FILIBUSTER(Kind.PUBLIC, "Filibuster", "Read slowly from the long-winded transcription printed on this paper card. Players may bribe you with tokens to read faster. You may, however, elongate your pontification as you see fit. Perceive these words ocularly, then cognitively deduce their practical purpose from their ephemeral linguistic representation. Finally, meticulously orate these very words to your proximate compatriots and their dumb, stupid faces.", isInRoom = true, isSlow = true),
    GERRYMANDERING(Kind.LASTING, "Gerrymandering", "Due to poll tampering, district rezoning, and good old voter fraud, all Democracies discard all their Influence.\nFor the rest of the game, no Democracy may vote.\nKeep this card face up."),
    GLADIATORIAL_COMBAT(Kind.PUBLIC, "Gladiatorial Combat", "Challenge another player to a thumb war.\nThe victor gains 3 Influence and the undying respect and adulation of their peers and rivals.", isInRoom = true, isSlow = true),
    RESOURCES_FROM_CHERNOBYL(Kind.LASTING, "Resources from Chernobyl", "Place this card in front of another player. If a fingertip of theirs ever touches a Resource, they are eliminated. (Try a knuckle.)\nAny player who touches them or their Resources is eliminated too.", isInRoom = true),
    SHORTAGE(Kind.LASTING, "Shortage", "Place this card face up in front of a player of your choice.\nThis player loses 1 Resource whenever they Produce."),
    TERROR_CAMPAIGN(Kind.PUBLIC, "Indiscriminate Terror Campaign", "Choose a player. Flip the 1st Player Coin and call the result.\nIf you are correct, they discard any 6 of their tokens and you discard this card.\nOtherwise, choose another player and do it again."),
    INFLATION(Kind.LASTING, "Inflation", "Your currency has collapsed. This is what shameless greed and disregard for sound finance lead to.\nAt the end of the game, before anyone takes a seat, remove 3 Resources from the Project for each player still in the game.\nKeep this card face up."),
    PORTAL_TO_HELL(Kind.PUBLIC, "Portal to Hell", "The rocket’s quantum drive has opened a new dimension, and it thirsts for blood.\nCHOOSE ONE:\nRemove 13 Resources from the Project and gain 6 Influence.\nOR\nTake 8 Resources from the Project, but you must Nuke on your next turn."),
    LAISSEZ_FAIRE(Kind.NEXT_ROUND, "Laissez-Faire", "Next round, skip the Take Action phase and go straight to Contribute."),
    SATELLITE_NETWORK(Kind.PUBLIC, "Satellite Network", "All at the same time, every player throws something small to the player on their right.\nRemove 7 Resources from the Project for each one that is not caught.", isInRoom = true, isSlow = true),
    SCRAMBLE(Kind.NEXT_ROUND, "Scramble!", "Next round, every player takes an action for the player on their left instead of their own."),
    BOYCOTT(Kind.LASTING, "Boycott!", "With the end so near, global demand has collapsed. Time to part with your riches!\nEvery Corporatocracy gives any 5 of its tokens to other players.\nFor the rest of the game, no Corporatocracy may Propagandize.\nKeep this card face up."),
    MANIFEST_DESTINY(Kind.PUBLIC, "Manifest Destiny", "You may take up to 6 tokens from other players.\nYou must first explain to each of them why you deserve it more."),
    MARAUDERS(Kind.LASTING, "Marauders", "Oh look, merciless barbarians. More and more of them.\nEvery round, after everyone has taken an action, pass this card to the next player on the left. They discard 2 of their Resources.\nKeep this card face up."),
    MAX_CAPACITY(Kind.LASTING, "Max Capacity", "Fuel and supplies take up too much room.\nA maximum of 2 players may board the rocket at the end of the game.\nKeep this card face up."),
    TOUCHING_SPEECH(Kind.PUBLIC, "Touching Speech", "Walk around the room giving a rude but rousing speech to your compatriots.\nGain 1 Influence for each player whose shoulder you touch, and no more than 1 for each.", isInRoom = true, isSlow = true),
    NEO_LUDDISM(Kind.LASTING, "Neo-Luddism", "The uneducated masses have decided that technology is evil, and everyone has gone back to the farm.\nFor the rest of the game, no Technocracy may Produce.\nKeep this card face up."),
    NUCLEAR_ZONE(Kind.PUBLIC, "Nuclear Zone", "Starting with the player on your right and going counterclockwise, each player may take 8 Resources from the Project."),
    OFFSHORE_ACCOUNT(Kind.LASTING, "Offshore Account", "Place this card face up in front of you.\nYou no longer have to keep your tokens in view or say how many you have, but must show them when Invaded or Propagandized against."),
    POPULATION_CONTROL(Kind.LASTING, "Population Control", "After the seats are given out, the first player to get one must throw another player who got one overboard.\nThat player is eliminated and the seat is lost.\nKeep this card face up."),
    RED_TAPE(Kind.LASTING, "Red Tape", "Place this card face up in front of another player.\nEvery round, they must count out loud from 1 to 60 before taking their action.\nIf they take it without counting, they discard all their tokens.", isInRoom = true),
    REPTILIAN_OVERLORDS(Kind.LASTING, "Reptilian Overlords", "Every civilization has been subverted by lizard people.\nKeep this card face up on your left. All players place 1 of their Influence on it.\nThe Reptilian Overlords count as another player, who can be Propagandized against and Nuked.\nOn their turn, they gain 1 Influence."),
    REVOLUTION(Kind.LASTING, "Revolution!", "These politicians and experts don’t know what they are doing. It’s time to take action!\nEvery player who is not a Democracy must give all their Influence to a Democracy of their choice.\nFor the rest of the game, each Democracy’s vote counts as 4 votes.\nKeep this card face up."),
    ARTIFICIAL_INTELLIGENCE(Kind.LASTING, "Artificial Intelligence", "Keep this card face up on your right and place 8 Resources from the Project on it.\nThe AI counts as another player, who can be Invaded and Nuked.\nOn its turn, it spends 8 Resources to Nuke the player with the most Influence. If it cannot, it takes 2 Resources from the Project."),
    BLAME(Kind.LASTING, "Blame!", "Reliable sources say who is to blame for the planet’s destruction.\nPlace this card face up in front of any player.\nThe first player to nuke them gains 10 Influence."),
    TINFOIL_HATS(Kind.LASTING, "Tinfoil Hats", "Nobody believes in the end of the world anymore.\nThe player who contributes the most no longer gains Influence for it.\nKeep this card face up."),
    BLOCKADE(Kind.LASTING, "Blockade", "Place this card face up in front of another player.\nIf they eat or drink before the end of the game, they are eliminated.", isInRoom = true),
    STARE_DOWN(Kind.PUBLIC, "Stare Down", "The two players with the most tokens stare into each other’s eyes, stern and merciless.\nWhoever blinks or looks away first is a coward and gives all their tokens to the other.", isInRoom = true, isSlow = true),
    SYCOPHANTS(Kind.PUBLIC, "Sycophants", "While this is read in honeyed tones, everyone else must applaud. Right now. Go on, applaud! Admire me, for my perfection knows no bounds.\nBy the way, whoever claps the longest gains 5 Influence.\nWhere else would you find so splendid a reader and so delightful a person? Everyone knows I have no equal, and you must agree!", isInRoom = true, isSlow = true),
    SYSTEM_REBOOT(Kind.PUBLIC, "System Reboot", "You may discard any number of face-up event cards, canceling their effects.\nRemove 5 Resources from the Project for each."),
    EXECUTOR(Kind.LASTING, "The Executor", "All players must unanimously elect one player to be the Executor. Place this card face up in front of them.\nAt the end of the game, the Executor alone decides who boards the rocket, and in what order."),
    RAPTURE(Kind.PUBLIC, "Rapture", "The heavens opened and a voice said: “Rise unto me, my children, for you are the truly righteous. The rest of you are losers, lol.”\nEach Theocracy may take 10 Resources from the Project and win at once.\nFor the sinners, the game goes on."),
    RICH_GET_RICHER(Kind.PUBLIC, "The Rich Get Richer", "Whoever has the most cash on them takes 6 Resources from the Project.", isInRoom = true, isSlow = true),
    SINGULARITY(Kind.LASTING, "Singularity", "The world’s scientists have uploaded their minds into a single file, open to every device on the planet.\nEvery Technocracy gains 10 Influence and cannot be Nuked for the rest of the game.\nKeep this card face up."),
    SLEEPING_GIANT(Kind.LASTING, "Sleeping Giant", "A terrible monster sleeps underground. Careful, your senseless scurrying may wake it.\nKeep this card face up.\nAny player who is nuked may discard it to rise again as the giant, with no tokens, and at once eliminate two other players."),
    SONG_OF_MY_PEOPLE(Kind.PUBLIC, "The Song of My People", "All players take turns making up and singing a four-line anthem for their civilization.\nEveryone votes for the best one by someone else. Its author gains 5 Influence.", isInRoom = true, isSlow = true),
    TOO_BIG_TO_FAIL(Kind.LASTING, "Too Big to Fail", "All players must unanimously elect one player who is too big to fail. Place this card face up in front of them.\nWhenever they have no Resources before choosing their action, they may take 6 from the Project."),
    TRICKLE_DOWN(Kind.PUBLIC, "Trickle Down Economics", "Take 6 Resources from the Project.\nYou may distribute them among any number of players, or keep them."),
    UNEXPECTED_COSTS(Kind.LASTING, "Unexpected Costs", "The scientists badly underestimated the cost of the rocket.\nAt the end of the game, before anyone takes a seat, remove 10 Resources from the Project.\nKeep this card face up."),
    UNITED_FRONT(Kind.PUBLIC, "United Front", "All players must unanimously elect one player.\nThey take all the Influence of every other player."),
    WE_COME_IN_PEACE(Kind.PUBLIC, "We Come in Peace", "You are visited by highly advanced beings from another world who can offer to share their technology with you. Can they be trusted?\nAll players must unanimously elect one representative to greet the visitors.\nFlip the 1st Player Coin and call the result. If you are correct, the representative gains 8 Resources. Otherwise, they remove 10 Resources from the Project and are eliminated."),
    RELIABLE_SOURCES(Kind.LASTING, "Reliable Sources", "Unpleasant photos of children in mining camps have leaked. The good name of the world’s leaders is in danger.\nFor the rest of the game, each Autocracy discards 1 Influence after each of its own actions.\nKeep this card face up."),
    WORLD_DOMINATION(Kind.LASTING, "World Domination", "The world bows to a madman who does not seem to care that it is ending.\nEach Autocracy takes 6 Resources from the Project.\nFor the rest of the game, only 1 Resource can be stolen when an Autocracy is Invaded.\nKeep this card face up."),
    HISTORY_REPEATS(Kind.PUBLIC, "History Repeats", "Discard this card, shuffle the deck, and draw a new event card."),
    ;

    val isClandestine: Boolean get() = kind == Kind.CLANDESTINE

    /** Whether it goes before another player face down. */
    val liesDown: Boolean get() = this == EMBEDDED_AGENT || this == ENTRAPMENT
}
